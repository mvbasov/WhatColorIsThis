package net.basov.whatcoloristhis;

import android.graphics.Color;

final class WhiteBalance {
    private final int minChannel;

    WhiteBalance(boolean greyCard) {
        // Allow darker grey readings while keeping a noise floor.
        minChannel = greyCard ? 40 : 64;
    }

    private int count, red, green, blue;
    private String issue = "No reference samples after WB lock.";
    private int lastColor;

    String failure() {
        return lastColor == 0 ? issue : issue + " " + ColorUtils.rgb(lastColor);
    }

    float r = 1, g = 1, b = 1;

    // Require five consecutive stable, reasonably neutral reference samples.
    boolean add(int color) {
        int x = Color.red(color), y = Color.green(color), z = Color.blue(color);
        int low = Math.min(x, Math.min(y, z)), high = Math.max(x, Math.max(y, z));
        lastColor = color;
        if (high >= 250 || low < minChannel || high > 1.6f * low) {
            issue = high >= 250 ? "Reference too bright. Avoid glare."
                    : low < minChannel ? "Reference too dark. Add light."
                    : "Strong color cast. Check reference and lighting.";
            clear();
            return false;
        }
        // Exposure is automatic. Compare channel proportions at a common brightness.
        float scale = 540f / (x + y + z);
        float previous = count == 0 ? 0 : 540f / (red + green + blue);
        if (count > 0 && (Math.abs(x * scale - red * previous) > 8
                || Math.abs(y * scale - green * previous) > 8
                || Math.abs(z * scale - blue * previous) > 8)) {
            clear();
        }
        issue = "Need five stable samples. Hold still in steady light.";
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

    int measured() {
        return Color.rgb(Math.round(red / (float) count), Math.round(green / (float) count),
                Math.round(blue / (float) count));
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
