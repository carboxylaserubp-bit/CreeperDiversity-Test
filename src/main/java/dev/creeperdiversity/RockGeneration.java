package dev.creeperdiversity;

import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

final class RockGeneration {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private record Site(BlockPos top, BlockState state) {}

    static void generate(ServerLevel level, LevelChunk chunk) {
        var pos = chunk.getPos();
        var random = new SplittableRandom(level.getSeed() ^ pos.pack() ^ 0x3a5e8ca735b9d14bL);
        int ticket = random.nextInt(16);
        boolean tryCave = GenerationRates.forWorld(level).cave(ticket);
        boolean trySurface = ticket % 8 == 0;
        if (!tryCave && !trySurface) return;

        // Search from the air side of a wall. A walkable ledge gives the mob a
        // route out of the wall instead of a perch high above the player.
        var biomes = level.getBiomeManager().withDifferentSource(chunk);
        var feet = new BlockPos.MutableBlockPos();
        int caves = 0, surfaces = 0;
        Site cave = null, surface = null;
        int max = Math.min(chunk.getMaxY() - 1,
            chunk.getMinY() + 16 * (chunk.getHighestFilledSectionIndex() + 1) - 1);
        int first = random.nextInt(100);
        for (int i = 0; i < 48; i++) {
            // 37 is coprime to 100. Visit distinct columns without allocating a list.
            int column = (first + i * 37) % 100;
            int x = 3 + column % 10, z = 3 + column / 10;
            int roof = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            // Skip all solid runs in a single pass. Only inspect the bottom of air gaps.
            boolean wasAir = true;
            for (int y = chunk.getMinY(); y <= max; y++) {
                feet.set(pos.getBlockX(x), y, pos.getBlockZ(z));
                boolean air = chunk.getBlockState(feet).isAir();
                boolean floor = air && !wasAir;
                wasAir = air;
                if (!floor || !chunk.getBlockState(feet.above()).isAir()) continue;
                var ground = feet.below();
                if (!chunk.getBlockState(ground).isFaceSturdy(chunk, ground, Direction.UP)) continue;
                int offset = random.nextInt(4);
                for (int k = 0; k < 4; k++) {
                    var side = SIDES[(offset + k) % 4];
                    var base = feet.relative(side.getOpposite());
                    var mimic = CreeperDiversity.MIMICS.get(chunk.getBlockState(base).getBlock());
                    if (mimic == null || mimic.variant.isLog() || mimic.variant == Variant.GRASS ||
                            mimic.variant == Variant.PACKED_ICE || mimic.variant.isObsidian() || mimic.variant == Variant.CACTUS ||
                            chunk.getBlockState(base.above()).getBlock() != mimic.variant.material) continue;
                    if (!chunk.getBlockState(base.below()).isFaceSturdy(chunk, base.below(), Direction.UP)) continue;
                    // Eliminate sealed pockets and one-block-deep recesses.
                    if (!MimicBlock.open(chunk, feet.above(), side)) continue;
                    if (biomes.getBiome(base).is(Biomes.DEEP_DARK) ||
                            biomes.getBiome(base.above()).is(Biomes.DEEP_DARK) ||
                            biomes.getBiome(feet).is(Biomes.DEEP_DARK)) continue;
                    // Reservoir sampling avoids always choosing the deepest tunnel.
                    boolean covered = roof > y + 1;
                    if (random.nextInt(covered ? ++caves : ++surfaces) == 0) {
                        var site = new Site(base.above(), mimic.defaultBlockState().setValue(MimicBlock.FACING, side));
                        if (covered) cave = site;
                        else surface = site;
                    }
                    break;
                }
            }
        }
        // Never turn a skipped cave roll into an extra surface encounter.
        if (cave != null ? !tryCave : !trySurface) return;
        Site chosen = cave != null ? cave : random.nextInt(4) == 0 ? surface : null;
        if (chosen != null && chunk.setBlockState(chosen.top, chosen.state, Block.UPDATE_SKIP_ON_PLACE) != null) {
            chunk.getBlockTicks().schedule(level.createTick(chosen.top, chosen.state.getBlock(), MimicBlock.INTERVAL));
        }
    }
}
