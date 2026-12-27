package dev.creeperdiversity.client;

// Both the generated block models and the entity skin use these light levels.
// Each digit selects a multiplier on the underlying stone, not a flat paint color.
final class Face {
    // The air face keeps only the solid core. The model generator reads this too.
    static final int AIR_MAX_TONE = 3;
    static final int[] LIGHT = {14, 38, 74, 119, 168, 212};
    static final String[] PIXELS = {
        "........",
        "........",
        ".21..23.",
        ".105.01.",
        "...12...",
        ".521014.",
        "..1000..",
        "..3..2.."
    };

    static int shade(int color, int x, int y) {
        char pixel = PIXELS[y].charAt(x);
        if (pixel == '.') return color;
        int light = LIGHT[pixel - '0'];
        int r = (color >> 16 & 255) * light / 255;
        int g = (color >> 8 & 255) * light / 255;
        int b = (color & 255) * light / 255;
        return 0xff000000 | r << 16 | g << 8 | b;
    }
}
