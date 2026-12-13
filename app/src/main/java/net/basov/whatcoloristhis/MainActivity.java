package net.basov.whatcoloristhis;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.Paint;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.Surface;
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

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_CAMERA = 100;
    private static final String PREFS_NAME = "color_picker_prefs";
    private static final String KEY_HISTORY = "color_history";
    private static final String KEY_LEFT_HAND = "cfg_left_hand";
    private static final String KEY_ARC_RADIUS = "cfg_arc_radius";
    private static final String KEY_RECT_SAMPLE = "cfg_rect_sample";
    private static final String KEY_RECT_SIZE = "cfg_rect_size";
    private static final int MAX_HISTORY = 50;

    private static final int MIN_ARC_RADIUS_DP = 100;
    private static final int MAX_ARC_RADIUS_DP = 220;
    private static final int DEFAULT_ARC_RADIUS_DP = 148;
    private static final int ARC_EDGE_PADDING_DP = 24;
    private static final double COS_45_DEGREES = 0.7071;

    private static final int MIN_RECT_HALF_SIZE_PX = 2;
    private static final int MAX_RECT_HALF_SIZE_PX = 20;
    private static final int DEFAULT_RECT_HALF_SIZE_PX = 5;
    private static final int SAMPLE_INTERVAL_MS = 80;
    private static final int SAMPLE_WIDTH_PX = 640;
    private static final int SAMPLE_HEIGHT_PX = 480;
    private static final int PREVIEW_WIDTH_PX = 1280;
    private static final int PREVIEW_HEIGHT_PX = 720;

    private static final int HUE_CIRCLE_DEGREES = 360;
    private static final int HUE_STEP_DEGREES = 30;
    private static final int HSL_PRESET_PERCENT = 50;

    private TextureView textureView;
    private View reticle;
    private LinearLayout infoPill;
    private View colorSwatch;
    private TextView hexLabel;
    private ImageButton historyButton;
    private ImageButton captureButton;
    private ImageButton flashButton;
    private ImageButton configButton;

    private boolean isLeftHand = false;
    private int arcRadiusDp = DEFAULT_ARC_RADIUS_DP;
    private boolean useRectSample = false;
    private int rectHalfSize = DEFAULT_RECT_HALF_SIZE_PX;

    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private CaptureRequest.Builder previewBuilder;
    private volatile ImageReader imageReader;
    private Surface previewSurface;
    private Handler bgHandler;

    private boolean hasFlash;
    private boolean isFlashOn;
    private boolean isResumed = false;
    private boolean permissionRequested = false;
    private Integer displayedColor;
    private volatile long lastSampleTime = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadConfig();
        buildUi();
    }

    private void loadConfig() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        isLeftHand = prefs.getBoolean(KEY_LEFT_HAND, false);
        arcRadiusDp = prefs.getInt(KEY_ARC_RADIUS, DEFAULT_ARC_RADIUS_DP);
        useRectSample = prefs.getBoolean(KEY_RECT_SAMPLE, false);
        rectHalfSize = prefs.getInt(KEY_RECT_SIZE, DEFAULT_RECT_HALF_SIZE_PX);
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);

        textureView = new TextureView(this);
        textureView.setSurfaceTextureListener(surfaceListener);
        root.addView(textureView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        reticle = new View(this) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            {
                paint.setColor(Color.WHITE);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(4f);
            }
            @Override
            protected void onDraw(Canvas canvas) {
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                if (useRectSample) {
                    float half = Math.max(12f, rectHalfSize * 4.4f);
                    float outer = half + 20f;
                    canvas.drawRect(cx - half, cy - half, cx + half, cy + half, paint);
                    canvas.drawLine(cx - outer, cy, cx - half, cy, paint);
                    canvas.drawLine(cx + half, cy, cx + outer, cy, paint);
                    canvas.drawLine(cx, cy - outer, cx, cy - half, paint);
                    canvas.drawLine(cx, cy + half, cx, cy + outer, paint);
                } else {
                    canvas.drawCircle(cx, cy, 24f, paint);
                    canvas.drawLine(cx - 40f, cy, cx - 12f, cy, paint);
                    canvas.drawLine(cx + 12f, cy, cx + 40f, cy, paint);
                    canvas.drawLine(cx, cy - 40f, cx, cy - 12f, paint);
                    canvas.drawLine(cx, cy + 12f, cx, cy + 40f, paint);
                }
            }
        };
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
            else tryOpenCamera();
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
        flashButton.setOnClickListener(v -> toggleFlash());
        root.addView(flashButton);

        configButton = createArcButton(R.drawable.ic_config, "Config", false);
        configButton.setOnClickListener(v -> showConfigDialog());
        root.addView(configButton);

        resetPreviewUi();
        applyButtonLayout();
        setContentView(root);
    }

    private int dp(int value) {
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
        int arcGravity = Gravity.BOTTOM | (isLeftHand ? Gravity.START : Gravity.END);
        int cfgGravity = Gravity.BOTTOM | (isLeftHand ? Gravity.END : Gravity.START);

        int r = arcRadiusDp;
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
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(16), dp(24), dp(8));
        scroll.addView(container);

        Switch handSwitch = new Switch(this);
        handSwitch.setText("Left-handed mode");
        handSwitch.setChecked(isLeftHand);
        handSwitch.setPadding(0, dp(8), 0, dp(12));
        handSwitch.setOnCheckedChangeListener((btn, checked) -> {
            isLeftHand = checked;
            prefs.edit().putBoolean(KEY_LEFT_HAND, checked).apply();
            applyButtonLayout();
        });
        container.addView(handSwitch);

        TextView radiusLabel = new TextView(this);
        radiusLabel.setText("Arc radius: " + arcRadiusDp + " dp");
        radiusLabel.setPadding(0, dp(8), 0, dp(4));
        container.addView(radiusLabel);

        SeekBar radiusSeek = new SeekBar(this);
        radiusSeek.setMax(MAX_ARC_RADIUS_DP - MIN_ARC_RADIUS_DP);
        radiusSeek.setProgress(Math.max(0,
                Math.min(radiusSeek.getMax(), arcRadiusDp - MIN_ARC_RADIUS_DP)));
        radiusSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                arcRadiusDp = MIN_ARC_RADIUS_DP + progress;
                radiusLabel.setText("Arc radius: " + arcRadiusDp + " dp");
                prefs.edit().putInt(KEY_ARC_RADIUS, arcRadiusDp).apply();
                applyButtonLayout();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        container.addView(radiusSeek);

        Switch sampleSwitch = new Switch(this);
        sampleSwitch.setText("Average small rectangle (instead of single point)");
        sampleSwitch.setChecked(useRectSample);
        sampleSwitch.setPadding(0, dp(16), 0, dp(8));
        container.addView(sampleSwitch);

        // Include the center pixel and the pixels on both sides.
        int dim = rectHalfSize * 2 + 1;
        TextView rectSizeLabel = new TextView(this);
        rectSizeLabel.setText("Rectangle size: " + dim + "x" + dim + " px");
        rectSizeLabel.setPadding(0, dp(4), 0, dp(4));
        rectSizeLabel.setEnabled(useRectSample);
        container.addView(rectSizeLabel);

        SeekBar rectSizeSeek = new SeekBar(this);
        rectSizeSeek.setMax(MAX_RECT_HALF_SIZE_PX - MIN_RECT_HALF_SIZE_PX);
        rectSizeSeek.setProgress(Math.max(0,
                Math.min(rectSizeSeek.getMax(), rectHalfSize - MIN_RECT_HALF_SIZE_PX)));
        rectSizeSeek.setEnabled(useRectSample);
        rectSizeSeek.setPadding(0, 0, 0, dp(16));
        rectSizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                rectHalfSize = MIN_RECT_HALF_SIZE_PX + progress;
                int d = rectHalfSize * 2 + 1;
                rectSizeLabel.setText("Rectangle size: " + d + "x" + d + " px");
                prefs.edit().putInt(KEY_RECT_SIZE, rectHalfSize).apply();
                if (reticle != null) reticle.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        container.addView(rectSizeSeek);

        sampleSwitch.setOnCheckedChangeListener((btn, checked) -> {
            useRectSample = checked;
            prefs.edit().putBoolean(KEY_RECT_SAMPLE, checked).apply();
            rectSizeLabel.setEnabled(checked);
            rectSizeSeek.setEnabled(checked);
            if (reticle != null) reticle.invalidate();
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
        isResumed = true;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            if (!permissionRequested) {
                permissionRequested = true;
                requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
            }
            return;
        }
        tryOpenCamera();
    }

    @Override
    protected void onPause() {
        isResumed = false;
        closeCamera();
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_CAMERA) {
            permissionRequested = false;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                tryOpenCamera();
            } else {
                Toast.makeText(this, "Camera permission is required", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    private final TextureView.SurfaceTextureListener surfaceListener = new TextureView.SurfaceTextureListener() {
        @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int w, int h) { tryOpenCamera(); }
        @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int w, int h) {}
        @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
            closeCamera();
            return true;
        }
        @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
    };

    private void tryOpenCamera() {
        if (!isResumed || imageReader != null || !textureView.isAvailable()) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        resetPreviewUi();
        CameraManager manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        try {
            String backCameraId = null;
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics chars = manager.getCameraCharacteristics(id);
                Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    backCameraId = id;
                    hasFlash = Boolean.TRUE.equals(chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE));
                    break;
                }
            }
            if (backCameraId == null) {
                cameraFailed();
                return;
            }

            ImageReader reader = ImageReader.newInstance(SAMPLE_WIDTH_PX, SAMPLE_HEIGHT_PX,
                    ImageFormat.YUV_420_888, 2);
            imageReader = reader;
            HandlerThread thread = new HandlerThread("CameraBg");
            thread.start();
            bgHandler = new Handler(thread.getLooper());
            reader.setOnImageAvailableListener(onImageAvailable, bgHandler);

            // Keep camera state on the UI looper. Only image sampling runs on CameraBg.
            manager.openCamera(backCameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice camera) {
                    if (reader != imageReader) {
                        camera.close();
                        return;
                    }
                    cameraDevice = camera;
                    startPreview(camera);
                }

                @Override
                public void onDisconnected(CameraDevice camera) {
                    if (camera != cameraDevice) camera.close();
                    if (reader == imageReader) cameraFailed();
                }

                @Override
                public void onError(CameraDevice camera, int error) {
                    onDisconnected(camera);
                }
            }, null);
        } catch (CameraAccessException | SecurityException | IllegalArgumentException | IllegalStateException e) {
            cameraFailed();
        }
    }

    private void startPreview(CameraDevice camera) {
        try {
            SurfaceTexture texture = textureView.getSurfaceTexture();
            if (texture == null) {
                cameraFailed();
                return;
            }
            texture.setDefaultBufferSize(PREVIEW_WIDTH_PX, PREVIEW_HEIGHT_PX);
            previewSurface = new Surface(texture);
            Surface readerSurface = imageReader.getSurface();

            previewBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            previewBuilder.addTarget(previewSurface);
            previewBuilder.addTarget(readerSurface);
            previewBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);

            camera.createCaptureSession(Arrays.asList(previewSurface, readerSurface),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(CameraCaptureSession session) {
                            if (camera != cameraDevice) {
                                session.close();
                                return;
                            }
                            captureSession = session;
                            try {
                                session.setRepeatingRequest(previewBuilder.build(), null, bgHandler);
                            } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
                                cameraFailed();
                            }
                        }

                        @Override
                        public void onConfigureFailed(CameraCaptureSession session) {
                            if (camera == cameraDevice) cameraFailed();
                        }
                    }, null);
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            cameraFailed();
        }
    }

    private void cameraFailed() {
        closeCamera();
        hexLabel.setText("Camera unavailable\nTap to retry");
        infoPill.setEnabled(true);
    }

    private void resetPreviewUi() {
        displayedColor = null;
        flashButton.setVisibility(View.GONE);
        isFlashOn = false;
        flashButton.setImageResource(R.drawable.ic_flash_off);
        infoPill.setEnabled(false);
        captureButton.setEnabled(false);
        colorSwatch.setBackgroundColor(Color.TRANSPARENT);
        hexLabel.setText("Waiting for camera…");
    }

    private final ImageReader.OnImageAvailableListener onImageAvailable = reader -> {
        if (reader != imageReader) return;
        Image image = reader.acquireLatestImage();
        if (image == null) return;
        try {
            long now = SystemClock.elapsedRealtime();
            if (now - lastSampleTime < SAMPLE_INTERVAL_MS) return;
            lastSampleTime = now;

            int color = sampleCenterYuvColor(image);
            final String hex = String.format("#%06X", (0xFFFFFF & color));
            final String rgb = String.format("RGB(%d, %d, %d)",
                    Color.red(color), Color.green(color), Color.blue(color));

            runOnUiThread(() -> {
                if (!isResumed || cameraDevice == null || reader != imageReader) return;
                if (displayedColor == null && hasFlash) flashButton.setVisibility(View.VISIBLE);
                displayedColor = color;
                colorSwatch.setBackgroundColor(color);
                hexLabel.setText(hex + "\n" + rgb);
                infoPill.setEnabled(true);
                captureButton.setEnabled(true);
            });
        } finally {
            image.close();
        }
    };

    private int sampleCenterYuvColor(Image image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int cx = w / 2;
        int cy = h / 2;

        Image.Plane yPlane = image.getPlanes()[0];
        Image.Plane uPlane = image.getPlanes()[1];
        Image.Plane vPlane = image.getPlanes()[2];

        ByteBuffer yBuf = yPlane.getBuffer();
        ByteBuffer uBuf = uPlane.getBuffer();
        ByteBuffer vBuf = vPlane.getBuffer();

        int yRowStride = yPlane.getRowStride();
        int yPixStride = yPlane.getPixelStride();
        int uRowStride = uPlane.getRowStride();
        int uPixStride = uPlane.getPixelStride();
        int vRowStride = vPlane.getRowStride();
        int vPixStride = vPlane.getPixelStride();

        int half = useRectSample ? rectHalfSize : 0;
        int rSum = 0, gSum = 0, bSum = 0, count = 0;

        for (int py = cy - half; py <= cy + half; py++) {
            for (int px = cx - half; px <= cx + half; px++) {
                int yIdx = py * yRowStride + px * yPixStride;
                int uIdx = (py / 2) * uRowStride + (px / 2) * uPixStride;
                int vIdx = (py / 2) * vRowStride + (px / 2) * vPixStride;

                int y = yBuf.get(yIdx) & 0xFF;
                int u = (uBuf.get(uIdx) & 0xFF) - 128;
                int v = (vBuf.get(vIdx) & 0xFF) - 128;

                rSum += clamp((int) (y + 1.370705f * v));
                gSum += clamp((int) (y - 0.337633f * u - 0.698001f * v));
                bSum += clamp((int) (y + 1.732446f * u));
                count++;
            }
        }

        return Color.rgb(rSum / count, gSum / count, bSum / count);
    }

    private int clamp(int val) {
        return Math.max(0, Math.min(255, val));
    }

    private void toggleFlash() {
        if (!hasFlash || cameraDevice == null || previewBuilder == null || captureSession == null) return;
        int mode = isFlashOn ? CaptureRequest.FLASH_MODE_OFF : CaptureRequest.FLASH_MODE_TORCH;
        try {
            previewBuilder.set(CaptureRequest.FLASH_MODE, mode);
            captureSession.setRepeatingRequest(previewBuilder.build(), null, bgHandler);
            isFlashOn = !isFlashOn;
            flashButton.setImageResource(isFlashOn ? R.drawable.ic_flash_on : R.drawable.ic_flash_off);
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            Toast.makeText(this, "Flash unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyColorToClipboard(int color) {
        String hex = String.format("#%06X", (0xFFFFFF & color));
        String rgb = String.format("RGB(%d, %d, %d)",
                Color.red(color), Color.green(color), Color.blue(color));
        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cb.setPrimaryClip(ClipData.newPlainText("Color", hex + " " + rgb));
        Toast.makeText(this, "Copied " + hex, Toast.LENGTH_SHORT).show();
    }

    private static class ColorEntry {
        int color;
        String name;
        long timestamp;

        ColorEntry(int color, String name, long timestamp) {
            this.color = color;
            this.name = name;
            this.timestamp = timestamp;
        }
    }

    private String formatTimestamp(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(millis));
    }

    private void captureCurrentColor() {
        if (displayedColor == null) return;
        final int color = displayedColor;
        List<ColorEntry> history = loadHistory();
        if (history == null) return;
        long now = System.currentTimeMillis();
        history.add(0, new ColorEntry(color, formatTimestamp(now), now));
        if (history.size() > MAX_HISTORY) {
            history = new ArrayList<>(history.subList(0, MAX_HISTORY));
        }
        saveHistory(history);
        String hex = String.format("#%06X", (0xFFFFFF & color));
        Toast.makeText(this, "Captured " + hex, Toast.LENGTH_SHORT).show();
    }

    private String historyToJson(List<ColorEntry> history) {
        JSONArray arr = new JSONArray();
        for (ColorEntry e : history) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("name", e.name);
                obj.put("hex", String.format("#%06X", (0xFFFFFF & e.color)));
                JSONArray rgb = new JSONArray();
                rgb.put(Color.red(e.color));
                rgb.put(Color.green(e.color));
                rgb.put(Color.blue(e.color));
                obj.put("rgb", rgb);
                obj.put("timestamp", e.timestamp);
                arr.put(obj);
            } catch (JSONException ignored) {}
        }
        try {
            return arr.toString(2);
        } catch (JSONException e) {
            return arr.toString();
        }
    }

    private List<ColorEntry> parseHistoryJson(String json) throws JSONException {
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
            result.add(new ColorEntry(color, name, ts));
        }
        return result;
    }

    // An empty list is writable. A failed read must stop the caller before any save.
    private List<ColorEntry> loadHistory() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        Object stored = prefs.getAll().get(KEY_HISTORY);
        if (stored == null) return new ArrayList<>();
        try {
            if (!(stored instanceof String)) throw new JSONException("Invalid history type");
            String raw = ((String) stored).trim();
            if (raw.startsWith("[")) return parseHistoryJson(raw);

            // Read history saved in the legacy comma-separated format.
            List<ColorEntry> result = new ArrayList<>();
            if (raw.isEmpty()) return result;
            long now = System.currentTimeMillis();
            for (String part : raw.split(",", -1)) {
                int color = Integer.parseInt(part.trim());
                result.add(new ColorEntry(color, formatTimestamp(now), now));
            }
            return result;
        } catch (JSONException | IllegalArgumentException e) {
            showHistoryReadError(prefs, stored.toString());
            return null;
        }
    }

    private void showHistoryReadError(SharedPreferences prefs, String raw) {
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
                                prefs.edit().remove(KEY_HISTORY).apply())
                        .show())
                .show();
    }

    private void saveHistory(List<ColorEntry> history) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_HISTORY, historyToJson(history))
                .apply();
    }

    private void exportHistoryToClipboard(List<ColorEntry> history) {
        if (history.isEmpty()) {
            Toast.makeText(this, "History is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        String json = historyToJson(history);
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
            imported = parseHistoryJson(text.toString().trim());
        } catch (JSONException | IllegalArgumentException e) {
            Toast.makeText(this, "Invalid color history in clipboard", Toast.LENGTH_SHORT).show();
            return;
        }
        if (imported.isEmpty()) {
            Toast.makeText(this, "No colors found in JSON", Toast.LENGTH_SHORT).show();
            return;
        }

        int replaceCount = Math.min(MAX_HISTORY, imported.size());
        int mergeCount = Math.min(Math.max(0, MAX_HISTORY - history.size()), imported.size());
        String message = "Clipboard entries: " + imported.size() + "\nHistory limit: " + MAX_HISTORY;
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
        saveHistory(history);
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
                metaTv.setText(hex + "  " + rgb + "\n" + formatTimestamp(entry.timestamp));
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
                    saveHistory(new ArrayList<>());
                    Toast.makeText(this, "History cleared", Toast.LENGTH_SHORT).show();
                })
                .create();

        exportBtn.setOnClickListener(v -> exportHistoryToClipboard(history));
        importBtn.setOnClickListener(v -> importHistoryFromClipboard(history, () -> {
            adapter.notifyDataSetChanged();
            dialog.setTitle("Captured Colors (" + history.size() + ")");
        }));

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
                            showColorEditorDialog(history, position, adapter, dialog);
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
                                        entry.name = newName.isEmpty() ? formatTimestamp(now) : newName;
                                        entry.timestamp = now;
                                        saveHistory(history);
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
                                        saveHistory(history);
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

    private void rgbToHsl(int r, int g, int b, float[] outHsl) {
        float rf = r / 255f;
        float gf = g / 255f;
        float bf = b / 255f;
        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float d = max - min;
        float h = 0f;
        float s = 0f;
        float l = (max + min) / 2f;

        if (d != 0f) {
            s = d / (1f - Math.abs(2f * l - 1f));
            if (max == rf) {
                h = 60f * (((gf - bf) / d) % 6f);
            } else if (max == gf) {
                h = 60f * (((bf - rf) / d) + 2f);
            } else {
                h = 60f * (((rf - gf) / d) + 4f);
            }
            if (h < 0f) h += 360f;
        }
        outHsl[0] = h;
        outHsl[1] = Math.max(0f, Math.min(100f, s * 100f));
        outHsl[2] = Math.max(0f, Math.min(100f, l * 100f));
    }

    private int hslToRgb(float h, float sPct, float lPct) {
        float s = sPct / 100f;
        float l = lPct / 100f;
        float c = (1f - Math.abs(2f * l - 1f)) * s;
        float x = c * (1f - Math.abs(((h / 60f) % 2f) - 1f));
        float m = l - c / 2f;
        float rf, gf, bf;

        if (h < 60f) {
            rf = c; gf = x; bf = 0f;
        } else if (h < 120f) {
            rf = x; gf = c; bf = 0f;
        } else if (h < 180f) {
            rf = 0f; gf = c; bf = x;
        } else if (h < 240f) {
            rf = 0f; gf = x; bf = c;
        } else if (h < 300f) {
            rf = x; gf = 0f; bf = c;
        } else {
            rf = c; gf = 0f; bf = x;
        }

        return Color.rgb(
                clamp(Math.round((rf + m) * 255f)),
                clamp(Math.round((gf + m) * 255f)),
                clamp(Math.round((bf + m) * 255f)));
    }

    private Button addHslPresetRow(LinearLayout container, TextView label, SeekBar seek,
                                   String buttonText, String description) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button preset = new Button(this);
        preset.setText(buttonText);
        preset.setContentDescription(description);
        row.addView(preset, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        container.addView(row);
        container.addView(seek);
        return preset;
    }

    private void showColorEditorDialog(List<ColorEntry> history, int position,
                                       ArrayAdapter<ColorEntry> adapter, AlertDialog historyDialog) {
        ColorEntry entry = history.get(position);
        final int[] editedColor = {entry.color};
        final boolean[] syncing = {false};

        ScrollView scroll = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(14), dp(20), dp(8));
        scroll.addView(container);

        LinearLayout previewRow = new LinearLayout(this);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER_VERTICAL);

        View previewSwatch = new View(this);
        previewSwatch.setBackgroundColor(editedColor[0]);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        swLp.setMarginEnd(dp(14));
        previewRow.addView(previewSwatch, swLp);

        TextView previewText = new TextView(this);
        previewText.setTypeface(Typeface.MONOSPACE);
        previewText.setTextSize(13f);
        previewRow.addView(previewText);
        container.addView(previewRow);

        TextView nameLabel = new TextView(this);
        nameLabel.setText("Name:");
        nameLabel.setPadding(0, dp(12), 0, dp(2));
        container.addView(nameLabel);

        EditText nameInput = new EditText(this);
        nameInput.setText(entry.name);
        nameInput.setSelection(entry.name.length());
        nameInput.setSingleLine(true);
        container.addView(nameInput);

        TextView rLbl = new TextView(this);
        SeekBar rSeek = new SeekBar(this); rSeek.setMax(255);
        TextView gLbl = new TextView(this);
        SeekBar gSeek = new SeekBar(this); gSeek.setMax(255);
        TextView bLbl = new TextView(this);
        SeekBar bSeek = new SeekBar(this); bSeek.setMax(255);

        TextView hLbl = new TextView(this);
        SeekBar hSeek = new SeekBar(this); hSeek.setMax(HUE_CIRCLE_DEGREES);
        TextView sLbl = new TextView(this);
        SeekBar sSeek = new SeekBar(this); sSeek.setMax(100);
        TextView lLbl = new TextView(this);
        SeekBar lSeek = new SeekBar(this); lSeek.setMax(100);

        TextView rgbHeader = new TextView(this);
        rgbHeader.setText("RGB");
        rgbHeader.setTypeface(Typeface.DEFAULT_BOLD);
        rgbHeader.setPadding(0, dp(12), 0, dp(4));
        container.addView(rgbHeader);
        container.addView(rLbl); container.addView(rSeek);
        container.addView(gLbl); container.addView(gSeek);
        container.addView(bLbl); container.addView(bSeek);

        TextView hslHeader = new TextView(this);
        hslHeader.setText("HSL");
        hslHeader.setTypeface(Typeface.DEFAULT_BOLD);
        hslHeader.setPadding(0, dp(12), 0, dp(4));
        container.addView(hslHeader);
        Button hPreset = addHslPresetRow(container, hLbl, hSeek, "Set hue", "Set hue preset");
        Button sPreset = addHslPresetRow(container, sLbl, sSeek, "50%", "Set saturation to 50 percent");
        Button lPreset = addHslPresetRow(container, lLbl, lSeek, "50%", "Set lightness to 50 percent");

        Runnable updateReadout = () -> {
            int c = editedColor[0];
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
        };

        int initR = Color.red(editedColor[0]);
        int initG = Color.green(editedColor[0]);
        int initB = Color.blue(editedColor[0]);
        float[] initHsl = new float[3];
        rgbToHsl(initR, initG, initB, initHsl);
        syncing[0] = true;
        rSeek.setProgress(initR);
        gSeek.setProgress(initG);
        bSeek.setProgress(initB);
        hSeek.setProgress(Math.round(initHsl[0]));
        sSeek.setProgress(Math.round(initHsl[1]));
        lSeek.setProgress(Math.round(initHsl[2]));
        syncing[0] = false;
        updateReadout.run();

        SeekBar.OnSeekBarChangeListener rgbListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (syncing[0] || !fromUser) return;
                syncing[0] = true;
                int r = rSeek.getProgress();
                int g = gSeek.getProgress();
                int b = bSeek.getProgress();
                editedColor[0] = Color.rgb(r, g, b);
                float[] hsl = new float[3];
                rgbToHsl(r, g, b, hsl);
                hSeek.setProgress(Math.round(hsl[0]));
                sSeek.setProgress(Math.round(hsl[1]));
                lSeek.setProgress(Math.round(hsl[2]));
                updateReadout.run();
                syncing[0] = false;
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        rSeek.setOnSeekBarChangeListener(rgbListener);
        gSeek.setOnSeekBarChangeListener(rgbListener);
        bSeek.setOnSeekBarChangeListener(rgbListener);

        Runnable updateFromHsl = () -> {
            syncing[0] = true;
            int c = hslToRgb(hSeek.getProgress(), sSeek.getProgress(), lSeek.getProgress());
            editedColor[0] = c;
            rSeek.setProgress(Color.red(c));
            gSeek.setProgress(Color.green(c));
            bSeek.setProgress(Color.blue(c));
            updateReadout.run();
            syncing[0] = false;
        };

        SeekBar.OnSeekBarChangeListener hslListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (syncing[0] || !fromUser) return;
                updateFromHsl.run();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        hSeek.setOnSeekBarChangeListener(hslListener);
        sSeek.setOnSeekBarChangeListener(hslListener);
        lSeek.setOnSeekBarChangeListener(hslListener);

        hPreset.setOnClickListener(v -> {
            String[] hues = new String[HUE_CIRCLE_DEGREES / HUE_STEP_DEGREES];
            for (int i = 0; i < hues.length; i++) {
                hues[i] = (i * HUE_STEP_DEGREES) + "°";
            }
            new AlertDialog.Builder(this)
                    .setTitle("Set hue")
                    .setItems(hues, (d, which) -> {
                        hSeek.setProgress(which * HUE_STEP_DEGREES);
                        updateFromHsl.run();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        sPreset.setOnClickListener(v -> {
            sSeek.setProgress(HSL_PRESET_PERCENT);
            updateFromHsl.run();
        });
        lPreset.setOnClickListener(v -> {
            lSeek.setProgress(HSL_PRESET_PERCENT);
            updateFromHsl.run();
        });

        new AlertDialog.Builder(this)
                .setTitle("Edit Color")
                .setView(scroll)
                .setPositiveButton("Save", (d, w) -> {
                    long now = System.currentTimeMillis();
                    String newName = nameInput.getText().toString().trim();
                    entry.color = editedColor[0];
                    entry.name = newName.isEmpty() ? formatTimestamp(now) : newName;
                    entry.timestamp = now;
                    saveHistory(history);
                    adapter.notifyDataSetChanged();
                    Toast.makeText(this, "Updated " + entry.name, Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Save as New", (d, w) -> {
                    long now = System.currentTimeMillis();
                    String newName = nameInput.getText().toString().trim();
                    if (newName.isEmpty() || newName.equals(entry.name)) {
                        newName = formatTimestamp(now);
                    }
                    history.add(0, new ColorEntry(editedColor[0], newName, now));
                    if (history.size() > MAX_HISTORY) {
                        history.subList(MAX_HISTORY, history.size()).clear();
                    }
                    saveHistory(history);
                    adapter.notifyDataSetChanged();
                    historyDialog.setTitle("Captured Colors (" + history.size() + ")");
                    Toast.makeText(this, "Saved new: " + newName, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void closeCamera() {
        resetPreviewUi();
        previewBuilder = null;
        if (captureSession != null) { captureSession.close(); captureSession = null; }
        if (cameraDevice != null) { cameraDevice.close(); cameraDevice = null; }
        if (previewSurface != null) { previewSurface.release(); previewSurface = null; }
        if (imageReader != null) {
            ImageReader reader = imageReader;
            imageReader = null;
            reader.setOnImageAvailableListener(null, null);
            // Finish sampling any acquired image before closing its reader.
            bgHandler.post(reader::close);
            bgHandler.getLooper().quitSafely();
            bgHandler = null;
        }
    }
}
