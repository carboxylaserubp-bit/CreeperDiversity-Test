package dev.creeperdiversity.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.GrassCrown;
import java.io.IOException;
import dev.creeperdiversity.Variant;
import java.util.HashMap;
import java.util.Map;
import java.util.Arrays;
import java.util.Set;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSources;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

public final class RockSkins implements ClientModInitializer {
    public static final RenderStateDataKey<String> ROCK = RenderStateDataKey.create();
    public static final RenderStateDataKey<String> CROWN = RenderStateDataKey.create();
    public static final RenderStateDataKey<Integer> GRASS_COLOR = RenderStateDataKey.create();
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private static final int MAX_CUSTOM_TINTS = 128;
    private static int customTints;
    private static final Set<String> CLASSIC = Set.of("stone", "granite", "andesite", "diorite");

    @Override
    public void onInitializeClient() {
        var tints = Arrays.stream(Face.LIGHT)
            .mapToObj(light -> BlockTintSources.constant(0xff000000 | light * 0x010101)).toList();
        var grass = new java.util.ArrayList<>(tints);
        grass.add(BlockTintSources.grass());
        BlockColorRegistry.register(java.util.List.of(BlockTintSources.constant(0xff000000)), CreeperDiversity.AIR_FACE);
        for (var mimic : CreeperDiversity.MIMICS.values()) {
            var colors = mimic.variant == Variant.GRASS ? grass : tints;
            if (mimic.variant.isObsidian()) {
                colors = Arrays.stream(obsidianPalette(mimic.variant))
                    .mapToObj(rgb -> BlockTintSources.constant(0xff000000 | rgb)).toList();
            }
            BlockColorRegistry.register(colors, mimic);
        }
        for (var leaf : CreeperDiversity.LEAVES.values()) {
            var colors = new java.util.ArrayList<>(tints);
            String name = leaf.variant.id;
            colors.add(switch (name) {
                case "oak_leaves", "acacia_leaves", "dark_oak_leaves", "jungle_leaves" -> BlockTintSources.foliage();
                default -> BlockTintSources.constant(0xff000000 | leafTint(name));
            });
            BlockColorRegistry.register(colors, leaf);
        }
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            for (var leaf : CreeperDiversity.LEAVES.values()) {
                registerFoliage(client.getTextureManager(), leaf.variant.id, false);
                registerFoliage(client.getTextureManager(), leaf.variant.id, true);
            }
            var face = CreeperDiversity.id("textures/entity/air.png");
            client.getTextureManager().registerAndLoad(face, new ReloadableTexture(face) {
                @Override
                public TextureContents loadContents(ResourceManager resources) {
                    return new TextureContents(airFace(), null);
                }
            });
            TEXTURES.put(Variant.AIR.id, face);
            var classic = client.getResourcePackRepository().getPack("programmer_art");
            for (var mimic : CreeperDiversity.MIMICS.values()) {
                boolean turf = mimic.variant == Variant.GRASS;
                Identifier source = blockTexture(turf ? "dirt" : mimic.variant == Variant.CACTUS ? "cactus_side" : mimic.variant.id);
                if (mimic.variant == Variant.CACTUS)
                    registerCrowned(client.getTextureManager(), source, "cactus/flower", "cactus_flower");
                if (mimic.variant.isLog()) {
                    registerCrowned(client.getTextureManager(), source, mimic.variant.id, mimic.variant.leaves());
                    if (mimic.variant == Variant.POPLAR) {
                        for (var color : new String[]{"yellow", "orange"}) {
                            String leaf = color + "_poplar_leaves";
                            registerCrowned(client.getTextureManager(), source, mimic.variant.id + "/" + leaf, leaf);
                        }
                    }
                    continue;
                }
                if (!turf) {
                    Identifier id = CreeperDiversity.id("textures/entity/" + mimic.variant.id + ".png");
                    register(client.getTextureManager(), mimic.variant, source, id, null, GrassCrown.DEFAULT_COLOR, classic);
                    TEXTURES.put(mimic.variant.id, id);
                    continue;
                }
                for (var crown : GrassCrown.values()) {
                    int grassColor = GrassCrown.DEFAULT_COLOR;
                    String key = key(crown, grassColor);
                    Identifier id = CreeperDiversity.id("textures/entity/" + key + ".png");
                    register(client.getTextureManager(), mimic.variant, source, id, crown, grassColor, classic);
                    TEXTURES.put(key, id);
                }
            }
        });
    }

    private static String key(GrassCrown crown, int grassColor) {
        if (crown == GrassCrown.SNOW) return Variant.GRASS.id + "/snow";
        int rgb = grassColor & 0xffffff;
        if (crown == GrassCrown.SHORT_GRASS && rgb == GrassCrown.DEFAULT_COLOR) return Variant.GRASS.id;
        return Variant.GRASS.id + "/" + crown.id + "/" + Integer.toHexString(rgb | 0x1000000).substring(1);
    }

    // Both sides of a single plane, in the spare area outside vanilla body UVs.
    static NativeImage airFace() {
        var skin = new NativeImage(64, 32, true);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            char pixel = Face.PIXELS[y].charAt(x);
            if (pixel == '.' || pixel - '0' > Face.AIR_MAX_TONE) continue;
            skin.setPixel(32 + x, y, 0xff000000);
            skin.setPixel(40 + x, y, 0xff000000);
        }
        return skin;
    }

    static int leafTint(String leaf) {
        return switch (leaf) {
            case "spruce_leaves" -> 0x619961;
            case "birch_leaves" -> 0x80a755;
            case "mangrove_leaves" -> 0x92bf49;
            case "cherry_leaves", "pale_oak_leaves", "azalea_leaves", "flowering_azalea_leaves", "red_poplar_leaves",
                 "orange_poplar_leaves", "yellow_poplar_leaves" -> 0xffffff;
            default -> 0x77ab2f;
        };
    }

    private static void registerFoliage(TextureManager manager, String name, boolean snowy) {
        var key = snowy ? name + "/snow" : name;
        var id = CreeperDiversity.id("textures/entity/" + key + ".png");
        var leaves = blockTexture(name);
        manager.registerAndLoad(id, new ReloadableTexture(leaves) {
            @Override
            public TextureContents loadContents(ResourceManager resources) throws IOException {
                var pattern = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png");
                try (var grain = TextureContents.load(resources, pattern);
                     var material = TextureContents.load(resources, leaves);
                     var cap = snowy ? TextureContents.load(resources, blockTexture("snow")) : null) {
                    return new TextureContents(foliage(material.image(), grain.image(),
                        snowy ? cap.image() : null, leafTint(name)), null);
                }
            }
        });
        TEXTURES.put(key, id);
    }

    // Leaves have cutouts. Fill those pixels with a darker canopy colour before
    // shading so the mob is solid and its face cannot disappear into holes.
    static NativeImage foliage(NativeImage material, NativeImage grain, NativeImage snow, int rgb) {
        int size = Math.min(128, Math.min(material.getWidth(), material.getHeight()));
        try (var tile = new NativeImage(size, size, false)) {
            int r = 0, g = 0, b = 0, n = 0;
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int c = framePixel(material, x, y, size);
                if ((c >>> 24) < 128) continue;
                r += c >> 16 & 255;
                g += c >> 8 & 255;
                b += c & 255;
                n++;
            }
            int shade = n == 0 ? 0xff688137 : tint(0xff000000 | (r/n << 16) | (g/n << 8) | b/n, rgb, .66);
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int c = framePixel(material, x, y, size);
                tile.setPixel(x, y, (c >>> 24) < 128 ? shade : tint(c | 0xff000000, rgb, 1));
            }
            // Snow lives only on the cap. Keep every leaf texel below the seam intact.
            return compose(tile, grain, null, snow, 0xffffff, 0xffffff, 1);
        }
    }

    private static void registerCrowned(TextureManager manager, Identifier bark, String key, String leaf) {
        var id = CreeperDiversity.id("textures/entity/" + key + ".png");
        manager.registerAndLoad(id, new ReloadableTexture(bark) {
            @Override
            public TextureContents loadContents(ResourceManager resources) throws IOException {
                var pattern = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png");
                try (var grain = TextureContents.load(resources, pattern);
                     var material = TextureContents.load(resources, bark);
                     var crown = TextureContents.load(resources, blockTexture(leaf))) {
                    return new TextureContents(compose(material.image(), grain.image(), null, crown.image(),
                        0xffffff, "cactus_flower".equals(leaf) ? 0xffffff : leafTint(leaf), 1), null);
                }
            }
        });
        TEXTURES.put(key, id);
    }

    private static void register(TextureManager manager, Variant variant, Identifier source, Identifier id,
                                 GrassCrown crown, int grassColor, Pack classic) {
        manager.registerAndLoad(id, new ReloadableTexture(source) {
            @Override
            public TextureContents loadContents(ResourceManager resources) throws IOException {
                if (crown != null) return grassContents(resources, crown, grassColor);
                var pattern = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png");
                try (var grain = TextureContents.load(resources, pattern);
                     var material = TextureContents.load(resources, source)) {
                    if (classic != null && CLASSIC.contains(variant.id)
                            && resources.getResourceOrThrow(source).sourcePackId().equals("vanilla")) {
                        var skin = classicSkin(classic, source, grain.image());
                        if (skin != null) return new TextureContents(skin, null);
                    }
                    var skin = compose(material.image(), grain.image(), null, null);
                    if (variant.isObsidian()) obsidianFace(skin, variant);
                    return new TextureContents(skin, null);
                }
            }
        });
    }

    private static int[] obsidianPalette(Variant variant) {
        return variant == Variant.OBSIDIAN ? Face.OBSIDIAN : Face.CRYING;
    }

    static void obsidianFace(NativeImage skin, Variant variant) {
        int scale = skin.getWidth() / 64;
        int[] palette = obsidianPalette(variant);
        // Keep the moving face slightly clearer than the dormant block.
        double gain = variant == Variant.OBSIDIAN ? 1.12 : 1;
        for (int y = 0; y < 8 * scale; y++) for (int x = 0; x < 8 * scale; x++) {
            char mark = Face.PIXELS[y / scale].charAt(x / scale);
            if (mark == '.') continue;
            int u = x + 8 * scale, v = y + 8 * scale;
            double grain = .88 + (skin.getPixel(u, v) & 31) / 200.0;
            skin.setPixel(u, v, tint(0xff000000 | palette[mark - '0'], 0xffffff, gain * grain));
        }
    }

    private static TextureContents grassContents(ResourceManager resources, GrassCrown crown, int grassColor)
            throws IOException {
        var pattern = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png");
        try (var grain = TextureContents.load(resources, pattern);
             var material = TextureContents.load(resources, blockTexture("dirt"));
             var lawn = crown == GrassCrown.SNOW ? null : TextureContents.load(resources, blockTexture("grass_block_top"));
             var tuft = TextureContents.load(resources, blockTexture(crown.id))) {
            if (crown == GrassCrown.SNOW) {
                return new TextureContents(compose(material.image(), grain.image(), tuft.image(), tuft.image(),
                    0xffffff, 0xffffff, 1), null);
            }
            return new TextureContents(compose(material.image(), grain.image(), lawn.image(), tuft.image(),
                grassColor, crown.color(grassColor), crown.gain), null);
        }
    }

    public static Identifier texture(String name) {
        return TEXTURES.get(name);
    }

    public static Identifier texture(String rock, String crown) {
        return texture(rock, crown, GrassCrown.DEFAULT_COLOR);
    }

    public static Identifier texture(String rock, String crown, int grassColor) {
        if (Variant.CACTUS.id.equals(rock) && "cactus_flower".equals(crown)) return TEXTURES.get("cactus/flower");
        if (rock != null && rock.endsWith("_leaves") && GrassCrown.SNOW.id.equals(crown))
            return TEXTURES.get(rock + "/snow");
        if (Variant.POPLAR.id.equals(rock)
                && ("orange_poplar_leaves".equals(crown) || "yellow_poplar_leaves".equals(crown)))
            return TEXTURES.get(rock + "/" + crown);
        if (!Variant.GRASS.id.equals(rock)) return TEXTURES.get(rock);
        var plant = GrassCrown.byId(crown);
        int rgb = grassColor & 0xffffff;
        String key = key(plant, rgb);
        var existing = TEXTURES.get(key);
        if (existing != null) return existing;
        // TextureManager also retains each dynamic texture across resource reloads.
        if (customTints >= MAX_CUSTOM_TINTS) return TEXTURES.get(key(plant, GrassCrown.DEFAULT_COLOR));
        customTints++;
        Identifier id = CreeperDiversity.id("textures/entity/" + key + ".png");
        TEXTURES.put(key, id);
        // Grass colour is continuous (and swamp adds local noise), so coloured
        // skins are registered lazily instead of keeping a fixed biome table.
        Minecraft.getInstance().getTextureManager().registerAndLoad(id, new ReloadableTexture(blockTexture("dirt")) {
            @Override
            public TextureContents loadContents(ResourceManager resources) throws IOException {
                return grassContents(resources, plant, rgb);
            }
        });
        return id;
    }

    // Read the optional bundled pack locally, without enabling it for the world.
    // Explicit resource-pack overrides always win.
    private static NativeImage classicSkin(Pack pack, Identifier source, NativeImage grain) {
        try (var layers = pack.open()) {
            var packs = layers.toList();
            try {
                for (var layer : packs) {
                    var resource = layer.getResource(PackType.CLIENT_RESOURCES, source);
                    if (resource == null) continue;
                    try (var input = resource.get(); var rock = NativeImage.read(input)) {
                        return compose(rock, grain, null, null);
                    }
                }
            } finally {
                packs.forEach(p -> p.close());
            }
        } catch (IOException | java.io.UncheckedIOException unavailable) {
            // Offline/minimal installs may omit the optional pack.
        }
        return null;
    }

    private static Identifier blockTexture(String name) {
        return Identifier.withDefaultNamespace("textures/block/" + name + ".png");
    }

    private static int framePixel(NativeImage image, int x, int y, int tile) {
        int edge = Math.min(image.getWidth(), image.getHeight());
        return image.getPixel(x * edge / tile, y * edge / tile);
    }

    // The cactus side leaves its outer columns clear for the spines. Extend the nearest
    // solid pixel of the row, or the opaque mob skin would show them as black seams.
    private static int solidPixel(NativeImage image, int x, int y, int tile) {
        int color = framePixel(image, x, y, tile);
        for (int step = 1; step < tile && (color >>> 24) < 128; step++) {
            if (x >= step) color = framePixel(image, x - step, y, tile);
            if ((color >>> 24) < 128 && x + step < tile) color = framePixel(image, x + step, y, tile);
        }
        return color;
    }

    private static int sample(NativeImage image, int x, int y, int width, int height) {
        return image.getPixel(x * image.getWidth() / width, y * image.getHeight() / height);
    }

    private static int tint(int color, int rgb, double gain) {
        int result = color & 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int channel = color >> shift & 255;
            int factor = rgb >> shift & 255;
            result |= Math.min(255, (int) Math.round(channel * factor / 255.0 * gain)) << shift;
        }
        return result;
    }

    // Preserve mineral hue and local details. Borrow luminance from the active
    // creeper texture, skipping its facial features and unused transparent UVs.
    static NativeImage compose(NativeImage material, NativeImage grain, NativeImage lawn, NativeImage tuft) {
        return compose(material, grain, lawn, tuft, GrassCrown.DEFAULT_COLOR, GrassCrown.DEFAULT_COLOR, 1.05);
    }

    static NativeImage compose(NativeImage material, NativeImage grain, NativeImage lawn, NativeImage tuft,
                               int grassColor, int tuftTint, double tuftGain) {
        int size = Math.min(material.getWidth(), material.getHeight());
        int scale = Math.clamp(size / 16, 1, 8);
        int tile = 16 * scale;
        var skin = new NativeImage(64 * scale, 32 * scale, false);
        for (int y = 0; y < skin.getHeight(); y++) for (int x = 0; x < skin.getWidth(); x++) {
            int u = x / scale, v = y / scale;
            // The grass planes, snow cap and leaves share unused head UVs.
            if (tuft != null && v < 16 && u >= 32) {
                // Animated textures are vertical strips. Read the first square frame only.
                int blade = framePixel(tuft, x % tile, y, tile);
                skin.setPixel(x, y, tint(blade, tuftTint, tuftGain));
                continue;
            }
            boolean face = u >= 8 && u < 16 && v >= 8 && v < 16;
            boolean green = lawn != null && v < 16 && u < 32 &&
                (v < 8 ? u >= 8 && u < 16 : v == 8 || (v == 9 && (u * 7 % 11) < 4));
            var source = green ? lawn : material;
            int color = solidPixel(source, x % tile, y % tile, tile);
            // Use the back of the head under the custom six-tone face.
            int ref = sample(grain, face ? x + tile : x, y, skin.getWidth(), skin.getHeight());
            double light = ((ref >> 16 & 255) * .25 + (ref >> 8 & 255) * .6 + (ref & 255) * .15);
            double gain = (ref >>> 24) < 128 ? 1 : Math.clamp(1 + (light - 129) / 172, .61, 1.48);
            color = tint(color | 0xff000000, green ? grassColor : 0xffffff, gain);
            if (face) color = Face.shade(color, u - 8, v - 8);
            skin.setPixel(x, y, color);
        }
        return skin;
    }
}
