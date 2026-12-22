package net.basov.whatcoloristhis;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;
import java.util.TreeMap;

final class CctProfile {
    static final int LIMIT = 50;
    final String manufacturer, model, camera, physical;
    private final TreeMap<Integer, Integer> points = new TreeMap<>();

    CctProfile(String manufacturer, String model, String camera, String physical) {
        this.manufacturer = manufacturer;
        this.model = model;
        this.camera = camera;
        this.physical = physical;
    }

    boolean matches(String make, String phone, String id, String lens) {
        return manufacturer.equals(make) && model.equals(phone)
                && camera.equals(id) && physical.equals(lens);
    }

    // Version 2 stores Q in millionths so profiles round-trip as integer pairs.
    boolean qMode;

    static int qKey(double red, double blue, double wbRed, double wbBlue) {
        if (!(red > 0 && blue > 0 && wbRed > 0 && wbBlue > 0)) return 0;
        double ratio = wbRed / wbBlue;
        double scaled = 1_000_000 * (red / blue) * ratio * Math.sqrt(ratio);
        return scaled > 0 && scaled <= Integer.MAX_VALUE ? (int) Math.round(scaled) : 0;
    }

    static int historyKey(JSONObject frame, JSONObject wb) {
        if (wb == null || !"photo_grey_18".equals(wb.optString("reference"))) return 0;
        JSONObject ref = frame.optJSONObject("lastCalibrationFrame");
        if (ref == null || !ref.optBoolean("matched") || !valid(ref.optInt("cct"))
                || !frame.optString("physicalCameraId").equals(ref.optString("physicalCameraId"))) return 0;
        JSONArray gains = ref.optJSONArray("gainsRggb");
        return gains == null || gains.length() != 4 ? 0 : qKey(gains.optDouble(0),
                gains.optDouble(3), wb.optDouble("r"), wb.optDouble("b"));
    }

    static CctProfile vl120() {
        CctProfile p = new CctProfile("OnePlus", "CPH2447", "0", "2");
        p.qMode = true;
        p.points.put(364056, 2500);
        p.points.put(938984, 5000);
        p.points.put(1430167, 8000);
        p.points.put(1708419, 9000);
        return p;
    }

    static boolean valid(int value) { return value >= 1500 && value <= 25000; }

    static CctProfile parse(String text) throws JSONException {
        if (text == null || text.length() > 8192) throw new JSONException("Invalid profile");
        org.json.JSONTokener input = new org.json.JSONTokener(text);
        Object value = input.nextValue();
        if (!(value instanceof JSONObject) || input.nextClean() != 0) throw new JSONException("Invalid JSON");
        JSONObject data = (JSONObject) value;
        int version = ColorHistory.integer(data, "version");
        boolean q = BuildConfig.DIAGNOSTIC && version == 2
                && "q15-mired-1e6".equals(data.opt("algorithm"));
        if (!"wcit-cct-profile".equals(data.opt("type")) || (version != 1 && !q))
            throw new JSONException("Unsupported profile");
        CctProfile p = new CctProfile(ColorHistory.text(data, "manufacturer"),
                ColorHistory.text(data, "model"), ColorHistory.text(data, "camera"),
                ColorHistory.text(data, "physicalCamera"));
        p.qMode = q;
        if (p.manufacturer.trim().isEmpty() || p.model.trim().isEmpty() || p.camera.trim().isEmpty())
            throw new JSONException("Missing camera identity");
        JSONArray rows = data.getJSONArray("points");
        if (rows.length() < 2 || rows.length() > LIMIT) throw new JSONException("Use 2–50 points");
        int previous = 0, last = 0;
        for (int i = 0; i < rows.length(); i++) {
            JSONArray pair = rows.getJSONArray(i);
            if (pair.length() != 2 || !(pair.get(0) instanceof Integer) || !(pair.get(1) instanceof Integer))
                throw new JSONException("Expected integer pairs");
            int x = pair.getInt(0), y = pair.getInt(1);
            if ((!q && !valid(x)) || !valid(y) || x <= previous || y <= last)
                throw new JSONException(q ? "Use increasing positive Q values and increasing references in 1500–25000 K"
                        : "Both columns must increase within 1500–25000 K");
            p.points.put(x, y);
            previous = x;
            last = y;
        }
        return p;
    }

    TreeMap<Integer, Integer> copyPoints() { return new TreeMap<>(points); }

    String summary() {
        return (qMode ? "Q · grey 18% · " : "") + model + " · camera " + camera + (physical.isEmpty() ? "" : " / " + physical)
                + "\n" + points.size() + " points · " + points.firstEntry().getValue()
                + "–" + points.lastEntry().getValue() + " K";
    }

    String encode(Map<Integer, Integer> rows) throws JSONException {
        JSONArray array = new JSONArray();
        for (Map.Entry<Integer, Integer> row : rows.entrySet())
            array.put(new JSONArray().put(row.getKey().intValue()).put(row.getValue().intValue()));
        return new JSONObject().put("type", "wcit-cct-profile").put("version", qMode ? 2 : 1)
                .put("algorithm", qMode ? "q15-mired-1e6" : null)
                .put("manufacturer", manufacturer).put("model", model)
                .put("camera", camera).put("physicalCamera", physical).put("points", array).toString();
    }

    String encode() throws JSONException { return encode(points); }

    // Zero means outside the measured interval. Do not extrapolate.
    int interpolate(int key) {
        Map.Entry<Integer, Integer> a = points.floorEntry(key), b = points.ceilingEntry(key);
        if (a == null || b == null) return 0;
        if (a.getKey() == key) return a.getValue();
        double fraction = (double) (key - a.getKey()) / (b.getKey() - a.getKey());
        if (qMode) return (int) Math.round(1.0 / ((1 - fraction) / a.getValue() + fraction / b.getValue()));
        return a.getValue() + (int) Math.round(fraction * (b.getValue() - a.getValue()));
    }
}
