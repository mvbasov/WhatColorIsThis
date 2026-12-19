package net.basov.whatcoloristhis;

import android.content.SharedPreferences;
import net.basov.whatcoloristhis.ColorHistory.ColorEntry;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.TimeZone;

public final class ColorHistoryTest {
    public static void main(String[] args) throws JSONException {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        checkTimestamp();
        ColorEntry sample = new ColorEntry(0xffb4875a, "Oak", 7);
        sample.wb = ColorHistory.gains(0.9f, 1, 1.125f);
        ColorEntry copy = ColorHistory.fromJson(ColorHistory.toJson(List.of(sample))).get(0);
        copy.updateColor(copy.color, 8);
        check(copy.timestamp == 7 && copy.wb.getDouble("r") == (double) 0.9f, "Keep exact gains");
        copy.updateColor(0xff112233, 9);
        check(copy.wb == null && copy.timestamp == 9, "Clear calibration after edit");
        checkExport();
        checkCompactStorage();
        checkLegacyFormats();
        checkInvalidHistory();
        checkLimitAndReset();
        System.out.println("Color history tests passed.");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void checkTimestamp() {
        check(ColorHistory.formatTimestamp(0).equals("1970-01-01 00:00:00"), "UTC timestamp");
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-03:30"));
            check(ColorHistory.formatTimestamp(0).equals("1969-12-31 20:30:00"),
                    "Time zone change across midnight");
            check(ColorHistory.formatTimestamp(12601000L).equals("1970-01-01 00:00:01"),
                    "New time in the same zone");
        } finally {
            TimeZone.setDefault(original);
        }
        check(ColorHistory.formatTimestamp(0).equals("1970-01-01 00:00:00"), "Return to UTC");
    }

    private static void checkExport() throws JSONException {
        String name = "Синий \"sky\"\n\\";
        long time = 1700000000123L;
        String json = ColorHistory.toJson(List.of(
                new ColorEntry(0xff04abcd, name, time),
                new ColorEntry(0xff04abcd, "Duplicate", time + 1)));
        JSONObject first = new JSONArray(json).getJSONObject(0);
        check(first.getString("hex").equals("#04ABCD"), "HEX format");
        JSONArray rgb = first.getJSONArray("rgb");
        check(rgb.length() == 3 && rgb.getInt(0) == 4 && rgb.getInt(1) == 171
                && rgb.getInt(2) == 205, "RGB channels");
        check(first.getString("name").equals(name) && first.getLong("timestamp") == time,
                "Exported name and timestamp");
        List<ColorEntry> entries = ColorHistory.fromJson(json);
        check(entries.size() == 2 && entries.get(0).name.equals(name)
                && entries.get(0).color == 0xff04abcd && entries.get(0).timestamp == time
                && entries.get(1).name.equals("Duplicate") && entries.get(1).color == 0xff04abcd,
                "Round trip, escaping and duplicate order");
    }

    private static void checkCompactStorage() throws JSONException {
        SharedPreferences prefs = new SharedPreferences();
        ColorHistory store = new ColorHistory(prefs);
        String old = ColorHistory.toJson(List.of(
                new ColorEntry(0xff00000a, "Blue \"夜\"\nline", 1700000000123L),
                new ColorEntry(0xff00000a, "Duplicate", 0)));
        prefs.edit().putString("color_history", old).apply();
        List<ColorEntry> entries = ColorHistory.parseStored(store.storedValue());
        check(old.equals(store.storedValue()), "Reading must not rewrite saved history");
        store.save(entries);
        String saved = (String) store.storedValue();
        JSONArray array = new JSONArray(saved);
        check(saved.equals(array.toString()), "Compact preference JSON");
        check(!array.getJSONObject(0).has("rgb") && !array.getJSONObject(1).has("rgb"),
                "RGB is only needed for export");
        check(old.equals(ColorHistory.toJson(ColorHistory.parseStored(saved))),
                "Preserve export after saving and reloading");
        store.save(List.of());
        check("[]".equals(store.storedValue()), "Save empty history");
    }

    private static void checkLegacyFormats() throws JSONException {
        check(ColorHistory.parseStored(null).isEmpty(), "Missing history");
        check(ColorHistory.parseStored("  ").isEmpty(), "Blank history");
        check(ColorHistory.parseStored("[]").isEmpty(), "Empty JSON");
        List<ColorEntry> entries = ColorHistory.parseStored(" -16777216, -1 ");
        check(entries.size() == 2 && entries.get(0).color == 0xff000000
                && entries.get(1).color == 0xffffffff, "Legacy integer list");
        entries = ColorHistory.parseStored("[{\"color\":-65536,\"timestamp\":0,\"name\":\"  \"}]");
        check(entries.get(0).color == 0xffff0000, "Legacy JSON integer");
        check(entries.get(0).name.equals("1970-01-01 00:00:00"), "Timestamp fallback");
    }

    private static void checkInvalidHistory() {
        for (Object bad : List.of(42, "[", "[]extra", "[{}]", "[{\"hex\":\"#xyzxyz\"}]",
                "[{\"color\":1.5}]", "[{\"color\":-1},{}]", "1,bad", "1,", "1,,2")) {
            try {
                ColorHistory.parseStored(bad);
                throw new AssertionError("Accepted invalid history: " + bad);
            } catch (JSONException | IllegalArgumentException expected) {
                // Reject the entire history, including a valid prefix.
            }
        }
    }

    private static void checkLimitAndReset() throws JSONException {
        SharedPreferences prefs = new SharedPreferences();
        prefs.edit().putString("setting", "keep").putString("color_history", "-1").apply();
        ColorHistory store = new ColorHistory(prefs);
        List<ColorEntry> entries = ColorHistory.parseStored(store.storedValue());
        check(entries.size() == 1 && entries.get(0).color == -1, "Existing preference key");
        for (int i = 0; i < 51; i++) {
            ColorHistory.prepend(entries, new ColorEntry(0xff000000 | i, "Entry " + i, i));
        }
        store.save(entries);
        entries = ColorHistory.parseStored(prefs.getAll().get("color_history"));
        check(entries.size() == 50, "History limit");
        for (int i = 0; i < 50; i++) {
            check(entries.get(i).timestamp == 50 - i, "Wrong order at " + i);
        }
        store.reset();
        check(store.storedValue() == null && "keep".equals(prefs.getAll().get("setting")),
                "Reset must remove only history");
    }
}
