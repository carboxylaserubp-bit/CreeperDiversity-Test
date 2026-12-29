package dev.creeperdiversity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** One definition shared by registration, ambush rules and client skins. */
public enum Variant {
    STONE(Blocks.STONE), GRANITE(Blocks.GRANITE), ANDESITE(Blocks.ANDESITE),
    DIORITE(Blocks.DIORITE), SANDSTONE(Blocks.SANDSTONE), RED_SANDSTONE(Blocks.RED_SANDSTONE),
    CALCITE(Blocks.CALCITE), DEEPSLATE(Blocks.DEEPSLATE), TUFF(Blocks.TUFF),
    DRIPSTONE(Blocks.DRIPSTONE_BLOCK),
    GRASS(Blocks.GRASS_BLOCK, Blocks.DIRT, 5),
    OAK(Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG),
    SPRUCE(Blocks.SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_LOG),
    BIRCH(Blocks.BIRCH_LOG, Blocks.STRIPPED_BIRCH_LOG),
    JUNGLE(Blocks.JUNGLE_LOG, Blocks.STRIPPED_JUNGLE_LOG),
    ACACIA(Blocks.ACACIA_LOG, Blocks.STRIPPED_ACACIA_LOG),
    DARK_OAK(Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG),
    MANGROVE(Blocks.MANGROVE_LOG, Blocks.STRIPPED_MANGROVE_LOG),
    CHERRY(Blocks.CHERRY_LOG, Blocks.STRIPPED_CHERRY_LOG),
    PALE_OAK(Blocks.PALE_OAK_LOG, Blocks.STRIPPED_PALE_OAK_LOG),
    POPLAR(Blocks.POPLAR_LOG, Blocks.STRIPPED_POPLAR_LOG),
    OAK_LEAVES(Blocks.OAK_LEAVES, Blocks.AIR, 4),
    SPRUCE_LEAVES(Blocks.SPRUCE_LEAVES, Blocks.AIR, 4),
    BIRCH_LEAVES(Blocks.BIRCH_LEAVES, Blocks.AIR, 4),
    JUNGLE_LEAVES(Blocks.JUNGLE_LEAVES, Blocks.AIR, 4),
    ACACIA_LEAVES(Blocks.ACACIA_LEAVES, Blocks.AIR, 4),
    DARK_OAK_LEAVES(Blocks.DARK_OAK_LEAVES, Blocks.AIR, 4),
    MANGROVE_LEAVES(Blocks.MANGROVE_LEAVES, Blocks.AIR, 4),
    CHERRY_LEAVES(Blocks.CHERRY_LEAVES, Blocks.AIR, 4),
    PALE_OAK_LEAVES(Blocks.PALE_OAK_LEAVES, Blocks.AIR, 4),
    RED_POPLAR_LEAVES(Blocks.RED_POPLAR_LEAVES, Blocks.AIR, 4),
    ORANGE_POPLAR_LEAVES(Blocks.ORANGE_POPLAR_LEAVES, Blocks.AIR, 4),
    YELLOW_POPLAR_LEAVES(Blocks.YELLOW_POPLAR_LEAVES, Blocks.AIR, 4),
    AZALEA_LEAVES(Blocks.AZALEA_LEAVES, Blocks.AIR, 4),
    FLOWERING_AZALEA_LEAVES(Blocks.FLOWERING_AZALEA_LEAVES, Blocks.AIR, 4),
    PACKED_ICE(Blocks.PACKED_ICE, Blocks.PACKED_ICE, 5),
    AIR(Blocks.AIR, Blocks.AIR, 4),
    OBSIDIAN(Blocks.OBSIDIAN, Blocks.OBSIDIAN, 5),
    CRYING_OBSIDIAN(Blocks.CRYING_OBSIDIAN, Blocks.CRYING_OBSIDIAN, 5),
    CACTUS(Blocks.CACTUS, Blocks.CACTUS, 5);

    public final Block material;
    public final Block base;
    public final int range;
    public final String id;
    public final Block stripped;

    Variant(Block log, Block stripped) {
        this(log, log, 5, stripped);
    }

    public boolean isObsidian() { return this == OBSIDIAN || this == CRYING_OBSIDIAN; }

    public boolean isLeaf() { return material instanceof net.minecraft.world.level.block.LeavesBlock; }

    public Block mimic() {
        if (this == AIR) return CreeperDiversity.AIR_FACE;
        return isLeaf() ? CreeperDiversity.LEAVES.get(material) : CreeperDiversity.MIMICS.get(material);
    }

    public boolean isLog() { return stripped != null; }

    public String leaves() {
        return this == POPLAR ? "red_poplar_leaves" : id.replace("_log", "_leaves");
    }

    Variant(Block rock) {
        this(rock, rock, 6);
    }

    Variant(Block material, Block base, int range) {
        this(material, base, range, null);
    }

    Variant(Block material, Block base, int range, Block stripped) {
        this.stripped = stripped;
        this.material = material;
        this.base = base;
        this.range = range;
        this.id = BuiltInRegistries.BLOCK.getKey(material).getPath();
    }
}
