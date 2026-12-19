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
        JSONObject wb;

        void updateColor(int value, long now) {
            if (color == value) return;
            color = value;
            timestamp = now;
            wb = null;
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
                JSONObject obj = new JSONObject();
                obj.put("name", e.name);
                obj.put("hex", ColorUtils.hex(e.color));
                if (forExport) {
                    obj.put("rgb", new JSONArray().put(Color.red(e.color))
                            .put(Color.green(e.color)).put(Color.blue(e.color)));
                }
                obj.put("timestamp", e.timestamp);
                obj.put("wb", e.wb);
                arr.put(obj);
            } catch (JSONException ignored) {}
        }
        return arr;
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

    static List<ColorEntry> fromJson(String json) throws JSONException {
        JSONTokener input = new JSONTokener(json);
        JSONArray arr = new JSONArray(input);
        if (input.nextClean() != 0) throw new JSONException("Unexpected data after history");
        List<ColorEntry> result = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            int color;
            if (obj.has("hex")) {
                color = Color.parseColor(obj.getString("hex"));
            } else if (obj.has("color")) {
                color = Integer.parseInt(obj.get("color").toString());
            } else {
                throw new JSONException("Missing color at index " + i);
            }
            long ts = obj.optLong("timestamp", System.currentTimeMillis());
            String name = obj.optString("name", "").trim();
            if (name.isEmpty()) name = formatTimestamp(ts);
            ColorEntry entry = new ColorEntry(color, name, ts);
            if (obj.has("wb")) {
                JSONObject wb = obj.getJSONObject("wb");
                entry.wb = gains(wb.getDouble("r"), wb.getDouble("g"), wb.getDouble("b"));
            }
            result.add(entry);
        }
        return result;
    }
}
