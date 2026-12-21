package net.basov.whatcoloristhis;

import android.content.SharedPreferences;

public final class AppSettingsTest {
    public static void main(String[] args) {
        SharedPreferences prefs = new SharedPreferences();
        AppSettings settings = new AppSettings(prefs);
        check(!settings.isLeftHanded() && settings.arcRadiusDp() == 148, "Layout defaults");
        check(settings.isRectSampling() && settings.sampleHalfSize() == 10
                && settings.rectSize() == 21, "Sampling defaults");
        check(settings.wbReference() == 0, "Default to printer paper");
        check(!settings.lockExposure(), "Automatic exposure by default");
        check(prefs.getAll().isEmpty(), "Reading defaults must not write preferences");

        settings.setLockExposure(true);
        check(new AppSettings(prefs).lockExposure(), "Remember exposure lock");
        settings.setLockExposure(false);
        check(!new AppSettings(prefs).lockExposure(), "Restore automatic exposure");
        settings.setRectSampling(false);
        check(new AppSettings(prefs).sampleHalfSize() == 0, "Remember single pixel");
        settings.setRectSampling(true);
        check(new AppSettings(prefs).rectSize() == 21, "Keep new size across mode changes");
        prefs.edit().remove("cfg_rect_size").apply();
        check(new AppSettings(prefs).rectSize() == 11, "Keep legacy averaging default");

        prefs.edit().putBoolean("cfg_left_hand", true).putInt("cfg_arc_radius", 220)
                .putBoolean("cfg_rect_sample", true).putInt("cfg_rect_size", 20)
                .putString("color_history", "-1").apply();
        settings = new AppSettings(prefs);
        check(settings.isLeftHanded() && settings.arcRadiusDp() == 220, "Existing layout");
        check(settings.sampleHalfSize() == 20 && settings.rectSize() == 41, "Existing sample");

        for (int i : new int[]{1, AppSettings.PHOTO_GREY, 0}) {
            settings.setWbReference(i);
            check(new AppSettings(prefs).wbReference() == i, "Remember WB reference");
        }
        prefs.edit().putInt("cfg_wb_reference", 3).apply();
        check(settings.wbReference() == 0, "Ignore invalid WB reference");

        settings.setLeftHanded(false);
        settings.setArcRadiusDp(100);
        settings.setRectHalfSize(2);
        check(settings.rectSize() == 5 && settings.sampleHalfSize() == 2, "Minimum sample");
        settings.setRectSampling(false);
        check(settings.sampleHalfSize() == 0, "Point sampling");

        AppSettings restored = new AppSettings(prefs);
        check(!restored.isLeftHanded() && restored.arcRadiusDp() == 100, "Saved layout");
        check(!restored.isRectSampling() && restored.rectHalfSize() == 2, "Saved sample");
        restored.setRectSampling(true);
        check(restored.sampleHalfSize() == 2, "Restore rectangle size after point sampling");
        check("-1".equals(new ColorHistory(prefs).storedValue()), "Keep history intact");
        prefs.edit().putInt("cfg_rect_size", Integer.MIN_VALUE).apply();
        check(new AppSettings(prefs).sampleHalfSize() == 2, "Negative saved half-size");
        prefs.edit().putInt("cfg_rect_size", Integer.MAX_VALUE).apply();
        check(new AppSettings(prefs).sampleHalfSize() == 20, "Oversized saved half-size");
        check(prefs.getInt("cfg_rect_size", 0) == Integer.MAX_VALUE, "Loading must not write");
        System.out.println("App settings tests passed.");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
