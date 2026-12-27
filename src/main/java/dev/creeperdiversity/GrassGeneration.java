package dev.creeperdiversity;

import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Separate seed stream so adding surface encounters never rerolls a cave. */
final class GrassGeneration {
    static final int CHANCE_DENOMINATOR = 8;

    static void generate(ServerLevel level, LevelChunk chunk) {
        var pos = chunk.getPos();
        var random = new SplittableRandom(level.getSeed() ^ pos.pack() ^ 0x7da52b6ed86a7033L);
        if (random.nextInt(CHANCE_DENOMINATOR) != 0) return;
        var block = CreeperDiversity.MIMICS.get(Blocks.GRASS_BLOCK);
        var biomes = level.getBiomeManager().withDifferentSource(chunk);
        BlockPos chosen = null;
        Direction facing = null;
        int count = 0;
        for (int x = 2; x < 14; x++) for (int z = 2; z < 14; z++) {
            int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (y < chunk.getMinY() + 3) continue;
            var top = new BlockPos(pos.getBlockX(x), y, pos.getBlockZ(z));
            var surface = chunk.getBlockState(top);
            if (surface.is(Blocks.SHORT_GRASS) || surface.is(Blocks.SNOW)) top = top.below();
            if (!chunk.getBlockState(top).is(Blocks.GRASS_BLOCK)
                    || !chunk.getBlockState(top.below()).is(Blocks.DIRT)
                    || !chunk.getBlockState(top.below(2)).isFaceSturdy(chunk, top.below(2), Direction.UP)
                    || biomes.getBiome(top).is(Biomes.DEEP_DARK)
                    || biomes.getBiome(top.below()).is(Biomes.DEEP_DARK)) continue;
            for (var side : Direction.Plane.HORIZONTAL) {
                var front = top.relative(side);
                var floor = front.below(2);
                if (!block.hasExit(chunk, top, side) || !block.hasExit(chunk, front, side)
                        || !chunk.getBlockState(floor).isFaceSturdy(chunk, floor, Direction.UP)
                        || biomes.getBiome(front.below()).is(Biomes.DEEP_DARK)) continue;
                if (random.nextInt(++count) == 0) {
                    chosen = top;
                    facing = side;
                }
            }
        }
        if (chosen == null) return;
        var state = block.defaultBlockState().setValue(MimicBlock.FACING, facing)
            .setValue(SNOWY, chunk.getBlockState(chosen.above()).is(Blocks.SNOW));
        if (chunk.setBlockState(chosen, state, Block.UPDATE_SKIP_ON_PLACE) != null)
            chunk.getBlockTicks().schedule(level.createTick(chosen, block, MimicBlock.INTERVAL));
    }
}
