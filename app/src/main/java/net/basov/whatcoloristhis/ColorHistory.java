package net.basov.whatcoloristhis;

import android.content.SharedPreferences;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;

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
        final UUID id;
        final int color;
        final long timestamp;
        final JSONObject wb, device;
        final String original, appVersion;
        final boolean flash;
        final int sampleSize;
        String name;
        String note = "";
        JSONObject cct;

        ColorEntry(int color, String name, long timestamp) {
            this(UUID.randomUUID(), color, name, timestamp, null, null, null, null, false, 0);
        }

        ColorEntry(UUID id, int color, String name, long timestamp, JSONObject wb, String original,
                   JSONObject device, String appVersion, boolean flash, int sampleSize) {
            this.id = id;
            this.color = color;
            this.name = name;
            this.timestamp = timestamp;
            this.wb = wb;
            this.original = original;
            this.device = device;
            this.appVersion = appVersion;
            this.flash = flash;
            this.sampleSize = sampleSize;
        }
    }

    // Old backups lack IDs. Use the same key on every read, even after a rename.
    // The occurrence number preserves repeated captures in a single legacy list.
    private static UUID legacyId(int color, long timestamp, HashMap<String, Integer> occurrences) {
        String key = ColorUtils.hex(color) + "/" + timestamp;
        int occurrence = occurrences.getOrDefault(key, 0);
        occurrences.put(key, occurrence + 1);
        return UUID.nameUUIDFromBytes((key + "/" + occurrence).getBytes(StandardCharsets.UTF_8));
    }

    static ColorEntry find(List<ColorEntry> history, UUID id) {
        for (ColorEntry entry : history) if (entry.id.equals(id)) return entry;
        return null;
    }

    // Resolve matches before the size limit. Replace may reorder existing
    // records, but data from the clipboard cannot rewrite a local measurement.
    static List<ColorEntry> prepareImport(List<ColorEntry> history, List<ColorEntry> incoming,
                                          boolean replace) {
        List<ColorEntry> result = new ArrayList<>();
        int room = LIMIT - (replace ? 0 : history.size());
        for (ColorEntry entry : incoming) {
            if (result.size() >= room) break;
            ColorEntry saved = find(history, entry.id);
            if (saved == null) result.add(entry);
            else if (replace) result.add(saved);
        }
        return result;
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
        HashMap<String, Integer> occurrences = new HashMap<>();
        for (String part : raw.split(",", -1)) {
            int color = Integer.parseInt(part.trim());
            result.add(new ColorEntry(legacyId(color, -1, occurrences), color, name, now,
                    null, null, null, null, false, 0));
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
        obj.put("id", e.id.toString());
        obj.put("name", e.name);
        if (!e.note.isEmpty()) obj.put("note", e.note);
        obj.put("hex", ColorUtils.hex(e.color));
        if (forExport) {
            obj.put("rgb", new JSONArray().put(Color.red(e.color))
                    .put(Color.green(e.color)).put(Color.blue(e.color)));
        }
        obj.put("timestamp", e.timestamp);
        obj.put("cct", e.cct);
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

    private static JSONObject readTemperature(JSONObject data) throws JSONException {
        int estimate = integer(data, "estimated");
        Object value = data.get("duv");
        if (!CctProfile.valid(estimate) || !(value instanceof Number)
                || !(Math.abs(((Number) value).doubleValue()) <= 0.05))
            throw new JSONException("Invalid light temperature");
        JSONObject result = new JSONObject().put("estimated", estimate).put("duv", value);
        if (data.has("calibrated")) {
            int adjusted = integer(data, "calibrated");
            if (!CctProfile.valid(adjusted)) throw new JSONException("Invalid calibrated temperature");
            result.put("calibrated", adjusted);
        }
        return result;
    }

    private static JSONObject readBalance(JSONObject obj) throws JSONException {
        if (!obj.has("wb")) {
            if (obj.has("original")) throw new JSONException("Missing WB");
            return null;
        }
        JSONObject wb = obj.getJSONObject("wb");
        if (!(wb.get("r") instanceof Number) || !(wb.get("g") instanceof Number)
                || !(wb.get("b") instanceof Number)) throw new JSONException("Invalid gains");
        JSONObject clean = gains(wb.getDouble("r"), wb.getDouble("g"), wb.getDouble("b"));
        if (!obj.has("original")) {
            if (wb.has("reference") || wb.has("measured")) throw new JSONException("Missing source");
            return clean;
        }
        if (!text(obj, "original").matches("#[0-9a-fA-F]{6}")) throw new JSONException("Bad source");
        String ref = text(wb, "reference");
        JSONArray rgb = wb.getJSONArray("measured");
        if (!java.util.Arrays.asList(REFERENCES).contains(ref) || rgb.length() != 3)
            throw new JSONException("Invalid reference");
        for (int i = 0; i < 3; i++) {
            if (!(rgb.get(i) instanceof Integer) || rgb.getInt(i) < 0 || rgb.getInt(i) > 255)
                throw new JSONException("Invalid reference channel");
        }
        return clean.put("reference", ref).put("measured", rgb);
    }

    static List<ColorEntry> fromJson(String json) throws JSONException {
        JSONTokener input = new JSONTokener(json);
        JSONArray arr = new JSONArray(input);
        if (input.nextClean() != 0) throw new JSONException("Unexpected data after history");
        List<ColorEntry> result = new ArrayList<>();
        HashSet<UUID> seen = new HashSet<>();
        HashMap<String, Integer> occurrences = new HashMap<>();
        for (int i = 0; i < arr.length(); i++) {
            ColorEntry entry = decode(arr.getJSONObject(i), occurrences);
            if (seen.add(entry.id)) result.add(entry);
        }
        return result;
    }

    private static ColorEntry decode(JSONObject obj, HashMap<String, Integer> occurrences)
            throws JSONException {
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
        UUID id;
        if (obj.has("id")) {
            String value = text(obj, "id");
            if (value.length() != 36) throw new JSONException("Invalid measurement ID");
            id = UUID.fromString(value);
            if (!id.toString().equalsIgnoreCase(value)
                    || (id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0))
                throw new JSONException("Invalid measurement ID");
        } else {
            id = legacyId(color, obj.optLong("timestamp", -1), occurrences);
        }
        JSONObject device = null;
        String appVersion = null;
        int size = 0;
        boolean flash = false;
        if (obj.has("device")) {
            JSONObject d = obj.getJSONObject("device");
            device = new JSONObject().put("manufacturer", text(d, "manufacturer"))
                    .put("model", text(d, "model")).put("camera", text(d, "camera"));
            if (BuildConfig.DIAGNOSTIC && d.optJSONObject("diagnostics") != null)
                device.put("diagnostics", d.getJSONObject("diagnostics"));
            appVersion = text(obj, "appVersion");
            size = integer(obj, "sampleSize");
            if (size < 1 || size > 41 || size % 2 == 0 || !(obj.get("flash") instanceof Boolean))
                throw new JSONException("Bad capture settings");
            flash = obj.getBoolean("flash");
        } else if (obj.has("flash") || obj.has("sampleSize") || obj.has("appVersion")) {
            throw new JSONException("Missing device");
        }
        ColorEntry entry = new ColorEntry(id, color, name, ts, readBalance(obj), obj.optString("original", null),
                device, appVersion, flash, size);
        if (obj.has("cct")) entry.cct = readTemperature(obj.getJSONObject("cct"));
        if (obj.has("note")) entry.note = text(obj, "note");
        return entry;
    }

    private static final String FENCE = "```whatcoloristhis\n";

    static String exportMarkdown(List<ColorEntry> entries) throws JSONException {
        StringBuilder out = new StringBuilder();
        for (ColorEntry entry : entries) {
            if (out.length() > 0) out.append("\n\n");
            out.append(exportItem(entry));
        }
        return out.toString();
    }

    static List<ColorEntry> importMarkdown(String text) throws JSONException {
        String source = text.trim().replace("\r\n", "\n");
        List<ColorEntry> entries = new ArrayList<>();
        HashSet<UUID> seen = new HashSet<>();
        for (String block : source.split("\n(?=" + FENCE + ")")) {
            ColorEntry entry = importItem(block);
            if (seen.add(entry.id)) entries.add(entry);
        }
        return entries;
    }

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
        return decode(obj, new HashMap<>());
    }
}
