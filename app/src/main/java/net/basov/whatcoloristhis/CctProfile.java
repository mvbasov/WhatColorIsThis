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

    static boolean valid(int value) { return value >= 1500 && value <= 25000; }

    static CctProfile parse(String text) throws JSONException {
        if (text == null || text.length() > 8192) throw new JSONException("Invalid profile");
        org.json.JSONTokener input = new org.json.JSONTokener(text);
        Object value = input.nextValue();
        if (!(value instanceof JSONObject) || input.nextClean() != 0) throw new JSONException("Invalid JSON");
        JSONObject data = (JSONObject) value;
        if (!"wcit-cct-profile".equals(data.opt("type")) || ColorHistory.integer(data, "version") != 1)
            throw new JSONException("Unsupported profile");
        CctProfile p = new CctProfile(ColorHistory.text(data, "manufacturer"),
                ColorHistory.text(data, "model"), ColorHistory.text(data, "camera"),
                ColorHistory.text(data, "physicalCamera"));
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
            if (!valid(x) || !valid(y) || x <= previous || y <= last)
                throw new JSONException("Both columns must increase within 1500–25000 K");
            p.points.put(x, y);
            previous = x;
            last = y;
        }
        return p;
    }

    TreeMap<Integer, Integer> copyPoints() { return new TreeMap<>(points); }

    String summary() {
        return model + " · camera " + camera + (physical.isEmpty() ? "" : " / " + physical)
                + "\n" + points.size() + " points · " + points.firstEntry().getValue()
                + "–" + points.lastEntry().getValue() + " K";
    }

    String encode(Map<Integer, Integer> rows) throws JSONException {
        JSONArray array = new JSONArray();
        for (Map.Entry<Integer, Integer> row : rows.entrySet())
            array.put(new JSONArray().put(row.getKey().intValue()).put(row.getValue().intValue()));
        return new JSONObject().put("type", "wcit-cct-profile").put("version", 1)
                .put("manufacturer", manufacturer).put("model", model)
                .put("camera", camera).put("physicalCamera", physical).put("points", array).toString();
    }

    String encode() throws JSONException { return encode(points); }

    // Zero means outside the measured interval. Do not extrapolate.
    int interpolate(int kelvin) {
        Map.Entry<Integer, Integer> a = points.floorEntry(kelvin), b = points.ceilingEntry(kelvin);
        if (a == null || b == null) return 0;
        if (a.getKey() == kelvin) return a.getValue();
        double fraction = (double) (kelvin - a.getKey()) / (b.getKey() - a.getKey());
        return a.getValue() + (int) Math.round(fraction * (b.getValue() - a.getValue()));
    }
}
