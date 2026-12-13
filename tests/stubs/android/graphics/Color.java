package android.graphics;

// History exports opaque colors as #RRGGBB.
public final class Color {
    public static int red(int color) { return (color >>> 16) & 255; }
    public static int green(int color) { return (color >>> 8) & 255; }
    public static int blue(int color) { return color & 255; }

    public static int rgb(int r, int g, int b) {
        return 0xff000000 | (r << 16) | (g << 8) | b;
    }

    public static int parseColor(String text) {
        if (!text.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException(text);
        return 0xff000000 | Integer.parseInt(text.substring(1), 16);
    }
}
