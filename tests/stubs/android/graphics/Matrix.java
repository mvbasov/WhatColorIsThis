package android.graphics;

// Record the transform requested by the app for the host-side preview tests.
public final class Matrix {
    public float sx, sy, cx, cy, degrees;

    public void setScale(float x, float y, float px, float py) {
        sx = x;
        sy = y;
        cx = px;
        cy = py;
        degrees = 0;
    }

    public boolean postRotate(float angle, float px, float py) {
        if (px != cx || py != cy) throw new AssertionError("Rotation pivot");
        degrees += angle;
        return true;
    }
}
