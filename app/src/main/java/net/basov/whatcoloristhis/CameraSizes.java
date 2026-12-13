package net.basov.whatcoloristhis;

import android.graphics.Matrix;
import android.util.Size;

final class CameraSizes {
    private CameraSizes() {}

    static Size choose(Size[] sizes, int targetWidth, int targetHeight, int maxPixels, int minSide) {
        if (sizes == null) return null;
        Size best = null;
        int bestDistance = Integer.MAX_VALUE;
        int bestPixels = Integer.MAX_VALUE;
        for (Size size : sizes) {
            int width = size.getWidth();
            int height = size.getHeight();
            if (width < minSide || height < minSide) continue;
            int pixels = width * height;
            // Prefer preview-sized streams. If none fit, use the smallest available output.
            int distance = pixels > maxPixels ? Integer.MAX_VALUE
                    : Math.abs(width - targetWidth) + Math.abs(height - targetHeight);
            if (distance < bestDistance || (distance == bestDistance && pixels < bestPixels)) {
                best = size;
                bestDistance = distance;
                bestPixels = pixels;
            }
        }
        return best;
    }

    static Matrix previewTransform(Size size, int sensorDegrees, int rotation, int width, int height) {
        // TextureView already rotates the buffer for the sensor, then stretches it to the view.
        boolean swap = sensorDegrees % 180 != 0;
        float w = swap ? size.getHeight() : size.getWidth();
        float h = swap ? size.getWidth() : size.getHeight();
        boolean sideways = rotation % 2 != 0;
        float scale = Math.max(width / (sideways ? h : w), height / (sideways ? w : h));
        float cx = width / 2f;
        float cy = height / 2f;
        Matrix matrix = new Matrix();
        matrix.setScale(scale * w / width, scale * h / height, cx, cy);
        matrix.postRotate(-90f * rotation, cx, cy);
        return matrix;
    }
}
