package dev.creeperdiversity.client;

import com.mojang.blaze3d.platform.NativeImage;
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
        model("mimic");
        for (var block : CreeperDiversity.ROCKS.values()) {
            model(block.skin + "_creeper");
            String path = "/assets/minecraft/textures/block/" + block.skin + ".png";
            try (var input = AssetTest.class.getResourceAsStream(path);
                 var rock = NativeImage.read(input);
                 var skin = RockSkins.compose(rock)) {
                if (skin.getWidth() != 64 || skin.getHeight() != 32 ||
                    skin.getPixel(8, 8) != rock.getPixel(8, 8) ||
                    (skin.getPixel(9, 9) & 0xffffff) >= 0x202020) {
                    throw new AssertionError(path);
                }
            }
        }
        System.out.println("PASS block models and 10 skin layouts");
    }
}
