package dev.creeperdiversity.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.color.block.BlockColors;
import dev.creeperdiversity.CreeperDiversity;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.resources.model.cuboid.CuboidModel;

public final class AssetTest {
    static void model(String id) throws Exception {
        String file = "/assets/creeperdiversity/models/block/" + id + ".json";
        try (var input = AssetTest.class.getResourceAsStream(file);
             var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            CuboidModel.fromStream(reader);
        }
    }

    public static void run() throws Exception {
        new RockSkins().onInitializeClient();
        BlockColors.createDefault();
        model("mimic");
        var icons = new java.util.HashSet<Integer>();
        for (var block : CreeperDiversity.ROCKS.values()) {
            model(block.skin + "_creeper");
            String egg = "/assets/creeperdiversity/textures/item/" + block.skin + "_creeper_spawn_egg.png";
            try (var input = AssetTest.class.getResourceAsStream(egg);
                 var image = NativeImage.read(input)) {
                if (image.getWidth() != 16 || image.getHeight() != 16 || image.getPixel(0,0) != 0
                        || !icons.add(java.util.Arrays.hashCode(image.getPixels()))) throw new AssertionError(egg);
            }
            String path = "/assets/minecraft/textures/block/" + block.skin + ".png";
            try (var input = AssetTest.class.getResourceAsStream(path);
                 var rock = NativeImage.read(input);
                 var skin = RockSkins.compose(rock)) {
                if (skin.getWidth() != 64 || skin.getHeight() != 32 ||
                    skin.getPixel(8, 8) != rock.getPixel(8, 8) ||
                    skin.getPixel(10, 9) != rock.getPixel(10, 9) ||
                    (skin.getPixel(10, 11) & 0xffffff) >= 0x202020) {
                    throw new AssertionError(path);
                }
                for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
                    int base = rock.getPixel(x + 8, y + 8);
                    if (skin.getPixel(x + 8, y + 8) != Face.shade(base, x, y)) throw new AssertionError("face UV");
                }
            }
        }
        var tones = new java.util.HashSet<Integer>();
        try (var gray = new NativeImage(16, 16, true)) {
            gray.setPixel(0, 0, 0xff696969);
            gray.setPixel(1, 0, 0xff919191);
            try (var contrast = RockSkins.compose(gray, true)) {
                if ((contrast.getPixel(0, 0) & 255) != 85 || (contrast.getPixel(1, 0) & 255) != 165)
                    throw new AssertionError("classic stone contrast");
            }
        }
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) tones.add(Face.shade(-1, x, y));
        if (tones.size() != 7) throw new AssertionError("expected six tones and the original rock");
        System.out.println("PASS block models, 10 distinct egg icons and six-tone skins");
    }
}
