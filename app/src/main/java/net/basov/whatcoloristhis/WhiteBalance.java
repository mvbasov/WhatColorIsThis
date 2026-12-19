package net.basov.whatcoloristhis;

import android.graphics.Color;

final class WhiteBalance {
    private int count, red, green, blue;
    float r = 1, g = 1, b = 1;

    // Require five consecutive stable, reasonably neutral paper samples.
    boolean add(int color) {
        int x = Color.red(color), y = Color.green(color), z = Color.blue(color);
        int low = Math.min(x, Math.min(y, z)), high = Math.max(x, Math.max(y, z));
        if (low < 64 || high >= 250 || high > 1.6f * low) {
            clear();
            return false;
        }
        if (count > 0 && (Math.abs(x - red / count) > 8
                || Math.abs(y - green / count) > 8 || Math.abs(z - blue / count) > 8)) {
            clear();
        }
        red += x;
        green += y;
        blue += z;
        if (++count < 5) return false;
        // Neutralize the reference at its mean brightness, without forcing white to 255.
        float mean = (red + green + blue) / 3f;
        r = mean / red;
        g = mean / green;
        b = mean / blue;
        return true;
    }

    private void clear() {
        count = red = green = blue = 0;
    }

    int apply(int color) {
        return Color.rgb(ColorUtils.clamp(Math.round(Color.red(color) * r)),
                ColorUtils.clamp(Math.round(Color.green(color) * g)),
                ColorUtils.clamp(Math.round(Color.blue(color) * b)));
    }
}
