package net.basov.whatcoloristhis;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Build;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

final class ProfileDialog {
    private final MainActivity activity;
    private final AppSettings settings;
    private final LinearLayout panel;

    ProfileDialog(MainActivity activity, AppSettings settings) {
        this.activity = activity;
        this.settings = settings;
        panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.dp(16);
        panel.setPadding(pad, pad, pad, pad);
    }

    void show() {
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(panel);
        refresh();
        new AlertDialog.Builder(activity).setTitle("Color temperature calibration")
                .setView(scroll).setPositiveButton("Close", null).show();
    }

    private void button(String label, View.OnClickListener action) {
        Button button = new Button(activity);
        button.setText(label);
        button.setOnClickListener(action);
        panel.addView(button);
    }

    private void message(String text) {
        Toast.makeText(activity, text, Toast.LENGTH_LONG).show();
    }

    private void refresh() {
        panel.removeAllViews();
        CctProfile p = settings.profile();
        TextView description = new TextView(activity);
        description.setText((p == null ? "No profile" : p.summary())
                + "\nOnly temperature estimates change. Color values stay the same.");
        panel.addView(description);
        if (p != null) {
            Switch use = new Switch(activity);
            use.setText("Use calibration profile");
            use.setMinHeight(activity.dp(48));
            use.setChecked(settings.useProfile());
            use.setOnCheckedChangeListener((v, checked) -> settings.enableProfile(checked));
            panel.addView(use);
        }
        button("Import from clipboard", v -> importProfile());
        if (BuildConfig.DIAGNOSTIC) {
            if (activity.acceptsProfile(CctProfile.vl120()))
                button("Use VL120 Q preset", v -> confirm(CctProfile.vl120()));
            button("Create Q from grey history", v -> new Editor(null, true).add());
            button("Create from history", v -> new Editor(null, false).add());
            if (p != null) {
                button("Edit points", v -> new Editor(p, p.qMode).show());
                button("Copy profile", v -> {
                    try {
                        activity.getSystemService(ClipboardManager.class)
                                .setPrimaryClip(ClipData.newPlainText("WCIT profile", p.encode()));
                        message("Profile copied");
                    } catch (JSONException | SecurityException error) { message("Cannot copy profile"); }
                });
            }
        }
        if (p != null) button("Remove profile", v -> new AlertDialog.Builder(activity)
                .setMessage("Remove this profile? Saved measurements will stay unchanged.")
                .setNegativeButton("Cancel", null).setPositiveButton("Remove", (d, i) -> save(null)).show());
    }

    private void importProfile() {
        try {
            ClipData clip = activity.getSystemService(ClipboardManager.class).getPrimaryClip();
            CharSequence text = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).getText();
            if (text == null) { message("Copy a WCIT temperature profile first"); return; }
            CctProfile p = CctProfile.parse(text.toString());
            if (!activity.acceptsProfile(p)) {
                message("Profile does not match the available camera, or the camera is closed.");
                return;
            }
            confirm(p);
        } catch (JSONException | RuntimeException error) { message("Cannot read a valid temperature profile"); }
    }

    private void confirm(CctProfile p) {
        new AlertDialog.Builder(activity).setTitle("Import and enable profile?")
                .setMessage(p.summary() + (settings.profile() == null ? "" : "\nReplaces the saved profile."))
                .setNegativeButton("Cancel", null).setPositiveButton("Import", (d, i) -> save(p)).show();
    }

    private void save(CctProfile p) {
        try {
            settings.saveProfile(p);
            refresh();
        } catch (JSONException error) { message("Cannot save profile"); }
    }

    private final class Editor {
        private CctProfile identity;
        private final TreeMap<Integer, Integer> points;
        private AlertDialog dialog;

        private final boolean qMode;

        private String keyLabel(int k) {
            return qMode ? "Q " + k / 1_000_000.0 : k + " K";
        }

        Editor(CctProfile p, boolean qMode) {
            this.qMode = qMode;
            identity = p;
            points = p == null ? new TreeMap<>() : p.copyPoints();
        }

        void show() {
            if (dialog != null) dialog.dismiss();
            List<Integer> keys = new ArrayList<>(points.keySet());
            String[] labels = new String[keys.size()];
            for (int i = 0; i < keys.size(); i++) {
                int k = keys.get(i);
                labels[i] = keyLabel(k) + " → " + points.get(k) + " K";
            }
            dialog = new AlertDialog.Builder(activity).setTitle("Estimate → Reference")
                    .setItems(labels, (d, i) -> edit(keys.get(i)))
                    .setPositiveButton("Save", null).setNegativeButton("Cancel", null)
                    .setNeutralButton("Add", null).show();
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> add());
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    CctProfile profile = CctProfile.parse(identity.encode(points));
                    if (settings.profile() == null) {
                        save(profile);
                        dialog.dismiss();
                    } else new AlertDialog.Builder(activity).setMessage("Replace and enable this profile?")
                            .setNegativeButton("Cancel", null).setPositiveButton("Replace", (d, i) -> {
                                save(profile);
                                dialog.dismiss();
                            }).show();
                } catch (JSONException error) { message(error.getMessage()); }
            });
        }

        void add() {
            List<ColorHistory.ColorEntry> history = activity.loadHistory();
            if (history == null) return;
            List<String> labels = new ArrayList<>();
            List<Integer> values = new ArrayList<>();
            List<CctProfile> devices = new ArrayList<>();
            for (ColorHistory.ColorEntry entry : history) {
                JSONObject device = entry.device;
                if (device == null) continue;
                JSONObject frame = device.optJSONObject("diagnostics");
                if (frame == null || !frame.optBoolean("matched")) continue;
                int k = qMode ? CctProfile.historyKey(frame, entry.wb) : frame.optInt("cct");
                if ((qMode ? k <= 0 : !CctProfile.valid(k)) || points.containsKey(k)) continue;
                String camera = device.optString("camera");
                String lens = frame.optString("physicalCameraId", "");
                if (!Build.MANUFACTURER.equals(device.optString("manufacturer"))
                        || !Build.MODEL.equals(device.optString("model")) || camera.isEmpty()) continue;
                if (identity != null && !identity.matches(Build.MANUFACTURER, Build.MODEL, camera, lens)) continue;
                labels.add(keyLabel(k) + " · " + entry.name + (entry.note.isEmpty() ? "" : "\n" + entry.note));
                values.add(k);
                CctProfile candidate = new CctProfile(Build.MANUFACTURER, Build.MODEL, camera, lens);
                candidate.qMode = qMode;
                devices.add(candidate);
            }
            if (labels.isEmpty()) {
                message(qMode ? "Use a matched diagnostic capture with Photo grey (18%) WB." : "No more matching measurements with a temperature estimate.");
                return;
            }
            new AlertDialog.Builder(activity).setTitle("Choose a measurement")
                    .setItems(labels.toArray(new String[0]), (d, i) -> {
                        if (identity == null) identity = devices.get(i);
                        edit(values.get(i));
                    }).setNegativeButton("Cancel", null).show();
        }

        private void edit(int k) {
            EditText input = new EditText(activity);
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
            input.setHint("Reference K (1500–25000)");
            boolean existing = points.containsKey(k);
            if (existing) input.setText(String.valueOf(points.get(k)));
            AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle("Estimate " + keyLabel(k))
                    .setView(input).setPositiveButton("OK", null).setNegativeButton("Cancel", null);
            if (existing) builder.setNeutralButton("Remove", (d, i) -> points.remove(k));
            AlertDialog editor = builder.create();
            editor.setOnDismissListener(d -> {
                if (!activity.isFinishing() && !activity.isDestroyed() && !points.isEmpty()) show();
            });
            editor.show();
            editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int y;
                try { y = Integer.parseInt(input.getText().toString()); }
                catch (NumberFormatException error) { y = 0; }
                if (!CctProfile.valid(y)) { input.setError("Enter 1500–25000 K"); return; }
                if ((points.lowerKey(k) != null && points.lowerEntry(k).getValue() >= y)
                        || (points.higherKey(k) != null && points.higherEntry(k).getValue() <= y)) {
                    input.setError("Reference values must increase with the estimates");
                    return;
                }
                points.put(k, y);
                editor.dismiss();
            });
        }
    }
}
