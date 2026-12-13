package net.basov.whatcoloristhis;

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
}
