package dev.creeperdiversity.client;

// Both the generated block models and the entity skin use these light levels.
// Each digit selects a multiplier or, on obsidian, a violet palette entry.
final class Face {
    // The air face keeps only the solid core. The model generator reads this too.
    static final int AIR_MAX_TONE = 3;
    static final int[] LIGHT = {14, 38, 74, 119, 168, 212};
    // The model generator reads these too. A second black layer would disappear.
    static final int[] OBSIDIAN = {0x63567d, 0x574a71, 0x473d5e, 0x3a3051, 0x30283f, 0x231c30};
    static final int[] CRYING = {0x8978ae, 0x79679d, 0x625582, 0x514270, 0x423757, 0x302742};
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
