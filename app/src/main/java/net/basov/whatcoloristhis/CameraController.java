package net.basov.whatcoloristhis;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.hardware.display.DisplayManager;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Size;
import android.view.Display;
import android.view.Surface;
import android.view.TextureView;

import java.util.Arrays;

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

    private boolean hasFlash;
    private boolean isFlashOn;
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
                Integer orientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION);
                sensorOrientation = orientation == null ? 0 : orientation;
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

    @Override
    public void onImageAvailable(ImageReader reader) {
        if (reader != imageReader) return;
        Image image = reader.acquireLatestImage();
        if (image == null) return;
        try {
            long now = SystemClock.elapsedRealtime();
            if (now - lastSampleTime < SAMPLE_INTERVAL_MS) return;
            lastSampleTime = now;

            int color = ColorSampler.sampleCenter(image, settings.sampleHalfSize());
            final String hex = String.format("#%06X", (0xFFFFFF & color));
            final String rgb = String.format("RGB(%d, %d, %d)",
                    Color.red(color), Color.green(color), Color.blue(color));

            activity.runOnUiThread(() -> {
                if (!isResumed || cameraDevice == null || reader != imageReader) return;
                activity.showSample(color, hex + "\n" + rgb, hasFlash);
            });
        } finally {
            image.close();
        }
    }

    void toggleFlash() {
        if (!hasFlash || cameraDevice == null || previewBuilder == null || captureSession == null) return;
        int mode = isFlashOn ? CaptureRequest.FLASH_MODE_OFF : CaptureRequest.FLASH_MODE_TORCH;
        try {
            previewBuilder.set(CaptureRequest.FLASH_MODE, mode);
            captureSession.setRepeatingRequest(previewBuilder.build(), null, bgHandler);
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
        isFlashOn = false;
        activity.resetPreviewUi();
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
