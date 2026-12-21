package net.basov.whatcoloristhis;

import android.content.SharedPreferences;
import net.basov.whatcoloristhis.ColorHistory.ColorEntry;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.List;

public final class MeasurementTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void reject(String text) {
        try {
            ColorHistory.importItem(text);
            throw new AssertionError("Accepted invalid item: " + text);
        } catch (JSONException | IllegalArgumentException expected) {
            // No change to history.
        }
    }

    public static void main(String[] args) throws Exception {
        JSONObject wb = ColorHistory.gains(0.9f, 1, 1.125f).put("reference", "photo_grey_18")
                .put("measured", new JSONArray("[200,180,160]"));
        JSONObject device = new JSONObject().put("manufacturer", "Example")
                .put("model", "Phone").put("camera", "0");
        ColorEntry sample = new ColorEntry(java.util.UUID.randomUUID(), 0xffb4875a, "Дуб · Oak",
                1797704130000L, wb, "#C88750", device, "2.14.0", true, 21);
        String plain = ColorHistory.exportItem(sample);
        check(!plain.contains("\"note\"") && ColorHistory.importItem(plain).note.isEmpty());
        sample.note = "Стол · oak\n\"West\" ``` <script> https://example.org";
        String block = ColorHistory.exportItem(sample);
        check(!block.contains("<script>") && !block.contains("://"));
        String json = block.substring(block.indexOf('{'), block.lastIndexOf('}') + 1);
        for (String input : List.of(block, json, block.replace("\n", "\r\n"))) {
            ColorEntry restored = ColorHistory.importItem(input);
            check(ColorHistory.exportItem(restored).equals(block));
            check(restored.note.equals(sample.note));
            check(restored.timestamp == sample.timestamp && restored.color == sample.color);
            check(restored.flash && restored.sampleSize == 21 && restored.original.equals("#C88750"));
            check(restored.wb.getDouble("r") == (double) 0.9f);
            check(restored.wb.getJSONArray("measured").getInt(2) == 160);
            check(restored.device.getString("camera").equals("0"));
            check(restored.appVersion.equals("2.14.0"));
        }
        ColorHistory store = new ColorHistory(new SharedPreferences());
        store.save(List.of(sample));
        List<ColorEntry> saved = ColorHistory.parseStored(store.storedValue());
        check(ColorHistory.exportItem(ColorHistory.fromJson(ColorHistory.toJson(saved)).get(0)).equals(block));
        ColorEntry renamed = saved.get(0);
        renamed.name = "Wood";
        store.save(saved);
        ColorEntry copy = ColorHistory.parseStored(store.storedValue()).get(0);
        check(copy.id.equals(sample.id) && copy.timestamp == sample.timestamp);
        check(copy.name.equals("Wood") && copy.wb.getDouble("r") == (double) 0.9f);
        check(copy.note.equals(sample.note));
        JSONObject frame = new JSONObject().put("timestampNs", 12345678901234L)
                .put("matched", true).put("iso", 160).put("awbLock", true)
                .put("cct", 4213).put("duv", -0.002386).put("matrixCameraId", "2")
                .put("logicalEstimate", new JSONObject().put("cct", 4200).put("duv", 0.002))
                .put("sensor", new JSONObject().put("referenceIlluminant1", 21)
                        .put("colorTransform1", new JSONArray("[1,-0.25,0,0,1,0,0,0,1]")))
                .put("neutralColorPoint", new JSONArray("[0.62,1,0.72]"))
                .put("lastCalibrationFrame", new JSONObject().put("exposureNs", 8000000)
                        .put("neutralColorPoint", new JSONArray("[0.6,1,0.7]")));
        copy.device.put("diagnostics", frame);
        store.save(List.of(copy));
        ColorEntry restoredFrame = ColorHistory.fromJson(ColorHistory.toJson(
                ColorHistory.parseStored(store.storedValue()))).get(0);
        check(restoredFrame.device.has("diagnostics") == BuildConfig.DIAGNOSTIC);
        if (BuildConfig.DIAGNOSTIC) {
            check(restoredFrame.device.getJSONObject("diagnostics").toString().equals(frame.toString()));
            check(ColorHistory.importItem(ColorHistory.exportItem(restoredFrame))
                    .device.getJSONObject("diagnostics").getInt("iso") == 160);
        }
        copy.device.remove("diagnostics");
        copy.cct = new JSONObject().put("estimated", 4450).put("calibrated", 5000).put("duv", -0.004099);
        store.save(List.of(copy));
        List<ColorEntry> snapshot = ColorHistory.parseStored(store.storedValue());
        ColorEntry measured = ColorHistory.fromJson(ColorHistory.toJson(snapshot)).get(0);
        check(ColorHistory.importItem(ColorHistory.exportItem(measured)).cct.toString().equals(copy.cct.toString()));
        copy.cct.remove("calibrated");
        check(measured.cct.getInt("calibrated") == 5000);
        check(!ColorHistory.importItem(ColorHistory.exportItem(copy)).cct.has("calibrated"));
        for (Object bad : List.of("wrong", new JSONObject(), new JSONObject().put("estimated", 5000)
                .put("duv", 1), new JSONObject().put("estimated", 4000).put("duv", 0).put("calibrated", -1)))
            reject(new JSONObject(json).put("cct", bad).toString());
        copy.cct = null;
        copy.note = "";
        check(ColorHistory.importItem(ColorHistory.exportItem(copy)).note.isEmpty());
        check(copy.original.equals(sample.original) && copy.color == sample.color);
        for (Object id : List.of("", "bad", 123, "1-2-3-4-5", "00000000-0000-0000-0000-000000000000"))
            reject(new JSONObject(json).put("id", id).toString());
        check(ColorHistory.importItem(new JSONObject(json).put("id",
                sample.id.toString().toUpperCase(java.util.Locale.ROOT)).toString()).id.equals(sample.id));
        ColorEntry legacy = new ColorEntry(0xff146382, "Blue", 1);
        check(ColorHistory.importItem(ColorHistory.exportItem(legacy)).wb == null);
        reject(block + "\n" + block);
        reject("[]");
        reject(block.replace("whatcoloristhis", "json"));
        reject(json + " text");
        for (Object[] pair : new Object[][]{{"version", 2}, {"sampleSize", 4}, {"hex", "#ff"},
                {"timestamp", -1}, {"note", 12}, {"note", JSONObject.NULL}, {"name", false}, {"flash", "true"}, {"original", "#123"}})
            reject(new JSONObject(json).put((String) pair[0], pair[1]).toString());
        for (Object[] pair : new Object[][]{{"measured", new JSONArray("[0,0,256]")},
                {"r", 0}, {"g", "1"}, {"reference", "unknown"}}) {
            JSONObject bad = new JSONObject(json);
            bad.getJSONObject("wb").put((String) pair[0], pair[1]);
            reject(bad.toString());
        }
        legacy.name = "O'Brien https://example.org/夜 <img> ``` \"\\\n";
        String escaped = ColorHistory.exportItem(legacy);
        check(!escaped.contains("'") && !escaped.contains("://") && !escaped.contains("<img>"));
        check(ColorHistory.importItem(escaped).name.equals(legacy.name));
        check(ColorHistory.exportMarkdown(List.of()).isEmpty());
        check(ColorHistory.exportMarkdown(List.of(sample)).equals(block));
        List<ColorEntry> batch = new java.util.ArrayList<>(List.of(sample, legacy));
        while (batch.size() < ColorHistory.LIMIT)
            batch.add(new ColorEntry(0xff000000, "Same color", 1));
        String markdown = ColorHistory.exportMarkdown(batch);
        check(markdown.startsWith(block + "\n\n" + escaped + "\n\n"));
        List<ColorEntry> restored = ColorHistory.importMarkdown(markdown.replace("\n", "\r\n"));
        check(restored.size() == ColorHistory.LIMIT);
        check(ColorHistory.exportMarkdown(restored).equals(markdown));
        check(ColorHistory.importMarkdown(markdown + "\n\n" + block).size() == ColorHistory.LIMIT);
        check(ColorHistory.importMarkdown(json).get(0).id.equals(sample.id));
        try {
            ColorHistory.importMarkdown(block + "\n\n" + escaped.replace("whatcoloristhis", "bad"));
            throw new AssertionError("Accepted damaged batch");
        } catch (JSONException expected) {
            // Reject the entire batch before preview.
        }
        if (args.length == 1) {
            System.out.println(block + "\n\n" + escaped);
        } else {
            System.out.println("Measurement exchange tests passed.");
        }
    }
}
