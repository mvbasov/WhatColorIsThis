package net.basov.whatcoloristhis;

import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.ColorSpaceTransform;
import android.hardware.camera2.params.RggbChannelVector;
import android.os.Build;
import android.util.LongSparseArray;
import android.util.Rational;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Shared WB temperature estimation. Only diagnostic builds export frame metadata.
// All calls are on the UI looper.
final class CameraDiagnostics extends CameraCaptureSession.CaptureCallback {
    private final LongSparseArray<TotalCaptureResult> recent = new LongSparseArray<>();
    private CameraCaptureSession session;
    private long sampleTime, referenceTime;
    private TotalCaptureResult sample, reference;

    private JSONObject sensor;
    private java.util.Set<String> lenses = java.util.Collections.emptySet();
    private String activeLens = "";
    private JSONObject white;
    private CctProfile applied;
    private int calibratedKelvin;
    private String label = "";
    private CameraManager manager;
    private String cameraId;
    private final java.util.Map<String, JSONObject> profiles = new java.util.HashMap<>();

    // Read static metadata once for the selected rear camera, outside the frame loop.
    void setSensor(CameraManager manager, String cameraId, CameraCharacteristics camera) {
        this.manager = manager;
        this.cameraId = cameraId;
        profiles.clear();
        if (Build.VERSION.SDK_INT >= 29) {
            try { lenses = camera.getPhysicalCameraIds(); }
            catch (RuntimeException ignored) { lenses = java.util.Collections.emptySet(); }
        }
        sensor = profile(camera);
    }

    private static JSONObject profile(CameraCharacteristics camera) {
        JSONObject sensor = new JSONObject();
        characteristic(sensor, camera, "referenceIlluminant1", CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT1);
        characteristic(sensor, camera, "referenceIlluminant2", CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT2);
        characteristic(sensor, camera, "colorTransform1", CameraCharacteristics.SENSOR_COLOR_TRANSFORM1);
        characteristic(sensor, camera, "colorTransform2", CameraCharacteristics.SENSOR_COLOR_TRANSFORM2);
        characteristic(sensor, camera, "calibrationTransform1", CameraCharacteristics.SENSOR_CALIBRATION_TRANSFORM1);
        characteristic(sensor, camera, "calibrationTransform2", CameraCharacteristics.SENSOR_CALIBRATION_TRANSFORM2);
        return sensor;
    }

    private static void characteristic(JSONObject sensor, CameraCharacteristics camera, String name,
                                CameraCharacteristics.Key<?> key) {
        try {
            Object value = camera.get(key);
            if (value instanceof ColorSpaceTransform) {
                Rational[] elements = new Rational[9];
                ((ColorSpaceTransform) value).copyElements(elements, 0);
                value = numbers(elements, 9);
            }
            sensor.put(name, value);
        } catch (RuntimeException | JSONException ignored) {
            // One unavailable or malformed vendor field must not prevent capture.
        }
    }

    private static JSONArray numbers(Rational[] values, int size) throws JSONException {
        if (values == null || values.length != size) return null;
        JSONArray result = new JSONArray();
        for (Rational value : values) {
            if (value == null || !value.isFinite()) return null;
            result.put(value.doubleValue());
        }
        return result;
    }

    void start(CameraCaptureSession current) {
        session = current;
        activeLens = "";
        white = null;
        recent.clear();
        sample = reference = null;
        sampleTime = referenceTime = -1;
    }

    // An ImageReader image and its result can arrive in either order.
    @Override public void onCaptureCompleted(CameraCaptureSession source, CaptureRequest request,
                                             TotalCaptureResult result) {
        if (source != session) return;
        activeLens = lens(result);
        Long time = result.get(CaptureResult.SENSOR_TIMESTAMP);
        if (time == null) return;
        recent.put(time, result);
        if (recent.size() > 16) recent.removeAt(0);
        if (time == sampleTime) sample = result;
        if (time == referenceTime) reference = result;
    }

    void sampled(long timestamp) {
        sampleTime = timestamp;
        sample = recent.get(timestamp);
    }

    private double wbRed, wbBlue;
    private int q;

    void calibrated(long timestamp, WhiteBalance balance, boolean grey) {
        wbRed = grey ? balance.r : 0;
        wbBlue = grey ? balance.b : 0;
        q = 0;
        white = null;
        label = "";
        applied = null;
        calibratedKelvin = 0;
        referenceTime = timestamp;
        reference = recent.get(timestamp);
    }

    private static String lens(TotalCaptureResult result) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                String id = result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
                if (id != null) return id;
            } catch (RuntimeException ignored) {
                // The active physical ID is optional.
            }
        }
        return "";
    }

    boolean accepts(CctProfile p) {
        return session != null && p.manufacturer.equals(Build.MANUFACTURER) && p.model.equals(Build.MODEL)
                && p.camera.equals(cameraId) && (p.physical.equals(activeLens) || lenses.contains(p.physical));
    }

    // The final reference result may arrive after its image. Compute once
    // when available and only redo interpolation if the active profile changes.
    String temperature(AppSettings settings) {
        if (reference == null || !activeLens.equals(lens(reference))) return "";
        if (white == null) {
            try {
                white = new JSONObject().put("matched", true).put("physicalCameraId", activeLens)
                        .put("neutralColorPoint", numbers(reference.get(CaptureResult.SENSOR_NEUTRAL_COLOR_POINT), 3));
                estimate(white, new JSONObject());
            } catch (JSONException | RuntimeException e) { white = new JSONObject(); }
            if (BuildConfig.DIAGNOSTIC && wbRed > 0) {
                try {
                    RggbChannelVector gains = reference.get(CaptureResult.COLOR_CORRECTION_GAINS);
                    if (gains != null) q = CctProfile.qKey(gains.getRed(), gains.getBlue(), wbRed, wbBlue);
                } catch (RuntimeException unavailable) { q = 0; }
            }
        }
        int k = white.optInt("cct");
        if (k == 0) return "";
        CctProfile profile = settings.useProfile() ? settings.profile() : null;
        if (label.isEmpty() || applied != profile) {
            applied = profile;
            calibratedKelvin = profile != null && profile.matches(Build.MANUFACTURER, Build.MODEL,
                    cameraId, activeLens) ? profile.interpolate(profile.qMode ? q : k) : 0;
            int display = calibratedKelvin == 0 ? k : calibratedKelvin;
            label = "\nWB ≈ " + ((display + 50) / 100 * 100) + (calibratedKelvin == 0 ? " K" : " K*");
            if (BuildConfig.DIAGNOSTIC && profile != null && profile.qMode)
                label += calibratedKelvin == 0 ? " (no Q)" : " Q";
        }
        return label;
    }

    JSONObject temperatureRecord(AppSettings settings) throws JSONException {
        if (temperature(settings).isEmpty()) return null;
        JSONObject reading = new JSONObject().put("estimated", white.getInt("cct"))
                .put("duv", white.getDouble("duv"));
        if (calibratedKelvin != 0) reading.put("calibrated", calibratedKelvin);
        return reading;
    }

    JSONObject snapshot(boolean calibrated) throws JSONException {
        JSONObject data = frame(sampleTime, sample);
        data.put("sensor", sensor);
        JSONObject used = new JSONObject();
        estimate(data, used);
        if (calibrated) {
            JSONObject last = frame(referenceTime, reference);
            estimate(last, used);
            if (q > 0 && activeLens.equals(last.optString("physicalCameraId", "")))
                last.put("q15", q / 1_000_000.0);
            data.put("lastCalibrationFrame", last);
        }
        if (used.length() > 0) data.put("physicalSensors", used);
        return data;
    }

    // Resolve the active lens separately for each matched frame. Do not query
    // the camera service in onCaptureCompleted or assume the lens stayed fixed.
    private void estimate(JSONObject data, JSONObject used) throws JSONException {
        if (!data.optBoolean("matched")) return;
        JSONArray neutral = data.optJSONArray("neutralColorPoint");
        JSONObject logical = Illuminant.estimate(sensor, neutral);
        JSONObject best = logical;
        String source = cameraId;
        String id = data.optString("physicalCameraId", "");
        if (!id.isEmpty() && !id.equals(cameraId)) {
            JSONObject physical = profiles.get(id);
            if (physical == null) {
                try {
                    physical = profile(manager.getCameraCharacteristics(id));
                    profiles.put(id, physical);
                } catch (CameraAccessException | RuntimeException unavailable) {
                    // Some logical cameras report an ID but deny access to its metadata.
                }
            }
            used.put(id, physical == null ? JSONObject.NULL : physical);
            JSONObject alternate = Illuminant.estimate(physical, neutral);
            if (alternate != null) {
                best = alternate;
                source = id;
                data.put("logicalEstimate", logical);
            }
        }
        if (best != null) {
            data.put("matrixCameraId", source).put("cct", best.getInt("cct"))
                    .put("duv", best.getDouble("duv"));
        }
    }

    private static JSONObject frame(long timestamp, TotalCaptureResult result) throws JSONException {
        JSONObject data = new JSONObject().put("timestampNs", timestamp).put("matched", result != null);
        if (result == null) return data;
        data.put("exposureNs", result.get(CaptureResult.SENSOR_EXPOSURE_TIME))
                .put("iso", result.get(CaptureResult.SENSOR_SENSITIVITY))
                .put("postRawBoostPercent", result.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST))
                .put("aeState", result.get(CaptureResult.CONTROL_AE_STATE))
                .put("aeLock", result.get(CaptureResult.CONTROL_AE_LOCK))
                .put("awbState", result.get(CaptureResult.CONTROL_AWB_STATE))
                .put("awbLock", result.get(CaptureResult.CONTROL_AWB_LOCK))
                .put("afState", result.get(CaptureResult.CONTROL_AF_STATE))
                .put("focusDistance", result.get(CaptureResult.LENS_FOCUS_DISTANCE));
        try {
            data.put("neutralColorPoint", numbers(result.get(CaptureResult.SENSOR_NEUTRAL_COLOR_POINT), 3));
        } catch (RuntimeException ignored) {
            // Optional on cameras without RAW support.
        }
        String physical = lens(result);
        if (!physical.isEmpty()) data.put("physicalCameraId", physical);
        RggbChannelVector gains = result.get(CaptureResult.COLOR_CORRECTION_GAINS);
        if (gains != null) data.put("gainsRggb", new JSONArray().put(gains.getRed())
                .put(gains.getGreenEven()).put(gains.getGreenOdd()).put(gains.getBlue()));
        return data;
    }
}
