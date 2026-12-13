package net.basov.whatcoloristhis;

import android.graphics.Color;

final class ColorUtils {
    static final int HUE_CIRCLE_DEGREES = 360;
    private static final int HUE_STEP_DEGREES = 30;

    private ColorUtils() {}

    static int nextHue(int degrees) {
        int nextStep = degrees / HUE_STEP_DEGREES + 1;
        return nextStep * HUE_STEP_DEGREES % HUE_CIRCLE_DEGREES;
    }

    static int nextSaturation(int percent) {
        return percent >= 50 && percent < 100 ? 100 : 50;
    }

    static String hex(int color) {
        char[] text = new char[7];
        text[0] = '#';
        for (int i = 6; i > 0; i--) {
            text[i] = "0123456789ABCDEF".charAt(color & 15);
            color >>>= 4;
        }
        return new String(text);
    }

    static String rgb(int color) {
        return "RGB(" + Color.red(color) + ", " + Color.green(color) + ", " + Color.blue(color) + ")";
    }

    static int clamp(int val) {
        return Math.max(0, Math.min(255, val));
    }

    static void rgbToHsl(int r, int g, int b, float[] outHsl) {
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

    static int hslToRgb(float h, float sPct, float lPct) {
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

        int r = clamp(Math.round((rf + m) * 255f));
        int g = clamp(Math.round((gf + m) * 255f));
        int b = clamp(Math.round((bf + m) * 255f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
