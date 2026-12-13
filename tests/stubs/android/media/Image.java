package android.media;

import java.nio.ByteBuffer;

// Minimal YUV image for desktop sampling tests.
public record Image(int width, int height, Plane... planes) {
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Plane[] getPlanes() { return planes; }

    public record Plane(ByteBuffer buffer, int rowStride, int pixelStride) {
        public ByteBuffer getBuffer() { return buffer; }
        public int getRowStride() { return rowStride; }
        public int getPixelStride() { return pixelStride; }
    }
}
