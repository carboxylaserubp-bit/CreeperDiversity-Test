package dev.creeperdiversity.client;

// Both the generated block models and the entity skin use these light levels.
// Each digit selects a multiplier on the underlying stone, not a flat paint color.
final class Face {
    static final int[] LIGHT = {14, 38, 74, 119, 168, 212};
    static final String[] PIXELS = {
        ".....55.",
        "5105502.",
        ".0244115",
        ".543135.",
        ".421024.",
        ".2101125",
        "5104313.",
        ".354.54."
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
