package dev.creeperdiversity.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.color.block.BlockColors;
import dev.creeperdiversity.CreeperDiversity;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.resources.model.cuboid.CuboidModel;

public final class AssetTest {
    static NativeImage image(String path) throws Exception {
        try (var input = AssetTest.class.getResourceAsStream("/assets/minecraft/textures/" + path + ".png")) {
            return NativeImage.read(input);
        }
    }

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
        for (var block : CreeperDiversity.MIMICS.values()) {
            model(block.variant.id + "_creeper");
            String egg = "/assets/creeperdiversity/textures/item/" + block.variant.id + "_creeper_spawn_egg.png";
            try (var input = AssetTest.class.getResourceAsStream(egg);
                 var image = NativeImage.read(input)) {
                if (image.getWidth() != 16 || image.getHeight() != 16 || image.getPixel(0,0) != 0
                        || !icons.add(java.util.Arrays.hashCode(image.getPixels()))) throw new AssertionError(egg);
            }
            boolean grass = block.variant == dev.creeperdiversity.Variant.GRASS;
            try (var source = image("block/" + (grass ? "dirt" : block.variant.id));
                 var pattern = image("entity/creeper/creeper");
                 var lawn = grass ? image("block/grass_block_top") : null;
                 var tuft = grass ? image("block/short_grass") : null;
                 var skin = RockSkins.compose(source, pattern, lawn, tuft)) {
                if (skin.getWidth() != 64 || skin.getHeight() != 32 ||
                    (skin.getPixel(10, 11) & 0xffffff) >= 0x202020) throw new AssertionError(block.variant.id);
                if (grass && (skin.getPixel(32,0) >>> 24) != 0) throw new AssertionError("tuft cutout");
            }
        }
        var tones = new java.util.HashSet<Integer>();
        try (var gray = new NativeImage(16, 16, true); var pattern = new NativeImage(64, 32, true)) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) gray.setPixel(x, y, 0xff808080);
            pattern.setPixel(0, 0, 0xff555555);
            pattern.setPixel(1, 0, 0xffaaaaaa);
            try (var skin = RockSkins.compose(gray, pattern, null, null)) {
                if ((skin.getPixel(0, 0) & 255) >= 128 || (skin.getPixel(1, 0) & 255) <= 128)
                    throw new AssertionError("material luminance");
                for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++)
                    if (skin.getPixel(x + 8, y + 8) != Face.shade(0xff808080, x, y)) throw new AssertionError("face UV");
            }
        }
        var model = new net.minecraft.client.model.monster.creeper.CreeperModel(
            net.minecraft.client.model.monster.creeper.CreeperModel.createBodyLayer(
                net.minecraft.client.model.geom.builders.CubeDeformation.NONE).bakeRoot());
        var state = new net.minecraft.client.renderer.entity.state.CreeperRenderState();
        for (var id : new String[]{"grass_block", "stone", ""}) {
            ((net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState)state).setData(RockSkins.ROCK, id);
            model.setupAnim(state);
            if (model.root().getChild("head").getChild("cd_grass_0").visible != id.equals("grass_block"))
                throw new AssertionError("grass visibility");
        }
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) tones.add(Face.shade(-1, x, y));
        if (tones.size() != 7) throw new AssertionError("expected six tones and the original rock");
        System.out.println("PASS block models, 11 distinct egg icons and six-tone skins");
    }
}
