package net.basov.whatcoloristhis;

import android.graphics.Color;

final class ColorUtils {
    private ColorUtils() {}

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

    static String hsl(int color) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        int range = max - min, sum = max + min;
        int hue = 0, saturation = 0;
        if (range != 0) {
            int sector = max == r ? g - b
                    : max == g ? 2 * range + b - r : 4 * range + r - g;
            if (sector < 0) sector += 6 * range;
            hue = Math.round(60f * sector / range) % 360;
            saturation = Math.round(100f * range / Math.min(sum, 510 - sum));
        }
        int lightness = Math.round(100f * sum / 510);
        return "HSL(" + hue + "°, " + saturation + "%, " + lightness + "%)";
    }

    static int clamp(int val) {
        return Math.max(0, Math.min(255, val));
    }
}
