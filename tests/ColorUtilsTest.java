package net.basov.whatcoloristhis;

public final class ColorUtilsTest {
    public static void main(String[] args) {
        checkFormatting();
        checkHsl(0xff000000, "HSL(0°, 0%, 0%)");
        checkHsl(0xffffffff, "HSL(0°, 0%, 100%)");
        checkHsl(0xff888888, "HSL(0°, 0%, 53%)");
        checkHsl(0xffff0000, "HSL(0°, 100%, 50%)");
        checkHsl(0xff00ff00, "HSL(120°, 100%, 50%)");
        checkHsl(0xff0000ff, "HSL(240°, 100%, 50%)");
        checkHsl(0xff1943b1, "HSL(223°, 75%, 40%)");
        checkHsl(0x80ff80c0, "HSL(330°, 100%, 75%)");
        checkHsl(0xffff0001, "HSL(0°, 100%, 50%)");
        checkClamp();
        System.out.println("Color formatting and clamp tests passed.");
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

    private static void checkHsl(int color, String expected) {
        String actual = ColorUtils.hsl(color);
        if (!expected.equals(actual)) throw new AssertionError(expected + " vs " + actual);
    }

    private static void checkClamp() {
        for (int value = -1024; value <= 1024; value++) {
            int expected = value < 0 ? 0 : value > 255 ? 255 : value;
            if (ColorUtils.clamp(value) != expected) {
                throw new AssertionError("clamp failed for " + value);
            }
        }
    }
}
