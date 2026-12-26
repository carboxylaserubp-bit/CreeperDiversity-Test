package dev.creeperdiversity.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.creeperdiversity.CreeperDiversity;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.world.level.block.Block;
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

    @Override
    public void onInitializeClient() {
        var tints = Arrays.stream(Face.LIGHT)
            .mapToObj(light -> BlockTintSources.constant(0xff000000 | light * 0x010101)).toList();
        BlockColorRegistry.register(tints, CreeperDiversity.ROCKS.values().toArray(Block[]::new));
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            for (var mimic : CreeperDiversity.ROCKS.values()) {
                Identifier id = CreeperDiversity.id("textures/entity/" + mimic.skin + ".png");
                Identifier source = Identifier.withDefaultNamespace("textures/block/" + mimic.skin + ".png");
                client.getTextureManager().registerAndLoad(id, new ReloadableTexture(source) {
                    @Override
                    public TextureContents loadContents(ResourceManager resources) throws IOException {
                        try (var stone = TextureContents.load(resources, source)) {
                            return new TextureContents(compose(stone.image()), null);
                        }
                    }
                });
                TEXTURES.put(mimic.skin, id);
            }
        });
    }

    public static Identifier texture(String name) {
        return TEXTURES.get(name);
    }

    // Tile the active resource pack at the model's pixel density. Sample just
    // the first square for animated packs and bound the size for HD packs.
    static NativeImage compose(NativeImage rock) {
        int size = Math.min(rock.getWidth(), rock.getHeight());
        int scale = Math.clamp(size / 16, 1, 8);
        NativeImage skin = new NativeImage(64 * scale, 32 * scale, false);
        for (int y = 0; y < skin.getHeight(); y++) {
            for (int x = 0; x < skin.getWidth(); x++) {
                int color = rock.getPixel(x % (16 * scale) * size / (16 * scale),
                                          y % (16 * scale) * size / (16 * scale));
                int u = x / scale - 8, v = y / scale - 8;
                if (u >= 0 && u < 8 && v >= 0 && v < 8) {
                    color = Face.shade(color, u, v);
                }
                skin.setPixel(x, y, color | 0xff000000);
            }
        }
        return skin;
    }
}
