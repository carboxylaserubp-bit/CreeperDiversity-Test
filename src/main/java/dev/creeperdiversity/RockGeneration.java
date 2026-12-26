package dev.creeperdiversity;

import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

final class RockGeneration {
    static final int CHANCE_DENOMINATOR = 12;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    // This hook runs once for new full chunks. Never revisit player builds on chunk load.
    static void generate(ServerLevel level, LevelChunk chunk, boolean generated) {
        if (!generated || !level.dimension().equals(Level.OVERWORLD)) return;
        var pos = chunk.getPos();
        var random = new SplittableRandom(level.getSeed() ^ pos.pack() ^ 0x3a5e8ca735b9d14bL);
        if (random.nextInt(CHANCE_DENOMINATOR) != 0) return;
        // A structure can use the same sandstone or stone as the surrounding cliff.
        if (!chunk.getAllReferences().isEmpty() || !chunk.getAllStarts().isEmpty()) return;
        var biomes = level.getBiomeManager().withDifferentSource(chunk);
        var cursor = new BlockPos.MutableBlockPos();
        // Keep both the air checks and biome interpolation inside this chunk.
        int max = Math.min(chunk.getMaxY(), chunk.getMinY() + 16 * (chunk.getHighestFilledSectionIndex() + 1) - 1);
        int height = max - chunk.getMinY();
        if (height <= 0) return;
        for (int column = 0; column < 16; column++) {
            int x = pos.getBlockX(4 + random.nextInt(8));
            int z = pos.getBlockZ(4 + random.nextInt(8));
            int start = random.nextInt(height);
            for (int step = 0; step < height; step++) {
                cursor.set(x, chunk.getMinY() + 1 + (start + step) % height, z);
                var mimic = CreeperDiversity.ROCKS.get(chunk.getBlockState(cursor).getBlock());
                if (mimic == null || chunk.getBlockState(cursor.below()).getBlock() != mimic.rock) continue;
                int first = random.nextInt(4);
                for (int i = 0; i < 4; i++) {
                    Direction side = SIDES[(first + i) % 4];
                    if (!MimicBlock.open(chunk, cursor, side)) continue;
                    if (biomes.getBiome(cursor).is(Biomes.DEEP_DARK) ||
                        biomes.getBiome(cursor.below()).is(Biomes.DEEP_DARK)) break;
                    var top = cursor.immutable();
                    var state = mimic.defaultBlockState().setValue(MimicBlock.FACING, side);
                    // The two opaque states have the same shape. Do not request a loading
                    // chunk from the level or trigger neighbor updates during promotion.
                    if (chunk.setBlockState(top, state, Block.UPDATE_SKIP_ON_PLACE) != null) {
                        chunk.getBlockTicks().schedule(level.createTick(top, mimic, MimicBlock.INTERVAL));
                    }
                    return;
                }
            }
        }
    }
}
