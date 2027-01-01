package dev.creeperdiversity.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.color.block.BlockColors;
import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.GrassCrown;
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

    private static void verifyIceAudio() throws Exception {
        var files = new java.util.HashSet<Integer>();
        String root = "/assets/creeperdiversity/";
        try (var manifest = AssetTest.class.getResourceAsStream(root + "sounds.json")) {
            var sounds = com.google.gson.JsonParser.parseString(new String(manifest.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (int i = 0; i < 5; i++) {
                var event = sounds.getAsJsonObject("entity.packed_ice_creeper.prime_" + i);
                var choices = event.getAsJsonArray("sounds");
                if (choices.size() != 1 || !choices.get(0).getAsString().equals("creeperdiversity:ice_" + i))
                    throw new AssertionError("wrong ice clip " + i);
                try (var handle = AssetTest.class.getResourceAsStream(root + "sounds/ice_" + i + ".ogg")) {
                    var data = handle.readAllBytes();
                    var header = new String(data, 0, 64, StandardCharsets.ISO_8859_1);
                    int offset = header.indexOf("vorbis");
                    if (!header.startsWith("OggS") || offset < 0 || data[offset + 10] != 1
                            || !files.add(java.util.Arrays.hashCode(data))) throw new AssertionError("expected distinct mono Vorbis " + i);
                }
            }
        }
        System.out.println("PASS five distinct mono Vorbis samples and sound event mappings");
    }

    private static void obsidianFaces() throws Exception {
        for (var variant : java.util.List.of(dev.creeperdiversity.Variant.OBSIDIAN,
                dev.creeperdiversity.Variant.CRYING_OBSIDIAN)) {
            var palette = variant == dev.creeperdiversity.Variant.OBSIDIAN ? Face.OBSIDIAN : Face.CRYING;
            String path = "/assets/creeperdiversity/items/" + variant.id + "_creeper.json";
            try (var in = AssetTest.class.getResourceAsStream(path)) {
                var tints = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("model").getAsJsonArray("tints");
                if (tints.size() != 6) throw new AssertionError("mineral tints");
                for (int i=0; i<6; i++) {
                    if (tints.get(i).getAsJsonObject().get("value").getAsInt() != (0xff000000 | palette[i])
                            || Face.OBSIDIAN[i] >= Face.CRYING[i]) throw new AssertionError("mineral palette " + i);
                }
            }
            for (int scale : new int[]{1, 2, 4}) {
                try (var skin = new NativeImage(64 * scale, 32 * scale, true)) {
                    RockSkins.obsidianFace(skin, variant);
                    var colors = new java.util.HashSet<Integer>();
                    for (int y=0; y<skin.getHeight(); y++) for (int x=0; x<skin.getWidth(); x++) {
                        int u = x / scale - 8, v = y / scale - 8;
                        boolean marked = u>=0 && v>=0 && u<8 && v<8 && Face.PIXELS[v].charAt(u) != '.';
                        int pixel = skin.getPixel(x,y);
                        if (marked != (pixel != 0)) throw new AssertionError("mineral mask");
                        if (marked) colors.add(pixel);
                    }
                    if (colors.size() != 6) throw new AssertionError("mineral skin tones");
                }
            }
        }
        System.out.println("PASS obsidian and crying palettes, item tints and scaled face masks");
    }

    public static void run() throws Exception {
        new RockSkins().onInitializeClient();
        BlockColors.createDefault();
        verifyIceAudio();
        obsidianFaces();
        model("mimic");
        model("grass_block_creeper_snow");
        var icons = new java.util.HashSet<Integer>();
        for (var variant : dev.creeperdiversity.Variant.values()) {
            model(variant.id + "_creeper");
            if (variant.isLog()) {
                model(variant.id + "_creeper_x");
                model(variant.id + "_creeper_z");
                try (var end = image("block/" + variant.id + "_top")) {
                    if (end.getWidth() != 16) throw new AssertionError(variant.id);
                }
            }
            String egg = "/assets/creeperdiversity/textures/item/" + variant.id + "_creeper_spawn_egg.png";
            try (var input = AssetTest.class.getResourceAsStream(egg);
                 var image = NativeImage.read(input)) {
                if (image.getWidth() != 16 || image.getHeight() != 16 || image.getPixel(0,0) != 0
                        || !icons.add(java.util.Arrays.hashCode(image.getPixels()))) throw new AssertionError(egg);
            }
            if (variant == dev.creeperdiversity.Variant.AIR) {
                try (var skin = RockSkins.airFace()) {
                    int[] rows = {0, 0, 0x66, 0x66, 0x18, 0x3c, 0x3c, 0x24};
                    for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) {
                        boolean ink = y < 8 && x >= 32 && x < 48 && (rows[y] & 1 << (x % 8)) != 0;
                        if (skin.getPixel(x, y) != (ink ? 0xff000000 : 0)) throw new AssertionError("air ink");
                    }
                }
                continue;
            }
            if (variant.isLeaf()) {
                try (var leaves = image("block/" + variant.id);
                     var pattern = image("entity/creeper/creeper");
                     var snow = image("block/snow");
                     var bare = RockSkins.foliage(leaves, pattern, null, RockSkins.leafTint(variant.id));
                     var cap = RockSkins.foliage(leaves, pattern, snow, RockSkins.leafTint(variant.id))) {
                    for (int y = 8; y < 16; y++) for (int x = 8; x < 16; x++)
                        if ((bare.getPixel(x,y) >>> 24) != 255) throw new AssertionError("leaf face hole");
                    for (int y = 0; y < 16; y++) for (int x = 0; x < 32; x++)
                        if (bare.getPixel(x,y) != cap.getPixel(x,y)) throw new AssertionError("snow leaked into leaves");
                    if (cap.getPixel(32,0) != snow.getPixel(0,0)) throw new AssertionError("snow texture");
                }
                continue;
            }
            boolean grass = variant == dev.creeperdiversity.Variant.GRASS;
            try (var source = image("block/" + (grass ? "dirt" : variant == dev.creeperdiversity.Variant.CACTUS ? "cactus_side" : variant.id));
                 var pattern = image("entity/creeper/creeper");
                 var lawn = grass ? image("block/grass_block_top") : null;
                 var tuft = grass ? image("block/short_grass") :
                     variant.isLog() ? image("block/" + variant.leaves()) : null;
                 var skin = RockSkins.compose(source, pattern, lawn, tuft)) {
                if (skin.getWidth() != 64 || skin.getHeight() != 32 ||
                    (skin.getPixel(10, 11) & 0xffffff) >= 0x202020) throw new AssertionError(variant.id);
                if (grass && (skin.getPixel(32,0) >>> 24) != 0) throw new AssertionError("tuft cutout");
            }
        }
        try (var source = image("block/cactus_side"); var pattern = image("entity/creeper/creeper");
             var flower = image("block/cactus_flower");
             var skin = RockSkins.compose(source, pattern, null, flower, 0xffffff, 0xffffff, 1)) {
            int pixels = 0;
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                int expected = flower.getPixel(x, y);
                int actual = skin.getPixel(32 + x, y);
                if ((actual >>> 24) != (expected >>> 24)) throw new AssertionError("cactus flower cutout");
                if ((expected >>> 24) != 0) {
                    if (actual != expected) throw new AssertionError("cactus flower tint");
                    pixels++;
                }
            }
            if (pixels == 0 || pixels == 256) throw new AssertionError("missing flower or transparency");
            // The side texture is clear between the spines. None of that may reach the opaque body.
            for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) {
                boolean face = x >= 8 && x < 16 && y >= 8 && y < 16;
                if (face || (y < 16 && x >= 32) || (pattern.getPixel(x, y) >>> 24) < 128) continue;
                if ((skin.getPixel(x, y) & 0xffffff) == 0) throw new AssertionError("cactus seam " + x + "," + y);
            }
        }
        var crowns = new java.util.HashSet<Integer>();
        for (var crown : GrassCrown.values()) {
            try (var source = image("block/dirt");
                 var pattern = image("entity/creeper/creeper");
                 var lawn = image("block/grass_block_top");
                 var leaf = image("block/" + crown.id);
                 var skin = RockSkins.compose(source, pattern, lawn, leaf, GrassCrown.DEFAULT_COLOR,
                     crown.color(GrassCrown.DEFAULT_COLOR), crown.gain)) {
                if (skin.getWidth() != 64 || skin.getHeight() != 32) throw new AssertionError(crown.id);
                boolean pixels = false;
                for (int y = 0; y < 16; y++) for (int x = 32; x < 48; x++) {
                    int actual = skin.getPixel(x, y);
                    pixels |= (actual >>> 24) != 0;
                    if (!crown.followsGrassColor && (leaf.getPixel(x - 32, y) >>> 24) != 0
                            && actual != leaf.getPixel(x - 32, y)) throw new AssertionError("coloured crown " + crown.id);
                }
                if (!pixels || !crowns.add(java.util.Arrays.hashCode(skin.getPixels())))
                    throw new AssertionError("crown pixels " + crown.id);
            }
        }
        if (crowns.size() != GrassCrown.values().length || GrassCrown.byId(null) != GrassCrown.SHORT_GRASS
                || GrassCrown.byId("not_a_plant") != GrassCrown.SHORT_GRASS) throw new AssertionError("crown registry");
        try (var source = image("block/dirt"); var pattern = image("entity/creeper/creeper");
             var lawn = image("block/grass_block_top"); var grass = image("block/short_grass");
             var dry = RockSkins.compose(source, pattern, lawn, grass, 0xbfb755, 0xbfb755, 1.05);
             var lush = RockSkins.compose(source, pattern, lawn, grass, 0x59c93c, 0x59c93c, 1.05)) {
            if (java.util.Arrays.equals(dry.getPixels(), lush.getPixels()) || GrassCrown.SHORT_GRASS.color(0xbfb755) != 0xbfb755
                    || GrassCrown.PINK_TULIP.color(0xbfb755) != 0xffffff) throw new AssertionError("biome grass tint");
        }
        try (var gray = new NativeImage(16, 16, true); var pattern = new NativeImage(64, 32, true);
             var still = new NativeImage(16, 16, true); var animated = new NativeImage(16, 64, true)) {
            for (int y = 0; y < 64; y++) for (int x = 0; x < 16; x++) {
                int color = 0xff000000 | x * 16 << 16 | y * 4 << 8;
                animated.setPixel(x, y, color);
                if (y < 16) still.setPixel(x, y, color);
            }
            try (var expected = RockSkins.compose(gray, pattern, null, still);
                 var actual = RockSkins.compose(gray, pattern, null, animated)) {
                if (!java.util.Arrays.equals(expected.getPixels(), actual.getPixels()))
                    throw new AssertionError("animated crown must use its first frame");
            }
            try (var expected = RockSkins.foliage(still, pattern, null, 0xffffff);
                 var actual = RockSkins.foliage(animated, pattern, null, 0xffffff)) {
                if (!java.util.Arrays.equals(expected.getPixels(), actual.getPixels()))
                    throw new AssertionError("animated foliage must use its first frame");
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
        var data = (net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState) state;
        for (var style : new String[]{"grass_block", "snow", "oak_log", "stone", "poplar_log", "snow", "leaf_snow", "oak_leaves", "cactus_flower", "cactus", "", "grass_block"}) {
            boolean snow = style.equals("snow") || style.equals("leaf_snow");
            boolean flower = style.equals("cactus_flower");
            var id = flower ? "cactus" : style.equals("leaf_snow") ? "oak_leaves" : snow ? "grass_block" : style;
            data.setData(RockSkins.ROCK, id);
            data.setData(RockSkins.CROWN, snow ? "snow" : flower ? "cactus_flower" : "");
            model.setupAnim(state);
            if (model.root().getChild("head").getChild("cd_leaves").visible != id.endsWith("_log"))
                throw new AssertionError("leaf visibility");
            if (model.root().getChild("head").getChild("cd_snow").visible != snow)
                throw new AssertionError("snow visibility");
            if (model.root().getChild("head").getChild("cd_grass_0").visible != (flower || style.equals("grass_block")))
                throw new AssertionError("grass visibility");
            for (int i = 0; i < 2; i++)
                if (model.root().getChild("head").getChild("cd_grass_" + i).yScale != (flower ? .76f : .58f))
                    throw new AssertionError("flower height or leaked scale: " + style);
        }
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) tones.add(Face.shade(-1, x, y));
        if (tones.size() != 7) throw new AssertionError("expected six tones and the original rock");
        System.out.println("PASS block models, 40 distinct egg icons, six-tone skins and " + crowns.size() + " grass crowns");
    }
}
