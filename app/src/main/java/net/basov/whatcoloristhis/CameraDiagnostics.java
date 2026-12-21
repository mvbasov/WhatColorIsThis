package net.basov.whatcoloristhis;

import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.RggbChannelVector;
import android.util.LongSparseArray;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Only used in the diagnostic APK. All calls are on the UI looper.
final class CameraDiagnostics extends CameraCaptureSession.CaptureCallback {
    private final LongSparseArray<TotalCaptureResult> recent = new LongSparseArray<>();
    private CameraCaptureSession session;
    private long sampleTime, referenceTime;
    private TotalCaptureResult sample, reference;

    void start(CameraCaptureSession current) {
        session = current;
        recent.clear();
        sample = reference = null;
        sampleTime = referenceTime = -1;
    }

    // An ImageReader image and its result can arrive in either order.
    @Override public void onCaptureCompleted(CameraCaptureSession source, CaptureRequest request,
                                             TotalCaptureResult result) {
        if (source != session) return;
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

    void calibrated(long timestamp) {
        referenceTime = timestamp;
        reference = recent.get(timestamp);
    }

    JSONObject snapshot(boolean calibrated) throws JSONException {
        JSONObject data = frame(sampleTime, sample);
        if (calibrated) data.put("lastCalibrationFrame", frame(referenceTime, reference));
        return data;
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
        RggbChannelVector gains = result.get(CaptureResult.COLOR_CORRECTION_GAINS);
        if (gains != null) data.put("gainsRggb", new JSONArray().put(gains.getRed())
                .put(gains.getGreenEven()).put(gains.getGreenOdd()).put(gains.getBlue()));
        return data;
    }
}
