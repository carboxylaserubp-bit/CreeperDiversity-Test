package dev.creeperdiversity;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class CreeperDiversity implements ModInitializer {
    public static final String ID = "creeperdiversity";
    public static final Map<Block, MimicBlock> ROCKS = new LinkedHashMap<>();
    public static final AttachmentType<String> SKIN = AttachmentRegistry.create(id("rock"), builder -> builder
        .persistent(Codec.STRING)
        .syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        for (Block rock : new Block[]{Blocks.STONE, Blocks.GRANITE, Blocks.ANDESITE,
                Blocks.DIORITE, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.CALCITE,
                Blocks.DEEPSLATE, Blocks.TUFF, Blocks.DRIPSTONE_BLOCK}) {
            String name = BuiltInRegistries.BLOCK.getKey(rock).getPath();
            var key = ResourceKey.create(Registries.BLOCK, id(name + "_creeper"));
            var properties = BlockBehaviour.Properties.ofFullCopy(rock)
                .overrideLootTable(rock.getLootTable()).setId(key);
            var block = Registry.register(BuiltInRegistries.BLOCK, key, new MimicBlock(properties, rock, name));
            ROCKS.put(rock, block);
            var itemKey = ResourceKey.create(Registries.ITEM, id(name + "_creeper"));
            Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        }
        CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            Identifier.withDefaultNamespace("natural_blocks"))).register(output -> ROCKS.values().forEach(output::accept));
        ServerChunkEvents.CHUNK_LOAD.register(RockGeneration::generate);
    }
}
