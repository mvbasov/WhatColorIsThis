package net.basov.whatcoloristhis;

import android.graphics.Matrix;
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
        checkSample(hd, vga, 4000, 3000, 1080, 1920, 90, 3f);
        checkSample(hd, vga, 4000, 3000, 1080, 2400, 90, 3.75f);
        checkSample(hd, vga, 4000, 2250, 1920, 1080, 0, 2.25f);
        checkSample(vga, hd, 4000, 3000, 640, 480, 180, 0.5f);
        checkSample(hd, wide, 4000, 3000, 720, 1280, -90, 2f);
        for (Size size : new Size[]{hd, vga}) {
            for (int sensor = 0; sensor < 360; sensor += 90) {
                for (int rotation = 0; rotation < 4; rotation++) {
                    checkPreview(size, sensor, rotation, 1080, 1920);
                    checkPreview(size, sensor, rotation, 1920, 1080);
                    checkPreview(size, sensor, rotation, 701, 701);
                }
            }
        }
        System.out.println("Camera size and preview tests passed.");
    }

    private static void checkSample(Size preview, Size sample, int sw, int sh,
                                    int width, int height, int degrees, float expected) {
        float ratio = CameraSizes.streamScale(preview, sw, sh) / CameraSizes.streamScale(sample, sw, sh);
        float scale = CameraSizes.previewScale(preview, degrees, width, height);
        check(Math.abs(scale * ratio - expected) < 0.00001f, "Screen pixels per sample pixel");
    }

    private static void checkPreview(Size size, int sensor, int rotation, int width, int height) {
        float scale = CameraSizes.previewScale(size, sensor - 90 * rotation, width, height);
        Matrix m = CameraSizes.previewTransform(size, sensor, rotation, width, height, scale);
        check(m.cx == width / 2f && m.cy == height / 2f, "Preview center");
        check(m.degrees == -90 * rotation, "Display rotation");
        float x = width * m.sx;
        float y = height * m.sy;
        float shownWidth = rotation % 2 == 0 ? x : y;
        float shownHeight = rotation % 2 == 0 ? y : x;
        float aspect = (float) size.getWidth() / size.getHeight();
        if ((sensor + 90 * rotation) % 180 != 0) aspect = 1 / aspect;
        check(Math.abs(shownWidth / shownHeight - aspect) < 0.00001f, "Aspect ratio");
        check(shownWidth >= width - 0.001f && shownHeight >= height - 0.001f, "Fill view");
        check(Math.abs(shownWidth - width) < 0.001f || Math.abs(shownHeight - height) < 0.001f,
                "Minimum crop");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
