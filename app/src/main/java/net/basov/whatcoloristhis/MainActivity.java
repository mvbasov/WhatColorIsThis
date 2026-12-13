package net.basov.whatcoloristhis;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import net.basov.whatcoloristhis.ColorHistory.ColorEntry;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_CAMERA = 100;
    private static final String PREFS_NAME = "color_picker_prefs";

    private static final int ARC_EDGE_PADDING_DP = 24;
    private static final double COS_45_DEGREES = 0.7071;

    private AppSettings settings;
    private ColorHistory historyStore;
    private CameraController camera;
    private ReticleView reticle;
    private LinearLayout infoPill;
    private View colorSwatch;
    private TextView hexLabel;
    private ImageButton historyButton;
    private ImageButton captureButton;
    private ImageButton flashButton;
    private ImageButton configButton;

    private boolean permissionRequested = false;
    private Integer displayedColor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        settings = new AppSettings(prefs);
        historyStore = new ColorHistory(prefs);
        buildUi();
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);

        TextureView textureView = new TextureView(this);
        camera = new CameraController(this, textureView, settings);
        root.addView(textureView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        reticle = new ReticleView(this, settings);
        root.addView(reticle, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        infoPill = new LinearLayout(this);
        infoPill.setOrientation(LinearLayout.HORIZONTAL);
        infoPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(0xCC1A1A1A);
        pillBg.setCornerRadius(dp(16));
        infoPill.setBackground(pillBg);
        infoPill.setPadding(dp(14), dp(10), dp(18), dp(10));
        infoPill.setOnClickListener(v -> {
            if (displayedColor != null) copyColorToClipboard(displayedColor);
            else camera.tryOpen();
        });

        colorSwatch = new View(this);
        LinearLayout.LayoutParams swatchLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        swatchLp.setMarginEnd(dp(14));
        infoPill.addView(colorSwatch, swatchLp);

        hexLabel = new TextView(this);
        hexLabel.setTextColor(Color.WHITE);
        hexLabel.setTextSize(16f);
        hexLabel.setTypeface(Typeface.MONOSPACE);
        infoPill.addView(hexLabel);

        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        pillLp.topMargin = dp(40);
        root.addView(infoPill, pillLp);

        historyButton = createArcButton(R.drawable.ic_history, "History", false);
        historyButton.setOnClickListener(v -> showHistoryDialog());
        root.addView(historyButton);

        captureButton = createArcButton(R.drawable.ic_capture, "Capture", true);
        captureButton.setOnClickListener(v -> captureCurrentColor());
        root.addView(captureButton);

        flashButton = createArcButton(R.drawable.ic_flash_off, "Flash", false);
        flashButton.setOnClickListener(v -> camera.toggleFlash());
        root.addView(flashButton);

        configButton = createArcButton(R.drawable.ic_config, "Config", false);
        configButton.setOnClickListener(v -> showConfigDialog());
        root.addView(configButton);

        resetPreviewUi();
        applyButtonLayout();
        setContentView(root);
    }

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private ImageButton createArcButton(int iconRes, String contentDesc, boolean primary) {
        ImageButton btn = new ImageButton(this);
        btn.setImageResource(iconRes);
        btn.setContentDescription(contentDesc);
        btn.setScaleType(ImageButton.ScaleType.CENTER_INSIDE);
        int pad = dp(primary ? 14 : 13);
        btn.setPadding(pad, pad, pad, pad);

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(primary ? 0xE62E3440 : 0xCC1A1A1A);
        circle.setStroke(dp(primary ? 2 : 1), primary ? 0xFFFFFFFF : 0x88FFFFFF);
        btn.setBackground(circle);
        btn.setElevation(dp(6));
        return btn;
    }

    private void applyButtonLayout() {
        boolean isLeftHand = settings.isLeftHanded();
        int arcGravity = Gravity.BOTTOM | (isLeftHand ? Gravity.START : Gravity.END);
        int cfgGravity = Gravity.BOTTOM | (isLeftHand ? Gravity.END : Gravity.START);

        int r = settings.arcRadiusDp();
        int diag = (int) Math.round(r * COS_45_DEGREES);
        int edgePad = ARC_EDGE_PADDING_DP;

        FrameLayout.LayoutParams histLp = new FrameLayout.LayoutParams(dp(56), dp(56), arcGravity);
        setHorizontalMargin(histLp, isLeftHand, dp(r));
        histLp.bottomMargin = dp(edgePad);
        historyButton.setLayoutParams(histLp);

        FrameLayout.LayoutParams capLp = new FrameLayout.LayoutParams(dp(64), dp(64), arcGravity);
        setHorizontalMargin(capLp, isLeftHand, dp(diag));
        capLp.bottomMargin = dp(diag);
        captureButton.setLayoutParams(capLp);

        FrameLayout.LayoutParams flashLp = new FrameLayout.LayoutParams(dp(56), dp(56), arcGravity);
        setHorizontalMargin(flashLp, isLeftHand, dp(edgePad));
        flashLp.bottomMargin = dp(r);
        flashButton.setLayoutParams(flashLp);

        FrameLayout.LayoutParams cfgLp = new FrameLayout.LayoutParams(dp(48), dp(48), cfgGravity);
        setHorizontalMargin(cfgLp, !isLeftHand, dp(edgePad));
        cfgLp.bottomMargin = dp(edgePad);
        configButton.setLayoutParams(cfgLp);
    }

    private void setHorizontalMargin(FrameLayout.LayoutParams lp, boolean fromStart, int px) {
        if (fromStart) {
            lp.leftMargin = px;
            lp.rightMargin = 0;
        } else {
            lp.rightMargin = px;
            lp.leftMargin = 0;
        }
    }

    private void showConfigDialog() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(16), dp(24), dp(8));
        scroll.addView(container);

        Switch handSwitch = new Switch(this);
        handSwitch.setText("Left-handed mode");
        handSwitch.setChecked(settings.isLeftHanded());
        handSwitch.setPadding(0, dp(8), 0, dp(12));
        handSwitch.setOnCheckedChangeListener((btn, checked) -> {
            settings.setLeftHanded(checked);
            applyButtonLayout();
        });
        container.addView(handSwitch);

        TextView radiusLabel = new TextView(this);
        radiusLabel.setText("Arc radius: " + settings.arcRadiusDp() + " dp");
        radiusLabel.setPadding(0, dp(8), 0, dp(4));
        container.addView(radiusLabel);

        SeekBar radiusSeek = new SeekBar(this);
        radiusSeek.setMax(AppSettings.MAX_ARC_RADIUS_DP - AppSettings.MIN_ARC_RADIUS_DP);
        radiusSeek.setProgress(Math.max(0,
                Math.min(radiusSeek.getMax(), settings.arcRadiusDp() - AppSettings.MIN_ARC_RADIUS_DP)));
        radiusSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                settings.setArcRadiusDp(AppSettings.MIN_ARC_RADIUS_DP + progress);
                radiusLabel.setText("Arc radius: " + settings.arcRadiusDp() + " dp");
                applyButtonLayout();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        container.addView(radiusSeek);

        boolean average = settings.isRectSampling();
        Switch sampleSwitch = new Switch(this);
        sampleSwitch.setText("Average small rectangle (instead of single point)");
        sampleSwitch.setChecked(average);
        sampleSwitch.setPadding(0, dp(16), 0, dp(8));
        container.addView(sampleSwitch);

        int dim = settings.rectSize();
        TextView rectSizeLabel = new TextView(this);
        rectSizeLabel.setText("Rectangle size: " + dim + "x" + dim + " px");
        rectSizeLabel.setPadding(0, dp(4), 0, dp(4));
        rectSizeLabel.setEnabled(average);
        container.addView(rectSizeLabel);

        SeekBar rectSizeSeek = new SeekBar(this);
        rectSizeSeek.setMax(AppSettings.MAX_RECT_HALF_SIZE_PX - AppSettings.MIN_RECT_HALF_SIZE_PX);
        rectSizeSeek.setProgress(Math.max(0,
                Math.min(rectSizeSeek.getMax(), settings.rectHalfSize() - AppSettings.MIN_RECT_HALF_SIZE_PX)));
        rectSizeSeek.setEnabled(average);
        rectSizeSeek.setPadding(0, 0, 0, dp(16));
        rectSizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                settings.setRectHalfSize(AppSettings.MIN_RECT_HALF_SIZE_PX + progress);
                int d = settings.rectSize();
                rectSizeLabel.setText("Rectangle size: " + d + "x" + d + " px");
                reticle.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        container.addView(rectSizeSeek);

        sampleSwitch.setOnCheckedChangeListener((btn, checked) -> {
            settings.setRectSampling(checked);
            rectSizeLabel.setEnabled(checked);
            rectSizeSeek.setEnabled(checked);
            reticle.invalidate();
        });

        Button aboutBtn = new Button(this);
        aboutBtn.setText("About");
        aboutBtn.setOnClickListener(v -> showAboutDialog());
        container.addView(aboutBtn);

        new AlertDialog.Builder(this)
                .setTitle("Config")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .show();
    }

    private void showAboutDialog() {
        String msg = "What color is this? v" + BuildConfig.VERSION_NAME + "\n\n"
                + "Inspired by the project of:\n"
                + "tvbarthel (github.com/tvbarthel/CameraColorPicker)\n\n"
                + "Modern SDK rewrite & features:\n"
                + "Mikhail Basov\n\n"
                + "Zero-dependency Android Camera2 implementation.";

        new AlertDialog.Builder(this)
                .setTitle("About")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        camera.resume();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            if (!permissionRequested) {
                permissionRequested = true;
                requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
            }
        }
    }

    @Override
    protected void onPause() {
        camera.pause();
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_CAMERA) {
            permissionRequested = false;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                camera.tryOpen();
            } else {
                Toast.makeText(this, "Camera permission is required", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    void resetPreviewUi() {
        displayedColor = null;
        flashButton.setVisibility(View.GONE);
        showFlashState(false);
        infoPill.setEnabled(false);
        captureButton.setEnabled(false);
        colorSwatch.setBackgroundColor(Color.TRANSPARENT);
        hexLabel.setText("Waiting for camera…");
    }

    void showCameraError() {
        hexLabel.setText("Camera unavailable\nTap to retry");
        infoPill.setEnabled(true);
    }

    void showSample(int color, String readout, boolean hasFlash) {
        if (displayedColor == null && hasFlash) flashButton.setVisibility(View.VISIBLE);
        displayedColor = color;
        colorSwatch.setBackgroundColor(color);
        hexLabel.setText(readout);
        infoPill.setEnabled(true);
        captureButton.setEnabled(true);
    }

    void showFlashState(boolean enabled) {
        flashButton.setImageResource(enabled ? R.drawable.ic_flash_on : R.drawable.ic_flash_off);
    }

    void showFlashError() {
        Toast.makeText(this, "Flash unavailable", Toast.LENGTH_SHORT).show();
    }

    private void copyColorToClipboard(int color) {
        String hex = String.format("#%06X", (0xFFFFFF & color));
        String rgb = String.format("RGB(%d, %d, %d)",
                Color.red(color), Color.green(color), Color.blue(color));
        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cb.setPrimaryClip(ClipData.newPlainText("Color", hex + " " + rgb));
        Toast.makeText(this, "Copied " + hex, Toast.LENGTH_SHORT).show();
    }

    private void captureCurrentColor() {
        if (displayedColor == null) return;
        final int color = displayedColor;
        List<ColorEntry> history = loadHistory();
        if (history == null) return;
        long now = System.currentTimeMillis();
        ColorHistory.prepend(history, new ColorEntry(color, ColorHistory.formatTimestamp(now), now));
        historyStore.save(history);
        String hex = String.format("#%06X", (0xFFFFFF & color));
        Toast.makeText(this, "Captured " + hex, Toast.LENGTH_SHORT).show();
    }

    // An empty list is writable. A failed read must stop the caller before any save.
    private List<ColorEntry> loadHistory() {
        Object stored = historyStore.storedValue();
        try {
            return ColorHistory.parseStored(stored);
        } catch (JSONException | IllegalArgumentException e) {
            showHistoryReadError(String.valueOf(stored));
            return null;
        }
    }

    private void showHistoryReadError(String raw) {
        new AlertDialog.Builder(this)
                .setTitle("Cannot read color history")
                .setMessage("Your saved data is unchanged. Copy it and paste it into a file "
                        + "before resetting history.")
                .setPositiveButton("Copy data", (dialog, which) -> {
                    ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                    clipboard.setPrimaryClip(ClipData.newPlainText("Saved color history", raw));
                })
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Reset…", (dialog, which) -> new AlertDialog.Builder(this)
                        .setTitle("Reset color history?")
                        .setMessage("This permanently deletes all saved colors.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Reset", (confirm, action) ->
                                historyStore.reset())
                        .show())
                .show();
    }

    private void exportHistoryToClipboard(List<ColorEntry> history) {
        if (history.isEmpty()) {
            Toast.makeText(this, "History is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        String json = ColorHistory.toJson(history);
        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cb.setPrimaryClip(ClipData.newPlainText("ColorHistoryJSON", json));
        Toast.makeText(this, "Exported " + history.size() + " colors to clipboard", Toast.LENGTH_SHORT).show();
    }

    private void importHistoryFromClipboard(List<ColorEntry> history, Runnable onImported) {
        ClipboardManager cb = getSystemService(ClipboardManager.class);
        ClipData clip = cb == null ? null : cb.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence text = clip.getItemAt(0).coerceToText(this);
        if (text == null) {
            Toast.makeText(this, "Clipboard has no text", Toast.LENGTH_SHORT).show();
            return;
        }

        List<ColorEntry> imported;
        try {
            imported = ColorHistory.fromJson(text.toString().trim());
        } catch (JSONException | IllegalArgumentException e) {
            Toast.makeText(this, "Invalid color history in clipboard", Toast.LENGTH_SHORT).show();
            return;
        }
        if (imported.isEmpty()) {
            Toast.makeText(this, "No colors found in JSON", Toast.LENGTH_SHORT).show();
            return;
        }

        int replaceCount = Math.min(ColorHistory.LIMIT, imported.size());
        int mergeCount = Math.min(Math.max(0, ColorHistory.LIMIT - history.size()), imported.size());
        String message = "Clipboard entries: " + imported.size() + "\nHistory limit: " + ColorHistory.LIMIT;
        AlertDialog.Builder prompt = new AlertDialog.Builder(this)
                .setTitle("Import colors?")
                .setNegativeButton("Cancel", null);

        if (history.isEmpty()) {
            message += "\n\nImport the first " + replaceCount + " entries.";
            prompt.setPositiveButton("Import", (d, w) ->
                    applyImport(history, imported, replaceCount, false, onImported));
        } else {
            if (mergeCount > 0) {
                message += "\n\nMerge adds the first " + mergeCount + " and keeps all saved colors.";
                prompt.setPositiveButton("Merge", (d, w) ->
                        applyImport(history, imported, mergeCount, false, onImported));
            } else {
                message += "\n\nHistory is full. Remove entries before merging.";
            }
            message += "\n\nReplace deletes all " + history.size()
                    + " saved entries and imports the first " + replaceCount + ".";
            prompt.setNeutralButton("Replace", (d, w) ->
                    applyImport(history, imported, replaceCount, true, onImported));
        }
        prompt.setMessage(message).show();
    }

    private void applyImport(List<ColorEntry> history, List<ColorEntry> imported, int count,
                             boolean replace, Runnable onImported) {
        if (replace) history.clear();
        history.addAll(0, imported.subList(0, count));
        historyStore.save(history);
        onImported.run();
        Toast.makeText(this, "Colors imported: " + count, Toast.LENGTH_SHORT).show();
    }

    private void showHistoryDialog() {
        List<ColorEntry> history = loadHistory();
        if (history == null) return;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout actionBar = new LinearLayout(this);
        actionBar.setOrientation(LinearLayout.HORIZONTAL);
        actionBar.setPadding(dp(12), dp(8), dp(12), dp(4));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);

        Button exportBtn = new Button(this);
        exportBtn.setText("Export JSON");
        actionBar.addView(exportBtn, btnLp);

        Button importBtn = new Button(this);
        importBtn.setText("Import JSON");
        actionBar.addView(importBtn, btnLp);
        root.addView(actionBar);

        ListView listView = new ListView(this);
        ArrayAdapter<ColorEntry> adapter = new ArrayAdapter<ColorEntry>(this, 0, history) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(16), dp(10), dp(16), dp(10));

                ColorEntry entry = getItem(position);

                View swatch = new View(getContext());
                swatch.setBackgroundColor(entry.color);
                LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(40), dp(40));
                sLp.setMarginEnd(dp(12));
                row.addView(swatch, sLp);

                LinearLayout textCol = new LinearLayout(getContext());
                textCol.setOrientation(LinearLayout.VERTICAL);

                TextView nameTv = new TextView(getContext());
                nameTv.setText(entry.name);
                nameTv.setTypeface(Typeface.DEFAULT_BOLD);
                nameTv.setTextSize(15f);
                textCol.addView(nameTv);

                TextView metaTv = new TextView(getContext());
                String hex = String.format("#%06X", (0xFFFFFF & entry.color));
                String rgb = String.format("RGB(%d, %d, %d)",
                        Color.red(entry.color), Color.green(entry.color), Color.blue(entry.color));
                metaTv.setText(hex + "  " + rgb + "\n" + ColorHistory.formatTimestamp(entry.timestamp));
                metaTv.setTypeface(Typeface.MONOSPACE);
                metaTv.setTextSize(12f);
                textCol.addView(metaTv);

                row.addView(textCol);
                return row;
            }
        };
        listView.setAdapter(adapter);
        root.addView(listView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Captured Colors (" + history.size() + ")")
                .setView(root)
                .setNegativeButton("Close", null)
                .setNeutralButton("Clear", (d, w) -> {
                    historyStore.save(new ArrayList<>());
                    Toast.makeText(this, "History cleared", Toast.LENGTH_SHORT).show();
                })
                .create();

        exportBtn.setOnClickListener(v -> exportHistoryToClipboard(history));
        Runnable refreshHistory = () -> {
            adapter.notifyDataSetChanged();
            dialog.setTitle("Captured Colors (" + history.size() + ")");
        };
        importBtn.setOnClickListener(v -> importHistoryFromClipboard(history, refreshHistory));

        listView.setOnItemClickListener((parent, view, position, id) -> {
            copyColorToClipboard(history.get(position).color);
            dialog.dismiss();
        });

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            ColorEntry entry = history.get(position);
            String hex = String.format("#%06X", (0xFFFFFF & entry.color));
            String[] actions = {"Edit (HSL / RGB)", "Rename", "Delete"};
            new AlertDialog.Builder(this)
                    .setTitle(entry.name + " (" + hex + ")")
                    .setItems(actions, (d, which) -> {
                        if (which == 0) {
                            new ColorEditorDialog(this).show(entry, history, historyStore, refreshHistory);
                        } else if (which == 1) {
                            EditText input = new EditText(this);
                            input.setText(entry.name);
                            input.setSelection(entry.name.length());
                            new AlertDialog.Builder(this)
                                    .setTitle("Rename Color")
                                    .setView(input)
                                    .setPositiveButton("Save", (d2, w2) -> {
                                        String newName = input.getText().toString().trim();
                                        long now = System.currentTimeMillis();
                                        entry.name = newName.isEmpty() ? ColorHistory.formatTimestamp(now) : newName;
                                        entry.timestamp = now;
                                        historyStore.save(history);
                                        adapter.notifyDataSetChanged();
                                    })
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        } else if (which == 2) {
                            new AlertDialog.Builder(this)
                                    .setTitle("Delete Color")
                                    .setMessage("Remove \"" + entry.name + "\" (" + hex + ") from history?")
                                    .setPositiveButton("Delete", (d2, w2) -> {
                                        history.remove(position);
                                        historyStore.save(history);
                                        adapter.notifyDataSetChanged();
                                        Toast.makeText(this, "Deleted " + hex, Toast.LENGTH_SHORT).show();
                                        dialog.setTitle("Captured Colors (" + history.size() + ")");
                                    })
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        }
                    })
                    .show();
            return true;
        });

        dialog.show();
    }
}
