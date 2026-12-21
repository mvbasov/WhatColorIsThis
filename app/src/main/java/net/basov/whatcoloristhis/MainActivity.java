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
import android.widget.ImageButton;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import net.basov.whatcoloristhis.ColorHistory.ColorEntry;

import org.json.JSONException;

import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_CAMERA = 100;
    private static final String PREFS_NAME = "color_picker_prefs";

    private static final int ARC_EDGE_PADDING_DP = 24;
    private static final int ARC_BUTTON_DP = 56;
    private static final int CONFIG_BUTTON_DP = 48;
    private static final int BUTTON_GAP_DP = 8;
    private static final double COS_45_DEGREES = 0.7071;

    private AppSettings settings;
    private ColorHistory historyStore;
    private CameraController camera;
    private LinearLayout infoPill;
    private View colorSwatch;
    private TextView hexLabel;
    private ImageButton historyButton;
    private ImageButton captureButton;
    private ImageButton flashButton;
    private ImageButton configButton;
    private TextView wbButton;

    private boolean permissionRequested = false;
    // Camera samples are opaque, so transparent means no sample yet.
    private int displayedColor;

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
        root.addView(textureView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        ReticleView reticle = new ReticleView(this, settings);
        camera = new CameraController(this, textureView, settings, reticle);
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
            if (displayedColor != Color.TRANSPARENT) copyColorToClipboard(displayedColor);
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
        captureButton.setOnClickListener(v -> camera.captureClicked());
        root.addView(captureButton);

        flashButton = createArcButton(R.drawable.ic_flash_off, "Flash", false);
        flashButton.setOnClickListener(v -> camera.toggleFlash());
        root.addView(flashButton);

        configButton = createArcButton(R.drawable.ic_config, "Config", false);
        configButton.setOnClickListener(v -> new SettingsDialog(this, settings, reticle).show());
        root.addView(configButton);

        wbButton = new TextView(this);
        wbButton.setGravity(Gravity.CENTER);
        wbButton.setTextSize(15);
        wbButton.setTypeface(Typeface.DEFAULT_BOLD);
        styleButton(wbButton, false);
        wbButton.setOnClickListener(v -> camera.whiteBalanceClicked());
        root.addView(wbButton);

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

        styleButton(btn, primary);
        return btn;
    }

    private void styleButton(View btn, boolean primary) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(primary ? 0xE62E3440 : 0xCC1A1A1A);
        circle.setStroke(dp(primary ? 2 : 1), primary ? 0xFFFFFFFF : 0x88FFFFFF);
        btn.setBackground(circle);
        btn.setElevation(dp(6));
    }

    int maxArcRadiusDp() {
        int available = getResources().getConfiguration().screenWidthDp
                - ARC_EDGE_PADDING_DP - CONFIG_BUTTON_DP - BUTTON_GAP_DP - ARC_BUTTON_DP;
        return Math.max(AppSettings.MIN_ARC_RADIUS_DP, Math.min(AppSettings.MAX_ARC_RADIUS_DP, available));
    }

    void applyButtonLayout() {
        boolean isLeftHand = settings.isLeftHanded();
        int arcGravity = Gravity.BOTTOM | (isLeftHand ? Gravity.START : Gravity.END);
        int cfgGravity = Gravity.BOTTOM | (isLeftHand ? Gravity.END : Gravity.START);

        int r = Math.min(settings.arcRadiusDp(), maxArcRadiusDp());
        int diag = (int) Math.round(r * COS_45_DEGREES);
        int edgePad = ARC_EDGE_PADDING_DP;

        FrameLayout.LayoutParams histLp = new FrameLayout.LayoutParams(
                dp(ARC_BUTTON_DP), dp(ARC_BUTTON_DP), arcGravity);
        setHorizontalMargin(histLp, isLeftHand, dp(r));
        histLp.bottomMargin = dp(edgePad);
        historyButton.setLayoutParams(histLp);

        FrameLayout.LayoutParams capLp = new FrameLayout.LayoutParams(dp(64), dp(64), arcGravity);
        setHorizontalMargin(capLp, isLeftHand, dp(diag));
        capLp.bottomMargin = dp(diag);
        captureButton.setLayoutParams(capLp);

        FrameLayout.LayoutParams flashLp = new FrameLayout.LayoutParams(
                dp(ARC_BUTTON_DP), dp(ARC_BUTTON_DP), arcGravity);
        setHorizontalMargin(flashLp, isLeftHand, dp(edgePad));
        flashLp.bottomMargin = dp(r);
        flashButton.setLayoutParams(flashLp);

        FrameLayout.LayoutParams cfgLp = new FrameLayout.LayoutParams(
                dp(CONFIG_BUTTON_DP), dp(CONFIG_BUTTON_DP), cfgGravity);
        setHorizontalMargin(cfgLp, !isLeftHand, dp(edgePad));
        cfgLp.bottomMargin = dp(edgePad);
        configButton.setLayoutParams(cfgLp);

        FrameLayout.LayoutParams wbLp = new FrameLayout.LayoutParams(cfgLp);
        wbLp.bottomMargin += dp(CONFIG_BUTTON_DP + BUTTON_GAP_DP);
        wbButton.setLayoutParams(wbLp);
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
        wbButton.setVisibility(View.GONE);
        showWhiteBalance(false, false);
        flashButton.setVisibility(View.GONE);
        showFlashState(false);
    }

    void offerWhiteBalance(boolean canLockExposure, Runnable prepare) {
        ScrollView scroll = new ScrollView(this);
        RadioGroup choices = new RadioGroup(this);
        choices.setPadding(dp(24), dp(16), dp(24), dp(8));
        scroll.addView(choices);

        TextView instructions = new TextView(this);
        instructions.setText("Select a reference and tap Next. Place it beside the object in the same light. "
                + "Aim at a clean area without glare or shadows.\n\n"
                + "Let the preview settle. Press Capture to start calibration. Hold still until WB turns green. "
                + "Tap WB to cancel or reset.");
        instructions.setPadding(0, 0, 0, dp(8));
        choices.addView(instructions);

        for (int i = 0; i < AppSettings.WB_REFERENCES.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setId(i + 1);
            option.setText(AppSettings.WB_REFERENCES[i]);
            option.setMinHeight(dp(48));
            choices.addView(option);
        }
        choices.check(settings.wbReference() + 1);

        CheckBox exposure = new CheckBox(this);
        if (canLockExposure) {
            exposure.setText("Lock exposure until WB resets");
            exposure.setMinHeight(dp(48));
            exposure.setChecked(settings.lockExposure());
            choices.addView(exposure);
        }

        new AlertDialog.Builder(this)
                .setTitle("White balance reference")
                .setView(scroll)
                .setPositiveButton("Next", (d, i) -> {
                    settings.setWbReference(choices.getCheckedRadioButtonId() - 1);
                    if (canLockExposure) settings.setLockExposure(exposure.isChecked());
                    prepare.run();
                })
                .setNegativeButton("Cancel", null).show();
    }

    void showCalibrationReady() {
        wbButton.setTextColor(0xFFFFD166);
        wbButton.setContentDescription("Cancel white balance calibration");
        captureButton.setContentDescription("Start white balance calibration");
        displayedColor = Color.TRANSPARENT;
        infoPill.setEnabled(false);
        colorSwatch.setBackgroundColor(Color.TRANSPARENT);
        hexLabel.setText(AppSettings.WB_REFERENCES[settings.wbReference()] + "\nPress Capture");
        captureButton.setEnabled(true);
    }

    void showWhiteBalance(boolean pending, boolean active) {
        captureButton.setContentDescription("Capture");
        wbButton.setText(pending ? "…" : active ? "WB✓" : "WB");
        wbButton.setTextColor(active ? 0xFF88FFAA : Color.WHITE);
        wbButton.setContentDescription(pending ? "Cancel white balance calibration"
                : active ? "Reset white balance, " + AppSettings.WB_REFERENCES[settings.wbReference()]
                : "Calibrate white balance");
        displayedColor = Color.TRANSPARENT;
        captureButton.setEnabled(false);
        infoPill.setEnabled(false);
        colorSwatch.setBackgroundColor(Color.TRANSPARENT);
        hexLabel.setText(pending ? AppSettings.WB_REFERENCES[settings.wbReference()] + "\nHold still…" : "Waiting for camera…");
    }

    void showCameraError() {
        hexLabel.setText("Camera unavailable\nTap to retry");
        infoPill.setEnabled(true);
    }

    boolean acceptsProfile(CctProfile profile) {
        return camera.acceptsProfile(profile);
    }

    private String displayedTemperature = "";

    void showSample(int color, boolean hasFlash, boolean canLock, String temperature) {
        if (color == displayedColor && temperature.equals(displayedTemperature)) return;
        displayedTemperature = temperature;
        if (displayedColor == Color.TRANSPARENT) {
            if (canLock) wbButton.setVisibility(View.VISIBLE);
            if (hasFlash) flashButton.setVisibility(View.VISIBLE);
            infoPill.setEnabled(true);
            captureButton.setEnabled(true);
        }
        displayedColor = color;
        colorSwatch.setBackgroundColor(color);
        hexLabel.setText(ColorUtils.hex(color) + "\n" + ColorUtils.rgb(color)
                + "\n" + ColorUtils.hsl(color) + temperature);
    }

    void showFlashState(boolean enabled) {
        flashButton.setImageResource(enabled ? R.drawable.ic_flash_on : R.drawable.ic_flash_off);
    }

    void showFlashError() {
        Toast.makeText(this, "Flash unavailable", Toast.LENGTH_SHORT).show();
    }

    void copyColorToClipboard(int color) {
        String hex = ColorUtils.hex(color);
        String rgb = ColorUtils.rgb(color);
        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cb.setPrimaryClip(ClipData.newPlainText("Color", hex + " " + rgb));
        Toast.makeText(this, "Copied " + hex, Toast.LENGTH_SHORT).show();
    }

    void captureCurrentColor() {
        if (displayedColor == Color.TRANSPARENT) return;
        final int color = displayedColor;
        List<ColorEntry> history = loadHistory();
        if (history == null) return;
        long now = System.currentTimeMillis();
        ColorEntry entry;
        try {
            entry = camera.recordCapture(color, now);
        } catch (JSONException error) {
            Toast.makeText(this, "Cannot save measurement", Toast.LENGTH_SHORT).show();
            return;
        }
        ColorHistory.prepend(history, entry);
        historyStore.save(history);
        String hex = ColorUtils.hex(color);
        if (BuildConfig.DIAGNOSTIC) {
            org.json.JSONObject data = entry.device.optJSONObject("diagnostics");
            if (data == null || !data.optBoolean("matched")) {
                Toast.makeText(this, "Saved " + hex + " without frame data. Retry capture.",
                        Toast.LENGTH_LONG).show();
                return;
            }
        }
        Toast.makeText(this, "Captured " + hex, Toast.LENGTH_SHORT).show();
    }

    // An empty list is writable. A failed read must stop the caller before any save.
    List<ColorEntry> loadHistory() {
        Object stored = historyStore.storedValue();
        try {
            return ColorHistory.parseStored(stored);
        } catch (JSONException | IllegalArgumentException e) {
            HistoryDialog.showReadError(this, historyStore, String.valueOf(stored));
            return null;
        }
    }

    void showHistoryExport() {
        List<ColorEntry> history = loadHistory();
        if (history != null) new HistoryDialog(this, historyStore, history).showHistoryExport();
    }

    private void showHistoryDialog() {
        List<ColorEntry> history = loadHistory();
        if (history != null) new HistoryDialog(this, historyStore, history).show();
    }
}
