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
        ByteBuffer yBuf = planes[0].getBuffer();
        ByteBuffer uBuf = planes[1].getBuffer();
        ByteBuffer vBuf = planes[2].getBuffer();
        // YUV_420_888 has a one-byte Y pixel stride and matching U/V strides.
        int yStride = planes[0].getRowStride();
        int uvStride = planes[1].getRowStride();
        int uvStep = planes[1].getPixelStride();
        int yStart = yBuf.position();
        int uStart = uBuf.position();
        int vStart = vBuf.position();

        int rSum = 0, gSum = 0, bSum = 0, count = 0;
        for (int py = cy - half; py <= cy + half; py++) {
            int yRow = yStart + py * yStride;
            int uvRow = (py / 2) * uvStride;
            for (int px = cx - half; px <= cx + half; px++) {
                int uv = uvRow + (px / 2) * uvStep;
                int y = yBuf.get(yRow + px) & 0xFF;
                int u = (uBuf.get(uStart + uv) & 0xFF) - 128;
                int v = (vBuf.get(vStart + uv) & 0xFF) - 128;

                rSum += ColorUtils.clamp((int) (y + 1.370705f * v));
                gSum += ColorUtils.clamp((int) (y - 0.337633f * u - 0.698001f * v));
                bSum += ColorUtils.clamp((int) (y + 1.732446f * u));
                count++;
            }
        }

        return Color.rgb(rSum / count, gSum / count, bSum / count);
    }
}
