package net.basov.whatcoloristhis;

public final class ColorUtilsTest {
    public static void main(String[] args) {
        checkPresets();
        checkFormatting();
        checkClamp();
        checkKnownColors();
        checkRgbRoundTrips();
        checkHslSliders();
        System.out.println("Color conversion tests passed.");
    }

    private static void checkPresets() {
        for (int hue = 0; hue <= 360; hue++) {
            int expected = hue % 360;
            do {
                expected = (expected + 1) % 360;
            } while (expected % 30 != 0);
            if (ColorUtils.nextHue(hue) != expected) {
                throw new AssertionError("Next hue from " + hue);
            }
        }
        for (int saturation = 0; saturation <= 100; saturation++) {
            int expected = saturation < 50 || saturation == 100 ? 50 : 100;
            int next = ColorUtils.nextSaturation(saturation);
            if (next != expected || ColorUtils.nextSaturation(next) != (expected == 50 ? 100 : 50)) {
                throw new AssertionError("Next saturation from " + saturation);
            }
        }
        System.out.println("HSL preset tests passed.");
    }

    private static void checkFormatting() {
        checkText(0xff000000, "#000000", "RGB(0, 0, 0)");
        checkText(0xffffffff, "#FFFFFF", "RGB(255, 255, 255)");
        checkText(0x8001abf0, "#01ABF0", "RGB(1, 171, 240)");
        checkText(0x0000000f, "#00000F", "RGB(0, 0, 15)");
    }

    private static void checkText(int color, String hex, String rgb) {
        if (!hex.equals(ColorUtils.hex(color)) || !rgb.equals(ColorUtils.rgb(color))) {
            throw new AssertionError("Unexpected color text for " + hex);
        }
    }

    private static void checkClamp() {
        for (int value = -1024; value <= 1024; value++) {
            int expected = value < 0 ? 0 : value > 255 ? 255 : value;
            if (ColorUtils.clamp(value) != expected) {
                throw new AssertionError("clamp failed for " + value);
            }
        }
    }

    private static void checkKnownColors() {
        checkColor(0x000000, 0, 0, 0);
        checkColor(0xffffff, 0, 0, 100);
        checkColor(0x808080, 0, 0, 12800f / 255);
        checkColor(0xff0000, 0, 100, 50);
        checkColor(0xffff00, 60, 100, 50);
        checkColor(0x00ff00, 120, 100, 50);
        checkColor(0x00ffff, 180, 100, 50);
        checkColor(0x0000ff, 240, 100, 50);
        checkColor(0xff00ff, 300, 100, 50);
        checkColor(0x336699, 210, 50, 40);
        checkColor(0xcc6699, 330, 50, 60);
        if (ColorUtils.hslToRgb(360, 100, 50) != 0xffff0000) {
            throw new AssertionError("360 degrees must wrap to red");
        }
    }

    private static void checkColor(int rgb, float hue, float saturation, float lightness) {
        float[] hsl = new float[3];
        ColorUtils.rgbToHsl(rgb >> 16, (rgb >> 8) & 255, rgb & 255, hsl);
        if (Math.abs(hsl[0] - hue) > 0.001 || Math.abs(hsl[1] - saturation) > 0.001
                || Math.abs(hsl[2] - lightness) > 0.001
                || ColorUtils.hslToRgb(hue, saturation, lightness) != (0xff000000 | rgb)) {
            throw new AssertionError(String.format("Unexpected conversion for #%06X", rgb));
        }
    }

    private static void checkRgbRoundTrips() {
        float[] hsl = new float[3];
        for (int rgb = 0; rgb <= 0xffffff; rgb++) {
            ColorUtils.rgbToHsl(rgb >> 16, (rgb >> 8) & 255, rgb & 255, hsl);
            if (!(hsl[0] >= 0 && hsl[0] < 360 && hsl[1] >= 0 && hsl[1] <= 100
                    && hsl[2] >= 0 && hsl[2] <= 100)
                    || ColorUtils.hslToRgb(hsl[0], hsl[1], hsl[2]) != (0xff000000 | rgb)) {
                throw new AssertionError(String.format("Round trip failed for #%06X", rgb));
            }
        }
        System.out.println("Checked 16,777,216 RGB colors.");
    }

    private static void checkHslSliders() {
        for (int h = 0; h <= 360; h++) {
            for (int s = 0; s <= 100; s++) {
                for (int l = 0; l <= 100; l++) {
                    int color = ColorUtils.hslToRgb(h, s, l);
                    if ((color >>> 24) != 255
                            || !matches((color >> 16) & 255, h, s, l)
                            || !matches((color >> 8) & 255, h + 240, s, l)
                            || !matches(color & 255, h + 120, s, l)) {
                        throw new AssertionError("Unexpected RGB for HSL " + h + ", " + s + ", " + l);
                    }
                }
            }
        }
        System.out.println("Checked 3,682,561 HSL slider combinations.");
    }

    private static boolean matches(int channel, int hue, int saturation, int lightness) {
        // Evaluate each channel as a shifted wave, independent of the sector calculation.
        double k = (hue % 360) / 30.0;
        double wave = Math.max(-1, Math.min(1, Math.min(k - 3, 9 - k)));
        double l = lightness / 100.0;
        double expected = 255 * (l - saturation / 100.0 * Math.min(l, 1 - l) * wave);
        // Allow either nearest byte at a rounding tie, including float error.
        return Math.abs(channel - expected) <= 0.5001;
    }
}
