package net.basov.whatcoloristhis;

public final class ColorUtilsTest {
    public static void main(String[] args) {
        checkFormatting();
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

    private static void checkClamp() {
        for (int value = -1024; value <= 1024; value++) {
            int expected = value < 0 ? 0 : value > 255 ? 255 : value;
            if (ColorUtils.clamp(value) != expected) {
                throw new AssertionError("clamp failed for " + value);
            }
        }
    }
}
