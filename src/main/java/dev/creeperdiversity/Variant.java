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
    POPLAR(Blocks.POPLAR_LOG, Blocks.STRIPPED_POPLAR_LOG);

    public final Block material;
    public final Block base;
    public final int range;
    public final String id;
    public final Block stripped;

    Variant(Block log, Block stripped) {
        this(log, log, 5, stripped);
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
