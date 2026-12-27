package dev.creeperdiversity.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.creeperdiversity.CreeperDiversity;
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
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

public final class RockSkins implements ClientModInitializer {
    public static final RenderStateDataKey<String> ROCK = RenderStateDataKey.create();
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private static final Set<String> CLASSIC = Set.of("stone", "granite", "andesite", "diorite");

    @Override
    public void onInitializeClient() {
        var tints = Arrays.stream(Face.LIGHT)
            .mapToObj(light -> BlockTintSources.constant(0xff000000 | light * 0x010101)).toList();
        var grass = new java.util.ArrayList<>(tints);
        grass.add(BlockTintSources.grass());
        for (var mimic : CreeperDiversity.MIMICS.values())
            BlockColorRegistry.register(mimic.variant == Variant.GRASS ? grass : tints, mimic);
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            var classic = client.getResourcePackRepository().getPack("programmer_art");
            for (var mimic : CreeperDiversity.MIMICS.values()) {
                Identifier id = CreeperDiversity.id("textures/entity/" + mimic.variant.id + ".png");
                boolean turf = mimic.variant == Variant.GRASS;
                Identifier source = blockTexture(turf ? "dirt" : mimic.variant.id);
                client.getTextureManager().registerAndLoad(id, new ReloadableTexture(source) {
                    @Override
                    public TextureContents loadContents(ResourceManager resources) throws IOException {
                        var pattern = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png");
                        try (var grain = TextureContents.load(resources, pattern);
                             var material = TextureContents.load(resources, source)) {
                            if (turf) {
                                try (var lawn = TextureContents.load(resources, blockTexture("grass_block_top"));
                                     var tuft = TextureContents.load(resources, blockTexture("short_grass"))) {
                                    return new TextureContents(compose(material.image(), grain.image(), lawn.image(), tuft.image()), null);
                                }
                            }
                            if (classic != null && CLASSIC.contains(mimic.variant.id)
                                    && resources.getResourceOrThrow(source).sourcePackId().equals("vanilla")) {
                                var skin = classicSkin(classic, source, grain.image());
                                if (skin != null) return new TextureContents(skin, null);
                            }
                            return new TextureContents(compose(material.image(), grain.image(), null, null), null);
                        }
                    }
                });
                TEXTURES.put(mimic.variant.id, id);
            }
        });
    }

    public static Identifier texture(String name) {
        return TEXTURES.get(name);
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
        int size = Math.min(material.getWidth(), material.getHeight());
        int scale = Math.clamp(size / 16, 1, 8);
        int tile = 16 * scale;
        var skin = new NativeImage(64 * scale, 32 * scale, false);
        for (int y = 0; y < skin.getHeight(); y++) for (int x = 0; x < skin.getWidth(); x++) {
            int u = x / scale, v = y / scale;
            // Two sides of the decorative crossed planes use spare head UVs.
            if (tuft != null && v < 16 && u >= 32) {
                int blade = sample(tuft, x % tile, y, tile, tile);
                skin.setPixel(x, y, tint(blade, 0x91bd59, 1.05));
                continue;
            }
            boolean face = u >= 8 && u < 16 && v >= 8 && v < 16;
            boolean green = lawn != null && v < 16 && u < 32 &&
                (v < 8 ? u >= 8 && u < 16 : v == 8 || (v == 9 && (u * 7 % 11) < 4));
            var source = green ? lawn : material;
            int edge = Math.min(source.getWidth(), source.getHeight());
            int color = source.getPixel(x % tile * edge / tile, y % tile * edge / tile);
            // Use the back of the head under the custom six-tone face.
            int ref = sample(grain, face ? x + tile : x, y, skin.getWidth(), skin.getHeight());
            double light = ((ref >> 16 & 255) * .25 + (ref >> 8 & 255) * .6 + (ref & 255) * .15);
            double gain = (ref >>> 24) < 128 ? 1 : Math.clamp(1 + (light - 129) / 172, .61, 1.48);
            color = tint(color | 0xff000000, green ? 0x91bd59 : 0xffffff, gain);
            if (face) color = Face.shade(color, u - 8, v - 8);
            skin.setPixel(x, y, color);
        }
        return skin;
    }
}
