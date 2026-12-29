package dev.creeperdiversity;

import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

final class CactusGeneration {
    static void generate(ServerLevel level, LevelChunk chunk) {
        int denominator = switch (GenerationRates.forWorld(level)) {
            case EASY -> 8;
            case NORMAL -> 6;
            case HARD -> 4;
        };
        var biome = level.getBiomeManager().withDifferentSource(chunk);
        var random = new SplittableRandom(level.getSeed() ^ chunk.getPos().pack() ^ 0x4fc18bbdaa726e05L);
        var mimic = (MimicBlock) Variant.CACTUS.mimic();
        class Selection {
            int count;
            BlockPos top;
            Direction side;
        }
        var chosen = new Selection();
        // The section palette check skips sections with no cactus. Only read in this chunk.
        chunk.findBlocks(state -> state.is(Blocks.CACTUS), (pos, state) -> {
            if (!chunk.getBlockState(pos.below()).is(Blocks.CACTUS)) return;
            var crown = chunk.getBlockState(pos.above());
            if (!crown.isAir() && !crown.is(Blocks.CACTUS_FLOWER)) return;
            boolean tall = chunk.getBlockState(pos.below(2)).is(Blocks.CACTUS);
            var ground = pos.below(tall ? 3 : 2);
            if (!chunk.getBlockState(ground).is(BlockTags.SUPPORTS_CACTUS)
                    || !biome.getBiome(pos).is(Biomes.DESERT)) return;
            var roll = random.split();
            if (roll.nextInt(24) >= 24 / denominator) return;
            Direction exit = null;
            int open = 0;
            for (var side : Direction.Plane.HORIZONTAL) {
                var next = pos.relative(side);
                if (!chunk.getPos().contains(next.relative(side)) || !mimic.hasExit(chunk, pos, side)
                        || !MimicBlock.open(chunk, next, side)) continue;
                var floor = ground.relative(side);
                if (!chunk.getBlockState(floor).isFaceSturdy(chunk, floor, Direction.UP)
                        || (tall && !chunk.getBlockState(floor.above()).isAir())) continue;
                if (roll.nextInt(++open) == 0) exit = side;
            }
            if (exit != null && roll.nextInt(++chosen.count) == 0) {
                chosen.top = pos.immutable();
                chosen.side = exit;
            }
        });
        if (chosen.top == null) return;
        var state = mimic.defaultBlockState().setValue(MimicBlock.FACING, chosen.side);
        if (chunk.setBlockState(chosen.top, state, Block.UPDATE_SKIP_ON_PLACE) != null)
            chunk.getBlockTicks().schedule(level.createTick(chosen.top, mimic, MimicBlock.INTERVAL));
    }
}
