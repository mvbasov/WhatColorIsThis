package net.basov.whatcoloristhis;

import android.app.AlertDialog;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

final class SettingsDialog implements SeekBar.OnSeekBarChangeListener {
    private final MainActivity activity;
    private final AppSettings settings;
    private final ReticleView reticle;
    private TextView radiusLabel;
    private TextView rectSizeLabel;
    private SeekBar radiusSeek;

    SettingsDialog(MainActivity activity, AppSettings settings, ReticleView reticle) {
        this.activity = activity;
        this.settings = settings;
        this.reticle = reticle;
    }

    void show() {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(activity.dp(24), activity.dp(16), activity.dp(24), activity.dp(8));
        scroll.addView(container);

        Switch handSwitch = new Switch(activity);
        handSwitch.setText("Left-handed mode");
        handSwitch.setChecked(settings.isLeftHanded());
        handSwitch.setPadding(0, activity.dp(8), 0, activity.dp(12));
        handSwitch.setOnCheckedChangeListener((btn, checked) -> {
            settings.setLeftHanded(checked);
            activity.applyButtonLayout();
        });
        container.addView(handSwitch);

        radiusLabel = new TextView(activity);
        radiusLabel.setPadding(0, activity.dp(8), 0, activity.dp(4));
        container.addView(radiusLabel);

        radiusSeek = new SeekBar(activity);
        radiusSeek.setMax(activity.maxArcRadiusDp() - AppSettings.MIN_ARC_RADIUS_DP);
        radiusSeek.setProgress(settings.arcRadiusDp() - AppSettings.MIN_ARC_RADIUS_DP);
        updateRadiusLabel();
        radiusSeek.setOnSeekBarChangeListener(this);
        container.addView(radiusSeek);

        boolean average = settings.isRectSampling();
        Switch sampleSwitch = new Switch(activity);
        sampleSwitch.setText("Average small rectangle (instead of single point)");
        sampleSwitch.setChecked(average);
        sampleSwitch.setPadding(0, activity.dp(16), 0, activity.dp(8));
        container.addView(sampleSwitch);

        rectSizeLabel = new TextView(activity);
        updateRectSizeLabel();
        rectSizeLabel.setPadding(0, activity.dp(4), 0, activity.dp(4));
        rectSizeLabel.setEnabled(average);
        container.addView(rectSizeLabel);

        SeekBar rectSizeSeek = new SeekBar(activity);
        rectSizeSeek.setMax(AppSettings.MAX_RECT_HALF_SIZE_PX - AppSettings.MIN_RECT_HALF_SIZE_PX);
        rectSizeSeek.setProgress(settings.rectHalfSize() - AppSettings.MIN_RECT_HALF_SIZE_PX);
        rectSizeSeek.setEnabled(average);
        rectSizeSeek.setPadding(0, 0, 0, activity.dp(16));
        rectSizeSeek.setOnSeekBarChangeListener(this);
        container.addView(rectSizeSeek);

        sampleSwitch.setOnCheckedChangeListener((btn, checked) -> {
            settings.setRectSampling(checked);
            rectSizeLabel.setEnabled(checked);
            rectSizeSeek.setEnabled(checked);
            reticle.invalidate();
        });

        if (BuildConfig.DIAGNOSTIC) {
            Button temperature = new Button(activity);
            temperature.setText("Color temperature calibration");
            temperature.setOnClickListener(v -> new ProfileDialog(activity, settings).show());
            container.addView(temperature);
        }

        Button export = new Button(activity);
        export.setText("Export all history");
        export.setOnClickListener(v -> activity.showHistoryExport());
        container.addView(export);

        Button aboutBtn = new Button(activity);
        aboutBtn.setText("About");
        aboutBtn.setOnClickListener(v -> showAboutDialog());
        container.addView(aboutBtn);

        new AlertDialog.Builder(activity)
                .setTitle("Config")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .show();
    }

    @Override
    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
        if (seekBar == radiusSeek) {
            settings.setArcRadiusDp(AppSettings.MIN_ARC_RADIUS_DP + progress);
            updateRadiusLabel();
            activity.applyButtonLayout();
        } else {
            settings.setRectHalfSize(AppSettings.MIN_RECT_HALF_SIZE_PX + progress);
            updateRectSizeLabel();
            reticle.invalidate();
        }
    }

    @Override public void onStartTrackingTouch(SeekBar seekBar) {}
    @Override public void onStopTrackingTouch(SeekBar seekBar) {}

    private void updateRadiusLabel() {
        radiusLabel.setText("Arc radius: " + (AppSettings.MIN_ARC_RADIUS_DP + radiusSeek.getProgress()) + " dp");
    }

    private void updateRectSizeLabel() {
        int dim = settings.rectSize();
        rectSizeLabel.setText("Rectangle size: " + dim + "x" + dim + " px");
    }

    private void showAboutDialog() {
        String msg = "What color is this? v" + BuildConfig.VERSION_NAME + "\n\n"
                + "Inspired by the project of:\n"
                + "tvbarthel (github.com/tvbarthel/CameraColorPicker)\n\n"
                + "Modern SDK rewrite & features:\n"
                + "Mikhail Basov\n\n"
                + "Zero-dependency Android Camera2 implementation.";

        new AlertDialog.Builder(activity)
                .setTitle("About")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }
}
