package net.basov.whatcoloristhis;

import android.graphics.Color;
import android.media.Image;

import java.nio.ByteBuffer;

final class ColorSampler {
    private ColorSampler() {}

    static int sampleCenter(Image image, int half) {
        int cx = image.getWidth() / 2;
        int cy = image.getHeight() / 2;
        Image.Plane[] planes = image.getPlanes();
        Image.Plane yPlane = planes[0];
        Image.Plane uPlane = planes[1];
        Image.Plane vPlane = planes[2];

        ByteBuffer yBuf = yPlane.getBuffer();
        ByteBuffer uBuf = uPlane.getBuffer();
        ByteBuffer vBuf = vPlane.getBuffer();

        int yRowStride = yPlane.getRowStride();
        int yPixStride = yPlane.getPixelStride();
        int uRowStride = uPlane.getRowStride();
        int uPixStride = uPlane.getPixelStride();
        int vRowStride = vPlane.getRowStride();
        int vPixStride = vPlane.getPixelStride();

        int rSum = 0, gSum = 0, bSum = 0, count = 0;

        for (int py = cy - half; py <= cy + half; py++) {
            for (int px = cx - half; px <= cx + half; px++) {
                int yIdx = py * yRowStride + px * yPixStride;
                int uIdx = (py / 2) * uRowStride + (px / 2) * uPixStride;
                int vIdx = (py / 2) * vRowStride + (px / 2) * vPixStride;

                int y = yBuf.get(yIdx) & 0xFF;
                int u = (uBuf.get(uIdx) & 0xFF) - 128;
                int v = (vBuf.get(vIdx) & 0xFF) - 128;

                rSum += ColorUtils.clamp((int) (y + 1.370705f * v));
                gSum += ColorUtils.clamp((int) (y - 0.337633f * u - 0.698001f * v));
                bSum += ColorUtils.clamp((int) (y + 1.732446f * u));
                count++;
            }
        }

        return Color.rgb(rSum / count, gSum / count, bSum / count);
    }
}
