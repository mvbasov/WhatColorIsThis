package net.basov.whatcoloristhis;

import android.media.Image;

import java.nio.ByteBuffer;
import java.util.Arrays;

public final class ColorSamplerTest {
    public static void main(String[] args) {
        checkPoint();
        checkRectangles();
        checkInterleaved(false);
        checkInterleaved(true);
        System.out.println("Color sampling tests passed.");
    }

    private static void expect(Image image, int half, int expected) {
        int actual = ColorSampler.sampleCenter(image, half);
        if (actual != expected) {
            throw new AssertionError(String.format("Half-size %d: expected #%08X, got #%08X",
                    half, expected, actual));
        }
    }

    private static void checkPoint() {
        ByteBuffer y = ByteBuffer.allocate(12 * 6);
        ByteBuffer u = ByteBuffer.allocate(6 * 3);
        ByteBuffer v = ByteBuffer.allocate(6 * 3);
        Image image = new Image(8, 6, new Image.Plane(y, 12, 1),
                new Image.Plane(u, 6, 1), new Image.Plane(v, 6, 1));
        // Center (4, 3) shares chroma at (2, 1).
        y.put(40, (byte) 100);
        u.put(8, (byte) 160);
        v.put(8, (byte) 96);
        expect(image, 0, 0xff386f9b);
        u.put(8, (byte) 128);
        v.put(8, (byte) 128);
        y.put(40, (byte) 255);
        expect(image, 0, 0xffffffff);
        y.put(40, (byte) 0);
        expect(image, 0, 0xff000000);
    }

    private static void checkRectangles() {
        ByteBuffer y = ByteBuffer.allocate(64 * 48);
        ByteBuffer neutral = ByteBuffer.allocate(32 * 24);
        Arrays.fill(neutral.array(), (byte) 128);
        Image.Plane chroma = new Image.Plane(neutral, 32, 1);
        Image image = new Image(64, 48, new Image.Plane(y, 64, 1), chroma, chroma);
        for (int half = 2; half <= 20; half++) {
            Arrays.fill(y.array(), (byte) 0);
            for (int row = 24 - half; row <= 24 + half; row++) {
                Arrays.fill(y.array(), row * 64 + 32 - half, row * 64 + 33 + half, (byte) 200);
            }
            expect(image, half, 0xffc8c8c8);
            y.put(24 * 64 + 32, (byte) 0);
            int side = half * 2 + 1;
            int mean = 200 * (side * side - 1) / (side * side);
            expect(image, half, 0xff000000 | mean * 0x010101);
        }
    }

    private static void checkInterleaved(boolean vu) {
        ByteBuffer y = ByteBuffer.allocate(12 * 8);
        ByteBuffer uv = ByteBuffer.allocate(12 * 4);
        Arrays.fill(y.array(), (byte) 100);
        Arrays.fill(uv.array(), (byte) 128);
        ByteBuffer first = uv.slice();
        ByteBuffer second = uv.position(1).slice();
        ByteBuffer u = vu ? second : first;
        ByteBuffer v = vu ? first : second;
        u.put(28, (byte) 255);
        v.put(28, (byte) 0);
        Image image = new Image(8, 8, new Image.Plane(y, 12, 1),
                new Image.Plane(u, 12, 2), new Image.Plane(v, 12, 2));
        expect(image, 0, 0xff0092ff);
        // Four pixels use the clipped color (0, 146, 255), the other 21 are gray.
        expect(image, 2, 0xff546b7c);
    }
}
