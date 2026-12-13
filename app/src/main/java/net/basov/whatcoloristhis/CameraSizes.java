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

    // Each stream fills its output by cropping the same sensor region about its center.
    static float streamScale(Size size, float sensorWidth, float sensorHeight) {
        return Math.max(size.getWidth() / sensorWidth, size.getHeight() / sensorHeight);
    }

    static float previewScale(Size size, int degrees, int width, int height) {
        boolean swap = degrees % 180 != 0;
        return Math.max((float) (swap ? height : width) / size.getWidth(),
                (float) (swap ? width : height) / size.getHeight());
    }

    static Matrix previewTransform(Size size, int sensorDegrees, int rotation, int width, int height,
                                   float scale) {
        // TextureView already rotates the buffer for the sensor, then stretches it to the view.
        boolean swap = sensorDegrees % 180 != 0;
        float w = swap ? size.getHeight() : size.getWidth();
        float h = swap ? size.getWidth() : size.getHeight();
        float cx = width / 2f;
        float cy = height / 2f;
        Matrix matrix = new Matrix();
        matrix.setScale(scale * w / width, scale * h / height, cx, cy);
        matrix.postRotate(-90f * rotation, cx, cy);
        return matrix;
    }
}
