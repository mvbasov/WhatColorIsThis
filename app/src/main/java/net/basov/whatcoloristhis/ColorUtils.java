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

    static int clamp(int val) {
        return Math.max(0, Math.min(255, val));
    }
}
