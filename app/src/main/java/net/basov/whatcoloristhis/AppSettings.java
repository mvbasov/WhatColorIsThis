package net.basov.whatcoloristhis;

import android.content.SharedPreferences;

final class AppSettings {
    private static final String KEY_LEFT_HAND = "cfg_left_hand";
    private static final String KEY_ARC_RADIUS = "cfg_arc_radius";
    private static final String KEY_RECT_SAMPLE = "cfg_rect_sample";
    private static final String KEY_RECT_SIZE = "cfg_rect_size";

    private static final String KEY_LOCK_EXPOSURE = "cfg_lock_exposure";
    private static final String KEY_WB_REFERENCE = "cfg_wb_reference";
    static final String[] WB_REFERENCES = {"Printer paper", "Photo white", "Photo grey (18%)"};
    static final int PHOTO_GREY = 2;

    static final int MIN_ARC_RADIUS_DP = 100;
    static final int MAX_ARC_RADIUS_DP = 220;
    private static final int DEFAULT_ARC_RADIUS_DP = 148;
    static final int MIN_RECT_HALF_SIZE_PX = 2;
    static final int MAX_RECT_HALF_SIZE_PX = 20;
    private static final int DEFAULT_RECT_HALF_SIZE_PX = 10;

    private final SharedPreferences prefs;
    private boolean leftHanded;
    private int arcRadiusDp;

    // The camera thread reads these while the settings dialog is open.
    private volatile boolean rectSampling;
    private volatile int rectHalfSize;

    AppSettings(SharedPreferences prefs) {
        this.prefs = prefs;
        String json = prefs.getString("cfg_cct", null);
        if (json != null) {
            try {
                profile = CctProfile.parse(json);
                enabled = prefs.getBoolean("cfg_use_cct", false);
            } catch (org.json.JSONException ignored) {
                // An unreadable profile must not prevent normal capture.
            }
        }
        leftHanded = prefs.getBoolean(KEY_LEFT_HAND, false);
        arcRadiusDp = prefs.getInt(KEY_ARC_RADIUS, DEFAULT_ARC_RADIUS_DP);
        rectSampling = prefs.getBoolean(KEY_RECT_SAMPLE, true);
        // Older versions saved the mode without a size when the slider stayed at 11 × 11.
        int half = prefs.getInt(KEY_RECT_SIZE, prefs.contains(KEY_RECT_SAMPLE) ? 5 : DEFAULT_RECT_HALF_SIZE_PX);
        rectHalfSize = Math.max(MIN_RECT_HALF_SIZE_PX, Math.min(MAX_RECT_HALF_SIZE_PX, half));
    }

    boolean isLeftHanded() { return leftHanded; }
    int arcRadiusDp() { return arcRadiusDp; }
    boolean isRectSampling() { return rectSampling; }
    int rectHalfSize() { return rectHalfSize; }
    int rectSize() { return rectHalfSize * 2 + 1; }
    int sampleHalfSize() { return rectSampling ? rectHalfSize : 0; }

    private CctProfile profile;
    private boolean enabled;

    CctProfile profile() { return profile; }
    boolean useProfile() { return enabled && profile != null; }

    void enableProfile(boolean use) {
        enabled = use;
        prefs.edit().putBoolean("cfg_use_cct", use).apply();
    }

    void saveProfile(CctProfile value) throws org.json.JSONException {
        String json = value == null ? null : value.encode();
        profile = value;
        enabled = value != null;
        prefs.edit().putString("cfg_cct", json).putBoolean("cfg_use_cct", enabled).apply();
    }

    boolean lockExposure() {
        return prefs.getBoolean(KEY_LOCK_EXPOSURE, false);
    }

    void setLockExposure(boolean enabled) {
        prefs.edit().putBoolean(KEY_LOCK_EXPOSURE, enabled).apply();
    }

    int wbReference() {
        int index = prefs.getInt(KEY_WB_REFERENCE, 0);
        return index >= 0 && index < WB_REFERENCES.length ? index : 0;
    }

    void setWbReference(int index) {
        prefs.edit().putInt(KEY_WB_REFERENCE, index).apply();
    }

    void setLeftHanded(boolean enabled) {
        leftHanded = enabled;
        prefs.edit().putBoolean(KEY_LEFT_HAND, enabled).apply();
    }

    void setArcRadiusDp(int radius) {
        arcRadiusDp = radius;
        prefs.edit().putInt(KEY_ARC_RADIUS, radius).apply();
    }

    void setRectSampling(boolean enabled) {
        rectSampling = enabled;
        prefs.edit().putBoolean(KEY_RECT_SAMPLE, enabled).putInt(KEY_RECT_SIZE, rectHalfSize).apply();
    }

    void setRectHalfSize(int size) {
        rectHalfSize = size;
        prefs.edit().putInt(KEY_RECT_SIZE, size).apply();
    }
}
