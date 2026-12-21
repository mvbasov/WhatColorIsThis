package net.basov.whatcoloristhis;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Diagnostic only. The input is Camera2's native sensor neutral, never display RGB.
final class Illuminant {
    private Illuminant() {}

    // CIE 1931 2° Planckian locus in CIE 1960 UCS. Degree-14 fits in scaled
    // reciprocal temperature, least squares over 1001 equally spaced mireds
    // (1500–25000 K), 360–830 nm at 1 nm, c2 = 0.01438776877 m K.
    private static final double[] U = {
            0.2559061487229, 0.102995084956, 0.009226203805277,
            -0.0138742080144, 0.006238323776594, -0.001779680268126,
            8.071295822246e-05, 7.023724127727e-05, 8.995113756916e-06,
            0.000875918753996, -0.001607510604658, 0.0005732231540366,
            0.0005971543672113, -0.0004413020932031, 5.201275498848e-05
    };
    private static final double[] V = {
            0.3495051750548, 0.03474824839738, -0.03820584227193,
            0.01745893893264, -0.001433790907989, -0.004344174732865,
            0.004295023003799, -0.001881887064436, 0.001006412936766,
            -0.003765952583525, 0.003192741565514, 0.002503690918913,
            -0.003351785025177, -0.0001593077908279, 0.0007373602236901
    };

    private static double polynomial(double[] coefficients, double mired) {
        double x = (mired - 350) / 320;
        double y = 0;
        for (int i = coefficients.length - 1; i >= 0; i--) y = y * x + coefficients[i];
        return y;
    }

    private static double distanceSquared(double u, double v, double mired) {
        double du = u - polynomial(U, mired);
        double dv = v - polynomial(V, mired);
        return du * du + dv * dv;
    }

    private static double nearest(double u, double v) {
        double a = 40, b = 1e6 / 1500;
        for (int i = 0; i < 45; i++) {
            double left = (2 * a + b) / 3, right = (a + 2 * b) / 3;
            if (distanceSquared(u, v, left) < distanceSquared(u, v, right)) b = right;
            else a = left;
        }
        return (a + b) / 2;
    }

    private static double mired(int illuminant) {
        switch (illuminant) {
            case 17: return 1e6 / 2856; // Standard A
            case 18: return 1e6 / 4874;
            case 19: return 1e6 / 6774;
            case 20: return 1e6 / 5503;
            case 21: return 1e6 / 6504;
            case 22: return 1e6 / 7504;
            case 23: return 1e6 / 5003;
            default: return Double.NaN;
        }
    }

    private static double[] read(JSONArray values, int size) throws JSONException {
        if (values == null || values.length() != size) return null;
        double[] a = new double[size];
        for (int i = 0; i < size; i++) {
            a[i] = values.getDouble(i);
            if (!Double.isFinite(a[i])) return null;
        }
        return a;
    }

    private static double[] blend(double[] a, double[] b, double weight) {
        double[] out = new double[9];
        for (int i = 0; i < 9; i++) out[i] = a[i] + weight * (b[i] - a[i]);
        return out;
    }

    // Solve a * xyz = b for a row-major 3x3 transform.
    private static double[] solve(double[] a, double[] b) {
        if (b == null) return null;
        double[] out = new double[3];
        double det = 0;
        for (int i = 0; i < 3; i++) {
            int j = (i + 1) % 3, k = (i + 2) % 3;
            double c = a[3+j] * a[6+k] - a[3+k] * a[6+j];
            det += a[i] * c;
            out[i] = b[0] * c + b[1] * (a[k] * a[6+j] - a[j] * a[6+k])
                    + b[2] * (a[j] * a[3+k] - a[k] * a[3+j]);
        }
        if (Math.abs(det) < 1e-10) return null;
        for (int i = 0; i < 3; i++) out[i] /= det;
        return out;
    }

    static JSONObject estimate(JSONObject sensor, JSONArray neutral) {
        if (sensor == null || neutral == null) return null;
        try {
            double[] n = read(neutral, 3);
            if (n == null || n[0] <= 0 || n[1] <= 0 || n[2] <= 0) return null;
            double t1 = mired(sensor.optInt("referenceIlluminant1"));
            double t2 = mired(sensor.optInt("referenceIlluminant2"));
            if (!Double.isFinite(t1) || !Double.isFinite(t2) || t1 == t2) return null;
            double[] cm1 = read(sensor.optJSONArray("colorTransform1"), 9);
            double[] cm2 = read(sensor.optJSONArray("colorTransform2"), 9);
            double[] cc1 = read(sensor.optJSONArray("calibrationTransform1"), 9);
            double[] cc2 = read(sensor.optJSONArray("calibrationTransform2"), 9);
            if (cm1 == null || cm2 == null || cc1 == null || cc2 == null) return null;

            // DNG dual-illuminant interpolation. Find a self-consistent white
            // point by bisection. Outside the anchors use the nearest profile.
            double low = 40, high = 1e6 / 1500;
            for (int i = 0; i < 24; i++) {
                double t = (low + high) / 2;
                double w = Math.max(0, Math.min(1, (t - t1) / (t2 - t1)));
                double[] xyz = solve(blend(cm1, cm2, w), solve(blend(cc1, cc2, w), n));
                if (xyz == null || xyz[0] <= 0 || xyz[1] <= 0 || xyz[2] <= 0) return null;
                double scale = xyz[0] + 15 * xyz[1] + 3 * xyz[2];
                double u = 4 * xyz[0] / scale, v = 6 * xyz[1] / scale;
                double m = nearest(u, v);
                if (Math.abs(m - t) < 0.001) {
                    double distance = Math.sqrt(distanceSquared(u, v, m));
                    if (m <= 40.001 || m >= 1e6 / 1500 - 0.001 || !(distance <= 0.05)) return null;
                    double duv = Math.copySign(distance, v - polynomial(V, m));
                    return new JSONObject().put("cct", Math.round(1e6 / m))
                            .put("duv", Math.round(duv * 1e6) / 1e6);
                }
                if (m > t) low = t;
                else high = t;
            }
        } catch (JSONException ignored) {
            // Partial vendor metadata must never prevent saving the color.
        }
        return null;
    }
}
