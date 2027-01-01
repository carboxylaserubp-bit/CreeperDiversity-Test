package dev.creeperdiversity;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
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
    public static final Map<Block, MimicBlock> MIMICS = new LinkedHashMap<>();
    public static final Map<Block, LeafMimicBlock> LEAVES = new LinkedHashMap<>();
    // Kept out of MIMICS: world generation must never select ordinary air.
    public static MimicBlock AIR_FACE;
    static final Map<Block, SpawnEggItem> EGGS = new LinkedHashMap<>();
    static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("variants"));
    // Keep the 0.2.x attachment key for saved entities and eggs.
    public static final AttachmentType<String> SKIN = AttachmentRegistry.create(id("rock"), builder -> builder
        .persistent(Codec.STRING)
        .syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));
    public static final AttachmentType<String> CROWN = AttachmentRegistry.create(id("crown"), builder -> builder
        .persistent(Codec.STRING)
        .syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));
    public static final AttachmentType<Integer> GRASS_COLOR = AttachmentRegistry.create(id("grass_color"), builder -> builder
        .persistent(Codec.INT)
        .syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        IceSounds.register();
        var fire = net.fabricmc.fabric.api.registry.FlammableBlockRegistry.getDefaultInstance();
        for (var variant : Variant.values()) {
            Block rock = variant.material;
            String name = variant.id;
            var key = ResourceKey.create(Registries.BLOCK, id(name + "_creeper"));
            var properties = BlockBehaviour.Properties.ofFullCopy(rock)
                .overrideLootTable(rock.getLootTable()).setId(key);
            if (variant == Variant.CRYING_OBSIDIAN) properties.lightLevel(state -> 10);
            Block block;
            if (variant == Variant.AIR) {
                AIR_FACE = new AirMimicBlock(BlockBehaviour.Properties.of().setId(key).noCollision()
                    .noOcclusion().instabreak().noLootTable().noTerrainParticles());
                block = AIR_FACE;
            } else if (variant.isLeaf()) {
                var leaf = new LeafMimicBlock(properties, variant);
                LEAVES.put(rock, leaf);
                block = leaf;
            } else {
                MimicBlock mimic = variant == Variant.CACTUS ? new CactusMimicBlock(properties)
                    : variant.isLog() ? new LogMimicBlock(properties, variant)
                    : variant == Variant.GRASS ? new GrassMimicBlock(properties)
                    : variant == Variant.PACKED_ICE ? new MimicBlock(properties, variant)
                    : new WarnedMimicBlock(properties, variant);
                MIMICS.put(rock, mimic);
                block = mimic;
            }
            Registry.register(BuiltInRegistries.BLOCK, key, block);
            if (variant.isLog()) fire.add(block, 5, 5);
            if (variant.isLeaf()) fire.add(block, 30, 60);
            var itemKey = ResourceKey.create(Registries.ITEM, id(name + "_creeper"));
            Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
            var eggKey = ResourceKey.create(Registries.ITEM, id(name + "_creeper_spawn_egg"));
            // Use the same persisted Fabric attachment as a woken creeper, including
            // when vanilla transfers the egg's entity data into a spawner.
            var attachments = new CompoundTag();
            attachments.putString(id("rock").toString(), name);
            // Eggs have no biome to sample. They carry the original grass tuft;
            // wild mimics choose their crown at the place where they wake.
            if (variant == Variant.GRASS) {
                attachments.putString(id("crown").toString(), GrassCrown.SHORT_GRASS.id);
                attachments.putInt(id("grass_color").toString(), GrassCrown.DEFAULT_COLOR);
            }
            var data = new CompoundTag();
            data.put("fabric:attachments", attachments);
            var egg = new SpawnEggItem(new Item.Properties().setId(eggKey).spawnEgg(EntityTypes.CREEPER)
                .component(DataComponents.ENTITY_DATA, TypedEntityData.of(EntityTypes.CREEPER, data)));
            EGGS.put(rock, Registry.register(BuiltInRegistries.ITEM, eggKey, egg));
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.creeperdiversity.variants"))
            .icon(() -> new ItemStack(EGGS.get(Blocks.STONE))).build());
        CreativeModeTabEvents.modifyOutputEvent(TAB).register(output -> {
            MIMICS.values().forEach(output::accept);
            LEAVES.values().forEach(output::accept);
            output.accept(AIR_FACE);
            EGGS.values().forEach(output::accept);
        });
        ServerChunkEvents.CHUNK_LOAD.register(CreeperDiversity::generate);
        UseBlockCallback.EVENT.register(LogMimicBlock::stripWhileSneaking);
    }

    static void generate(net.minecraft.server.level.ServerLevel level,
                         net.minecraft.world.level.chunk.LevelChunk chunk, boolean generated) {
        if (!generated || !level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return;
        if (!chunk.getAllReferences().isEmpty() || chunk.getAllStarts().values().stream().anyMatch(s -> s.isValid())) return;
        RockGeneration.generate(level, chunk);
        GrassGeneration.generate(level, chunk);
        IceGeneration.generate(level, chunk);
        CactusGeneration.generate(level, chunk);
    }
}
