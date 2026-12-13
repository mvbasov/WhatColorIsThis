package net.basov.whatcoloristhis;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import net.basov.whatcoloristhis.ColorHistory.ColorEntry;

import java.util.List;

final class ColorEditorDialog implements SeekBar.OnSeekBarChangeListener {
    private static final int HUE_CIRCLE_DEGREES = 360;
    private static final int HUE_STEP_DEGREES = 30;
    private static final int HSL_PRESET_PERCENT = 50;

    private final MainActivity activity;
    private final float[] hsl = new float[3];
    private int editedColor;
    private View previewSwatch;
    private TextView previewText;
    private TextView rLbl, gLbl, bLbl, hLbl, sLbl, lLbl;
    private SeekBar rSeek, gSeek, bSeek, hSeek, sSeek, lSeek;

    ColorEditorDialog(MainActivity activity) {
        this.activity = activity;
    }

    void show(ColorEntry entry, List<ColorEntry> history, ColorHistory historyStore, Runnable onSaved) {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(activity.dp(20), activity.dp(14), activity.dp(20), activity.dp(8));
        scroll.addView(container);

        LinearLayout previewRow = new LinearLayout(activity);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER_VERTICAL);

        previewSwatch = new View(activity);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(activity.dp(56), activity.dp(56));
        swLp.setMarginEnd(activity.dp(14));
        previewRow.addView(previewSwatch, swLp);

        previewText = new TextView(activity);
        previewText.setTypeface(Typeface.MONOSPACE);
        previewText.setTextSize(13f);
        previewRow.addView(previewText);
        container.addView(previewRow);

        TextView nameLabel = new TextView(activity);
        nameLabel.setText("Name:");
        nameLabel.setPadding(0, activity.dp(12), 0, activity.dp(2));
        container.addView(nameLabel);

        EditText nameInput = new EditText(activity);
        nameInput.setText(entry.name);
        nameInput.setSelection(entry.name.length());
        nameInput.setSingleLine(true);
        container.addView(nameInput);

        rLbl = new TextView(activity);
        rSeek = new SeekBar(activity); rSeek.setMax(255);
        gLbl = new TextView(activity);
        gSeek = new SeekBar(activity); gSeek.setMax(255);
        bLbl = new TextView(activity);
        bSeek = new SeekBar(activity); bSeek.setMax(255);

        hLbl = new TextView(activity);
        hSeek = new SeekBar(activity); hSeek.setMax(HUE_CIRCLE_DEGREES);
        sLbl = new TextView(activity);
        sSeek = new SeekBar(activity); sSeek.setMax(100);
        lLbl = new TextView(activity);
        lSeek = new SeekBar(activity); lSeek.setMax(100);

        TextView rgbHeader = new TextView(activity);
        rgbHeader.setText("RGB");
        rgbHeader.setTypeface(Typeface.DEFAULT_BOLD);
        rgbHeader.setPadding(0, activity.dp(12), 0, activity.dp(4));
        container.addView(rgbHeader);
        container.addView(rLbl); container.addView(rSeek);
        container.addView(gLbl); container.addView(gSeek);
        container.addView(bLbl); container.addView(bSeek);

        TextView hslHeader = new TextView(activity);
        hslHeader.setText("HSL");
        hslHeader.setTypeface(Typeface.DEFAULT_BOLD);
        hslHeader.setPadding(0, activity.dp(12), 0, activity.dp(4));
        container.addView(hslHeader);
        Button hPreset = addHslPresetRow(container, hLbl, hSeek, "Set hue", "Set hue preset");
        Button sPreset = addHslPresetRow(container, sLbl, sSeek, "50%", "Set saturation to 50 percent");
        Button lPreset = addHslPresetRow(container, lLbl, lSeek, "50%", "Set lightness to 50 percent");

        editedColor = entry.color;
        setRgbSliders();
        setHslSliders();
        updateReadout();

        rSeek.setOnSeekBarChangeListener(this);
        gSeek.setOnSeekBarChangeListener(this);
        bSeek.setOnSeekBarChangeListener(this);
        hSeek.setOnSeekBarChangeListener(this);
        sSeek.setOnSeekBarChangeListener(this);
        lSeek.setOnSeekBarChangeListener(this);

        hPreset.setOnClickListener(v -> {
            String[] hues = new String[HUE_CIRCLE_DEGREES / HUE_STEP_DEGREES];
            for (int i = 0; i < hues.length; i++) {
                hues[i] = (i * HUE_STEP_DEGREES) + "°";
            }
            new AlertDialog.Builder(activity)
                    .setTitle("Set hue")
                    .setItems(hues, (d, which) -> {
                        hSeek.setProgress(which * HUE_STEP_DEGREES);
                        updateFromHsl();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        sPreset.setOnClickListener(v -> {
            sSeek.setProgress(HSL_PRESET_PERCENT);
            updateFromHsl();
        });
        lPreset.setOnClickListener(v -> {
            lSeek.setProgress(HSL_PRESET_PERCENT);
            updateFromHsl();
        });

        new AlertDialog.Builder(activity)
                .setTitle("Edit Color")
                .setView(scroll)
                .setPositiveButton("Save", (d, w) -> {
                    long now = System.currentTimeMillis();
                    String newName = nameInput.getText().toString().trim();
                    entry.color = editedColor;
                    entry.name = newName.isEmpty() ? ColorHistory.formatTimestamp(now) : newName;
                    entry.timestamp = now;
                    historyStore.save(history);
                    onSaved.run();
                    Toast.makeText(activity, "Updated " + entry.name, Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Save as New", (d, w) -> {
                    long now = System.currentTimeMillis();
                    String newName = nameInput.getText().toString().trim();
                    if (newName.isEmpty() || newName.equals(entry.name)) {
                        newName = ColorHistory.formatTimestamp(now);
                    }
                    ColorHistory.prepend(history, new ColorEntry(editedColor, newName, now));
                    historyStore.save(history);
                    onSaved.run();
                    Toast.makeText(activity, "Saved new: " + newName, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private Button addHslPresetRow(LinearLayout container, TextView label, SeekBar seek,
                                   String buttonText, String description) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button preset = new Button(activity);
        preset.setText(buttonText);
        preset.setContentDescription(description);
        row.addView(preset, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        container.addView(row);
        container.addView(seek);
        return preset;
    }

    @Override
    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
        if (!fromUser) return;
        if (seekBar == rSeek || seekBar == gSeek || seekBar == bSeek) {
            editedColor = Color.rgb(rSeek.getProgress(), gSeek.getProgress(), bSeek.getProgress());
            setHslSliders();
            updateReadout();
        } else {
            updateFromHsl();
        }
    }

    @Override public void onStartTrackingTouch(SeekBar seekBar) {}
    @Override public void onStopTrackingTouch(SeekBar seekBar) {}

    private void updateFromHsl() {
        editedColor = ColorUtils.hslToRgb(hSeek.getProgress(), sSeek.getProgress(), lSeek.getProgress());
        setRgbSliders();
        updateReadout();
    }

    private void setRgbSliders() {
        rSeek.setProgress(Color.red(editedColor));
        gSeek.setProgress(Color.green(editedColor));
        bSeek.setProgress(Color.blue(editedColor));
    }

    private void setHslSliders() {
        ColorUtils.rgbToHsl(rSeek.getProgress(), gSeek.getProgress(), bSeek.getProgress(), hsl);
        hSeek.setProgress(Math.round(hsl[0]));
        sSeek.setProgress(Math.round(hsl[1]));
        lSeek.setProgress(Math.round(hsl[2]));
    }

    private void updateReadout() {
        int c = editedColor;
        int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
        // Show the selected HSL values without rounding them through RGB.
        int hi = hSeek.getProgress(), si = sSeek.getProgress(), li = lSeek.getProgress();

        previewSwatch.setBackgroundColor(c);
        String hex = String.format("#%06X", (0xFFFFFF & c));
        previewText.setText(hex + "\nRGB(" + r + ", " + g + ", " + b + ")\nHSL(" + hi + "°, " + si + "%, " + li + "%)");

        rLbl.setText("R: " + r);
        gLbl.setText("G: " + g);
        bLbl.setText("B: " + b);
        hLbl.setText("H: " + hi + "°");
        sLbl.setText("S: " + si + "%");
        lLbl.setText("L: " + li + "%");
    }
}
