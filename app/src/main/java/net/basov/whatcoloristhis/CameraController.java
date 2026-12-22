package net.basov.whatcoloristhis;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.ImageFormat;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.hardware.display.DisplayManager;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Handler;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Size;
import android.view.Display;
import android.view.Surface;
import android.view.TextureView;
import android.widget.Toast;

import java.util.Arrays;
import java.util.UUID;

final class CameraController implements TextureView.SurfaceTextureListener,
        ImageReader.OnImageAvailableListener, DisplayManager.DisplayListener {
    private static final int SAMPLE_INTERVAL_MS = 80;
    private static final int SAMPLE_WIDTH_PX = 640;
    private static final int SAMPLE_HEIGHT_PX = 480;
    private static final int PREVIEW_WIDTH_PX = 1280;
    private static final int PREVIEW_HEIGHT_PX = 720;

    private final MainActivity activity;
    private final TextureView textureView;
    private final AppSettings settings;
    private final ReticleView reticle;

    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private CaptureRequest.Builder previewBuilder;
    private volatile ImageReader imageReader;
    private Size previewSize;
    private int sensorOrientation;
    private float previewPixelsPerSample;
    private Size sampleSize;
    private Surface previewSurface;
    private Handler bgHandler;

    private boolean canLock, canLockExposure;
    private boolean awaitingCapture;
    private WhiteBalance balance;
    private volatile WhiteBalance pending;
    private long lockedAt;
    private final CameraDiagnostics diagnostics = new CameraDiagnostics();

    private void repeatPreview(CameraCaptureSession session) throws CameraAccessException {
        if (BuildConfig.DIAGNOSTIC || Boolean.TRUE.equals(previewBuilder.get(CaptureRequest.CONTROL_AWB_LOCK))) {
            // Camera state, timestamp matching and recording all run on the UI looper.
            session.setRepeatingRequest(previewBuilder.build(), diagnostics, null);
        } else {
            session.setRepeatingRequest(previewBuilder.build(), null, bgHandler);
        }
    }

    private boolean hasFlash;
    private volatile boolean isFlashOn;
    private int original, sampleSizePx;
    private boolean sampleFlash;
    private boolean isResumed = false;
    private volatile long lastSampleTime;

    CameraController(MainActivity activity, TextureView textureView, AppSettings settings,
                     ReticleView reticle) {
        this.activity = activity;
        this.textureView = textureView;
        this.settings = settings;
        this.reticle = reticle;
        textureView.setSurfaceTextureListener(this);
    }

    void resume() {
        isResumed = true;
        activity.getSystemService(DisplayManager.class).registerDisplayListener(this, null);
        tryOpen();
    }

    void pause() {
        isResumed = false;
        activity.getSystemService(DisplayManager.class).unregisterDisplayListener(this);
        closeCamera();
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        tryOpen();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        closeCamera();
        return true;
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int w, int h) {
        updatePreview();
    }

    // A 180-degree display rotation leaves the surface dimensions unchanged.
    @Override public void onDisplayChanged(int displayId) { updatePreview(); }
    @Override public void onDisplayAdded(int displayId) {}
    @Override public void onDisplayRemoved(int displayId) {}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}

    private void updatePreview() {
        Display display = textureView.getDisplay();
        int width = textureView.getWidth();
        int height = textureView.getHeight();
        if (cameraDevice == null || display == null || width == 0 || height == 0) return;
        int rotation = display.getRotation();
        int degrees = sensorOrientation - 90 * rotation;
        float scale = CameraSizes.previewScale(previewSize, degrees, width, height);
        textureView.setTransform(CameraSizes.previewTransform(previewSize, sensorOrientation,
                rotation, width, height, scale));
        reticle.setSampleGeometry(sampleSize, scale * previewPixelsPerSample, degrees);
    }

    void tryOpen() {
        if (!isResumed || imageReader != null || !textureView.isAvailable()) return;
        if (activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        activity.resetPreviewUi();
        CameraManager manager = activity.getSystemService(CameraManager.class);
        try {
            DisplayMetrics screen = activity.getResources().getDisplayMetrics();
            int maxPixels = Math.min(screen.widthPixels * screen.heightPixels, 1920 * 1080);
            String backCameraId = null;
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics chars = manager.getCameraCharacteristics(id);
                Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
                if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) continue;
                StreamConfigurationMap map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                if (map == null) continue;
                previewSize = CameraSizes.choose(map.getOutputSizes(SurfaceTexture.class),
                        PREVIEW_WIDTH_PX, PREVIEW_HEIGHT_PX, maxPixels, 1);
                sampleSize = CameraSizes.choose(map.getOutputSizes(ImageFormat.YUV_420_888),
                        SAMPLE_WIDTH_PX, SAMPLE_HEIGHT_PX, maxPixels,
                        2 * AppSettings.MAX_RECT_HALF_SIZE_PX + 1);
                if (previewSize == null || sampleSize == null) continue;

                Rect active = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
                int width = active == null ? sampleSize.getWidth() : active.width();
                int height = active == null ? sampleSize.getHeight() : active.height();
                previewPixelsPerSample = CameraSizes.streamScale(previewSize, width, height)
                        / CameraSizes.streamScale(sampleSize, width, height);
                backCameraId = id;
                diagnostics.setSensor(manager, id, chars);
                Integer orientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION);
                sensorOrientation = orientation == null ? 0 : orientation;
                canLock = Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE));
                canLockExposure = Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE));
                hasFlash = Boolean.TRUE.equals(chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE));
                break;
            }
            if (backCameraId == null) {
                cameraFailed();
                return;
            }

            ImageReader reader = ImageReader.newInstance(sampleSize.getWidth(), sampleSize.getHeight(),
                    ImageFormat.YUV_420_888, 2);
            imageReader = reader;
            HandlerThread thread = new HandlerThread("CameraBg");
            thread.start();
            bgHandler = new Handler(thread.getLooper());
            reader.setOnImageAvailableListener(this, bgHandler);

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
            texture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            updatePreview();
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
                                diagnostics.start(session);
                                repeatPreview(session);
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

    @Override
    public void onImageAvailable(ImageReader reader) {
        if (reader != imageReader) return;
        Image image = reader.acquireLatestImage();
        if (image == null) return;
        try {
            long now = SystemClock.elapsedRealtime();
            if (now - lastSampleTime < SAMPLE_INTERVAL_MS) return;
            lastSampleTime = now;

            WhiteBalance reference = pending;
            long timestamp = image.getTimestamp();
            int half = reference == null ? settings.sampleHalfSize() : 10;
            boolean torch = isFlashOn;
            int color = ColorSampler.sampleCenter(image, half);

            activity.runOnUiThread(() -> {
                if (!isResumed || cameraDevice == null || reader != imageReader) return;
                if (awaitingCapture || reference != pending) return;
                if (reference != null) {
                    if (timestamp >= lockedAt && reference.add(color)) {
                        diagnostics.calibrated(timestamp, reference, settings.wbReference() == AppSettings.PHOTO_GREY);
                        finishBalance(reference);
                    }
                    return;
                }
                // Keep the source sample even if two corrected colors round to the same RGB.
                if (BuildConfig.DIAGNOSTIC) diagnostics.sampled(timestamp);
                original = color;
                sampleSizePx = 2 * half + 1;
                sampleFlash = torch;
                activity.showSample(balance == null ? color : balance.apply(color), hasFlash, canLock,
                        balance == null ? "" : diagnostics.temperature(settings));
            });
        } finally {
            image.close();
        }
    }

    ColorHistory.ColorEntry recordCapture(int color, long now) throws JSONException {
        JSONObject device = new JSONObject().put("manufacturer", Build.MANUFACTURER)
                .put("model", Build.MODEL).put("camera", cameraDevice.getId());
        if (BuildConfig.DIAGNOSTIC) device.put("diagnostics", diagnostics.snapshot(balance != null));
        JSONObject wb = null;
        if (balance != null) {
            int ref = balance.measured();
            wb = ColorHistory.gains(balance.r, balance.g, balance.b)
                    .put("reference", ColorHistory.REFERENCES[settings.wbReference()])
                    .put("measured", new JSONArray().put((ref >> 16) & 255)
                            .put((ref >> 8) & 255).put(ref & 255));
        }
        ColorHistory.ColorEntry entry = new ColorHistory.ColorEntry(UUID.randomUUID(), color, ColorHistory.formatTimestamp(now),
                now, wb, wb == null ? null : ColorUtils.hex(original), device, BuildConfig.VERSION_NAME,
                sampleFlash, sampleSizePx);
        if (balance != null) entry.cct = diagnostics.temperatureRecord(settings);
        return entry;
    }

    boolean acceptsProfile(CctProfile p) {
        return diagnostics.accepts(p);
    }

    void whiteBalanceClicked() {
        if (awaitingCapture || pending != null || balance != null) {
            resetBalance();
            return;
        }
        CameraCaptureSession session = captureSession;
        activity.offerWhiteBalance(canLockExposure, () -> {
            if (session == null || session != captureSession || !canLock) return;
            awaitingCapture = true;
            activity.showCalibrationReady();
        });
    }

    void captureClicked() {
        if (!awaitingCapture) {
            if (pending == null) activity.captureCurrentColor();
            return;
        }
        awaitingCapture = false;
        WhiteBalance reference = new WhiteBalance(settings.wbReference() == AppSettings.PHOTO_GREY);
        boolean lockExposure = canLockExposure && settings.lockExposure();
        lockedAt = Long.MAX_VALUE;
        pending = reference;
        activity.showWhiteBalance(true, false);
        try {
            previewBuilder.set(CaptureRequest.CONTROL_AWB_LOCK, true);
            if (lockExposure) previewBuilder.set(CaptureRequest.CONTROL_AE_LOCK, true);
            captureSession.setRepeatingRequest(previewBuilder.build(), new CameraCaptureSession.CaptureCallback() {
                @Override
                public void onCaptureCompleted(CameraCaptureSession source, CaptureRequest request,
                                               TotalCaptureResult result) {
                    diagnostics.onCaptureCompleted(source, request, result);
                    if (pending != reference || lockedAt != Long.MAX_VALUE) return;
                    Long time = result.get(CaptureResult.SENSOR_TIMESTAMP);
                    Integer state = result.get(CaptureResult.CONTROL_AWB_STATE);
                    boolean locked = Boolean.TRUE.equals(result.get(CaptureResult.CONTROL_AWB_LOCK))
                            || (state != null && state == CaptureResult.CONTROL_AWB_STATE_LOCKED);
                    if (lockExposure && !Boolean.TRUE.equals(result.get(CaptureResult.CONTROL_AE_LOCK))
                            && !Integer.valueOf(CaptureResult.CONTROL_AE_STATE_LOCKED)
                                    .equals(result.get(CaptureResult.CONTROL_AE_STATE))) return;
                    if (locked && time != null) {
                        lockedAt = time;
                    }
                }
            }, null);
            textureView.postDelayed(() -> {
                if (pending != reference) return;
                if (lockedAt != Long.MAX_VALUE) balanceFailed(reference.failure());
                else balanceFailed(lockExposure ? "Locks unconfirmed. Retry without Lock exposure."
                        : "Camera did not confirm a timestamped WB lock.");
            }, 4000);
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            balanceFailed(lockExposure ? "Camera rejected locks. Retry without Lock exposure."
                    : "Camera rejected the WB lock request.");
        }
    }

    private void finishBalance(WhiteBalance reference) {
        // Keep AWB locked while sampling colors.
        try {
            repeatPreview(captureSession);
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            balanceFailed("Camera could not resume the calibrated preview.");
            return;
        }
        balance = reference;
        pending = null;
        ColorMatrix matrix = new ColorMatrix();
        matrix.setScale(balance.r, balance.g, balance.b, 1);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(matrix));
        textureView.setLayerPaint(paint);
        activity.showWhiteBalance(false, true);
    }

    private void balanceFailed(String reason) {
        resetBalance();
        Toast.makeText(activity, reason, Toast.LENGTH_LONG).show();
    }

    private void resetBalance() {
        if (awaitingCapture) {
            awaitingCapture = false;
            activity.showWhiteBalance(false, false);
            return;
        }
        if (pending == null && balance == null) return;
        try {
            previewBuilder.set(CaptureRequest.CONTROL_AWB_LOCK, false);
            if (canLockExposure && settings.lockExposure())
                previewBuilder.set(CaptureRequest.CONTROL_AE_LOCK, false);
            repeatPreview(captureSession);
            clearBalance();
            activity.showWhiteBalance(false, false);
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            cameraFailed();
        }
    }

    private void clearBalance() {
        awaitingCapture = false;
        pending = null;
        balance = null;
        textureView.setLayerPaint(null);
    }

    void toggleFlash() {
        resetBalance();
        if (!hasFlash || cameraDevice == null || previewBuilder == null || captureSession == null) return;
        int mode = isFlashOn ? CaptureRequest.FLASH_MODE_OFF : CaptureRequest.FLASH_MODE_TORCH;
        try {
            previewBuilder.set(CaptureRequest.FLASH_MODE, mode);
            repeatPreview(captureSession);
            isFlashOn = !isFlashOn;
            activity.showFlashState(isFlashOn);
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            activity.showFlashError();
        }
    }

    private void cameraFailed() {
        closeCamera();
        activity.showCameraError();
    }

    private void closeCamera() {
        clearBalance();
        isFlashOn = false;
        activity.resetPreviewUi();
        diagnostics.start(null);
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
