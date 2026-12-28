package dev.creeperdiversity;

import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

final class IceGeneration {
    static final int CHANCE_DENOMINATOR = 8;

    static boolean eligible(Holder<Biome> biome) {
        return biome.is(Biomes.FROZEN_PEAKS) || biome.is(Biomes.ICE_SPIKES)
            || biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN);
    }

    static void generate(ServerLevel level, LevelChunk chunk) {
        var pos = chunk.getPos();
        var random = new SplittableRandom(level.getSeed() ^ pos.pack() ^ 0x735c8c8fd12039b7L);
        if (random.nextInt(CHANCE_DENOMINATOR) >= GenerationRates.forWorld(level).iceTickets) return;
        var biomes = level.getBiomeManager().withDifferentSource(chunk);
        var ice = CreeperDiversity.MIMICS.get(Blocks.PACKED_ICE);
        BlockPos chosen = null;
        Direction facing = null;
        int sites = 0;
        // Walk the exposed ground beside the wall, not the roof of the iceberg.
        // A margin keeps the face, both exit cells and their supports in this chunk.
        for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
            int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (y < chunk.getMinY() || y > chunk.getMaxY() - 2) continue;
            var floor = new BlockPos(pos.getBlockX(x), y, pos.getBlockZ(z));
            var cover = chunk.getBlockState(floor);
            if (cover.is(Blocks.SNOW) && cover.getValue(SnowLayerBlock.LAYERS) == 1) floor = floor.below();
            if (!support(chunk, floor)) continue;
            for (var side : Direction.Plane.HORIZONTAL) {
                var base = floor.above().relative(side.getOpposite());
                var top = base.above();
                if (!chunk.getBlockState(base).is(Blocks.PACKED_ICE) || !chunk.getBlockState(top).is(Blocks.PACKED_ICE)
                        || !support(chunk, base.below()) || !support(chunk, floor.relative(side))
                        || !ice.hasExit(chunk, top, side) || !ice.hasExit(chunk, top.relative(side), side)
                        || !eligible(biomes.getBiome(top)) || !eligible(biomes.getBiome(base))) continue;
                if (random.nextInt(++sites) == 0) {
                    chosen = top;
                    facing = side;
                }
            }
        }
        if (chosen == null) return;
        var state = ice.defaultBlockState().setValue(MimicBlock.FACING, facing);
        if (chunk.setBlockState(chosen, state, Block.UPDATE_SKIP_ON_PLACE) != null)
            chunk.getBlockTicks().schedule(level.createTick(chosen, ice, MimicBlock.INTERVAL));
    }

    private static boolean support(LevelChunk chunk, BlockPos floor) {
        var state = chunk.getBlockState(floor);
        return state.getFluidState().isEmpty() && !state.is(Blocks.POWDER_SNOW)
            && !state.is(Blocks.MAGMA_BLOCK) && state.isFaceSturdy(chunk, floor, Direction.UP);
    }
}
