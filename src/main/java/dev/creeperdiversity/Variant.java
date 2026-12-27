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
    GRASS(Blocks.GRASS_BLOCK, Blocks.DIRT, 5);

    public final Block material;
    public final Block base;
    public final int range;
    public final String id;

    Variant(Block rock) {
        this(rock, rock, 6);
    }

    Variant(Block material, Block base, int range) {
        this.material = material;
        this.base = base;
        this.range = range;
        this.id = BuiltInRegistries.BLOCK.getKey(material).getPath();
    }
}
