package net.basov.whatcoloristhis;

import android.content.SharedPreferences;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class ColorHistory {
    static final String[] REFERENCES = {"paper", "photo_white", "photo_grey_18"};
    static final int LIMIT = 50;
    private static final String KEY_HISTORY = "color_history";

    private static SimpleDateFormat timestampFormat;

    private final SharedPreferences prefs;

    ColorHistory(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    static final class ColorEntry {
        int color;
        String name;
        long timestamp;
        JSONObject wb, device;
        String original, appVersion;
        boolean flash;
        int sampleSize;

        void updateColor(int value, long now) {
            if (color == value) return;
            color = value;
            timestamp = now;
            wb = device = null;
            original = appVersion = null;
            flash = false;
            sampleSize = 0;
        }

        ColorEntry(int color, String name, long timestamp) {
            this.color = color;
            this.name = name;
            this.timestamp = timestamp;
        }
    }

    static synchronized String formatTimestamp(long millis) {
        if (timestampFormat == null) {
            timestampFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        } else {
            timestampFormat.setTimeZone(TimeZone.getDefault());
        }
        return timestampFormat.format(new Date(millis));
    }

    Object storedValue() {
        return prefs.getAll().get(KEY_HISTORY);
    }

    static List<ColorEntry> parseStored(Object stored) throws JSONException {
        if (stored == null) return new ArrayList<>();
        if (!(stored instanceof String)) throw new JSONException("Invalid history type");
        String raw = ((String) stored).trim();
        if (raw.startsWith("[")) return fromJson(raw);

        // Read history saved in the legacy comma-separated format.
        List<ColorEntry> result = new ArrayList<>();
        if (raw.isEmpty()) return result;
        long now = System.currentTimeMillis();
        String name = formatTimestamp(now);
        for (String part : raw.split(",", -1)) {
            int color = Integer.parseInt(part.trim());
            result.add(new ColorEntry(color, name, now));
        }
        return result;
    }

    void save(List<ColorEntry> history) {
        prefs.edit().putString(KEY_HISTORY, toJsonArray(history, false).toString()).apply();
    }

    void reset() {
        prefs.edit().remove(KEY_HISTORY).apply();
    }

    static void prepend(List<ColorEntry> history, ColorEntry entry) {
        history.add(0, entry);
        if (history.size() > LIMIT) history.subList(LIMIT, history.size()).clear();
    }

    private static JSONArray toJsonArray(List<ColorEntry> history, boolean forExport) {
        JSONArray arr = new JSONArray();
        for (ColorEntry e : history) {
            try {
                arr.put(encode(e, forExport));
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        return arr;
    }

    private static JSONObject encode(ColorEntry e, boolean forExport) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("name", e.name);
        obj.put("hex", ColorUtils.hex(e.color));
        if (forExport) {
            obj.put("rgb", new JSONArray().put(Color.red(e.color))
                    .put(Color.green(e.color)).put(Color.blue(e.color)));
        }
        obj.put("timestamp", e.timestamp);
        obj.put("wb", e.wb).put("original", e.original);
        if (e.device != null) {
            obj.put("device", e.device).put("flash", e.flash)
                    .put("sampleSize", e.sampleSize).put("appVersion", e.appVersion);
        }
        return obj;
    }

    static JSONObject gains(double r, double g, double b) throws JSONException {
        if (!(r > 0 && g > 0 && b > 0 && r <= 2 && g <= 2 && b <= 2))
            throw new JSONException("Invalid WB gains");
        return new JSONObject().put("r", r).put("g", g).put("b", b);
    }

    static String toJson(List<ColorEntry> history) {
        JSONArray arr = toJsonArray(history, true);
        try {
            return arr.toString(2);
        } catch (JSONException e) {
            return arr.toString();
        }
    }

    static int integer(JSONObject obj, String key) throws JSONException {
        Object n = obj.get(key);
        if (!(n instanceof Integer)) throw new JSONException("Expected integer " + key);
        return (Integer) n;
    }

    static String text(JSONObject obj, String key) throws JSONException {
        Object value = obj.get(key);
        if (!(value instanceof String)) throw new JSONException("Expected text " + key);
        return (String) value;
    }

    private static void readMeasurement(JSONObject obj, ColorEntry entry) throws JSONException {
        if (obj.has("device")) {
            JSONObject d = obj.getJSONObject("device");
            entry.device = new JSONObject().put("manufacturer", text(d, "manufacturer"))
                    .put("model", text(d, "model")).put("camera", text(d, "camera"));
            entry.appVersion = text(obj, "appVersion");
            entry.sampleSize = integer(obj, "sampleSize");
            if (entry.sampleSize < 1 || entry.sampleSize > 41 || entry.sampleSize % 2 == 0
                    || !(obj.get("flash") instanceof Boolean)) throw new JSONException("Bad capture settings");
            entry.flash = obj.getBoolean("flash");
        } else if (obj.has("flash") || obj.has("sampleSize") || obj.has("appVersion")) {
            throw new JSONException("Missing device");
        }
        if (!obj.has("original")) {
            if (entry.wb != null && (obj.getJSONObject("wb").has("reference")
                    || obj.getJSONObject("wb").has("measured"))) throw new JSONException("Missing source");
            return; // Early history records contain gains only.
        }
        entry.original = text(obj, "original");
        if (entry.wb == null || !entry.original.matches("#[0-9a-fA-F]{6}"))
            throw new JSONException("Bad source");
        JSONObject wb = obj.getJSONObject("wb");
        String ref = text(wb, "reference");
        JSONArray rgb = wb.getJSONArray("measured");
        if (!java.util.Arrays.asList(REFERENCES).contains(ref) || rgb.length() != 3)
            throw new JSONException("Invalid reference");
        for (int i = 0; i < 3; i++) {
            if (!(rgb.get(i) instanceof Integer) || rgb.getInt(i) < 0 || rgb.getInt(i) > 255)
                throw new JSONException("Invalid reference channel");
        }
        entry.wb.put("reference", ref).put("measured", rgb);
    }

    static List<ColorEntry> fromJson(String json) throws JSONException {
        JSONTokener input = new JSONTokener(json);
        JSONArray arr = new JSONArray(input);
        if (input.nextClean() != 0) throw new JSONException("Unexpected data after history");
        List<ColorEntry> result = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            result.add(decode(obj));
        }
        return result;
    }

    private static ColorEntry decode(JSONObject obj) throws JSONException {
        int color;
        if (obj.has("hex")) {
            color = Color.parseColor(obj.getString("hex"));
        } else if (obj.has("color")) {
            color = Integer.parseInt(obj.get("color").toString());
        } else {
            throw new JSONException("Missing color");
        }
        long ts = obj.optLong("timestamp", System.currentTimeMillis());
        String name = obj.optString("name", "");
        if (name.trim().isEmpty()) name = formatTimestamp(ts);
        ColorEntry entry = new ColorEntry(color, name, ts);
        if (obj.has("wb")) {
            JSONObject wb = obj.getJSONObject("wb");
            if (!(wb.get("r") instanceof Number) || !(wb.get("g") instanceof Number)
                    || !(wb.get("b") instanceof Number)) throw new JSONException("Invalid gains");
            entry.wb = gains(wb.getDouble("r"), wb.getDouble("g"), wb.getDouble("b"));
        }
        readMeasurement(obj, entry);
        return entry;
    }

    private static final String FENCE = "```whatcoloristhis\n";

    static String exportItem(ColorEntry entry) throws JSONException {
        // Keep links out of OMN-Go's bookmark detector and names inside the fence.
        String json = encode(entry, false).put("version", 1).toString(2)
                .replace("://", ":\\u002f\\u002f").replace("`", "\\u0060")
                .replace("'", "\\u0027")
                .replace("<", "\\u003c").replace(">", "\\u003e");
        return FENCE + json + "\n```";
    }

    static ColorEntry importItem(String text) throws JSONException {
        String json = text.trim().replace("\r\n", "\n");
        if (json.startsWith(FENCE) && json.endsWith("\n```") && json.length() > FENCE.length() + 4)
            json = json.substring(FENCE.length(), json.length() - 4).trim();
        if (!json.startsWith("{") || !json.endsWith("}")) throw new JSONException("Expected one item");
        JSONTokener input = new JSONTokener(json);
        JSONObject obj = new JSONObject(input);
        Object time = obj.get("timestamp");
        if (input.nextClean() != 0 || integer(obj, "version") != 1
                || !(time instanceof Long || time instanceof Integer)
                || obj.getLong("timestamp") < 0 || obj.getLong("timestamp") > 8640000000000000L
                || text(obj, "name").trim().isEmpty() || !text(obj, "hex").matches("#[0-9a-fA-F]{6}"))
            throw new JSONException("Invalid measurement");
        return decode(obj);
    }
}
