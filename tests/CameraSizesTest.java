package net.basov.whatcoloristhis;

import android.util.Size;

public final class CameraSizesTest {
    public static void main(String[] args) {
        Size vga = new Size(640, 480);
        Size hd = new Size(1280, 720);
        Size fullHd = new Size(1920, 1080);
        Size small = new Size(320, 240);
        Size wide = new Size(640, 360);
        Size tiny = new Size(64, 40);
        int limit = 1920 * 1080;

        Size[] common = {fullHd, small, hd, wide, vga};
        check(CameraSizes.choose(common, 1280, 720, limit, 1) == hd, "Preferred preview");
        check(CameraSizes.choose(common, 640, 480, limit, 41) == vga, "Preferred sample");
        check(CameraSizes.choose(common, 1280, 720, 800 * 480, 1) == vga, "Small display");
        check(CameraSizes.choose(new Size[]{hd, wide}, 640, 480, limit, 41) == wide,
                "Missing VGA");
        check(CameraSizes.choose(new Size[]{fullHd, hd}, 640, 480, 800 * 480, 41) == hd,
                "Smallest available fallback");
        check(CameraSizes.choose(new Size[]{tiny, small}, 64, 40, limit, 41) == small,
                "Room for maximum rectangle");
        check(CameraSizes.choose(new Size[]{tiny}, 640, 480, limit, 41) == null, "Too small");
        check(CameraSizes.choose(null, 640, 480, limit, 41) == null, "Missing format");
        check(CameraSizes.choose(new Size[0], 1280, 720, limit, 1) == null, "Empty sizes");
        Size larger = new Size(640, 600);
        check(CameraSizes.choose(new Size[]{larger, wide}, 640, 480, limit, 41) == wide,
                "Prefer lower bandwidth on equal distance");
        System.out.println("Camera size tests passed.");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
