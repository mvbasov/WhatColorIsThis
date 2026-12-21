package net.basov.whatcoloristhis;

import org.json.JSONArray;
import org.json.JSONObject;

public final class IlluminantTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        // OnePlus CPH2447 logical camera 0. Targets from independent Planck
        // integration, not the nominal settings of the LED panel.
        JSONObject sensor = new JSONObject().put("referenceIlluminant1", 21)
                .put("referenceIlluminant2", 17)
                .put("colorTransform1", new JSONArray("[1.5546875,-0.734375,-0.2421875,-0.96875,1.875,0.0390625,0.0390625,-0.140625,0.7265625]"))
                .put("colorTransform2", new JSONArray("[2.4921875,-1.71875,-0.4375,-1.0703125,2.1796875,-0.0078125,0.0546875,-0.1328125,1.2265625]"))
                .put("calibrationTransform1", new JSONArray("[1,0,0,0,1,0,0,0,1.015625]"))
                .put("calibrationTransform2", new JSONArray("[0.9921875,0,0,0,1,0,0,0,0.9921875]"));
        int[][] samples = {{867,454,2952,-3427}, {608,612,4213,-2386},
                {536,692,5365,-498}, {478,726,6669,3994}};
        for (int[] row : samples) {
            JSONArray neutral = new JSONArray().put(row[0]/1024.0).put(1).put(row[1]/1024.0);
            JSONObject result = Illuminant.estimate(sensor, neutral);
            System.out.println(result);
            check(result != null && Math.abs(result.getInt("cct") - row[2]) <= 1);
            check(Math.abs(result.getDouble("duv") * 1e6 - row[3]) <= 2);
        }
        JSONArray white = new JSONArray("[0.59,1,0.60]");
        check(Illuminant.estimate(null, white) == null);
        check(Illuminant.estimate(sensor, null) == null);
        check(Illuminant.estimate(sensor, new JSONArray("[1,0,1]")) == null);
        check(Illuminant.estimate(sensor, new JSONArray("[1,1]")) == null);
        sensor.put("referenceIlluminant1", 99);
        check(Illuminant.estimate(sensor, white) == null);
        sensor.put("referenceIlluminant1", 21);
        JSONArray zero = new JSONArray("[0,0,0,0,0,0,0,0,0]");
        sensor.put("colorTransform1", zero).put("colorTransform2", zero);
        check(Illuminant.estimate(sensor, white) == null);
        System.out.println("Illuminant tests passed.");
    }
}
