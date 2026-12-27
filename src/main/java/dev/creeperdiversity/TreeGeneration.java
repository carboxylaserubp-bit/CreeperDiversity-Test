package dev.creeperdiversity;

import java.util.Set;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;

public final class TreeGeneration {
    public static final ScopedValue<ServerLevel> SAPLING = ScopedValue.newInstance();
    // Nonzero only in isolated A/B control builds produced by tools/tree-ab.ps1.
    static final int CONTROL_RATE = 0;
    static final int GROWN = 2000;
    private static final Set<ResourceKey<Biome>> OPEN = Set.of(
        Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS,
        Biomes.SNOWY_PLAINS, Biomes.MEADOW, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU,
        Biomes.WINDSWEPT_SAVANNA, Biomes.SPARSE_JUNGLE, Biomes.WOODED_BADLANDS, Biomes.SWAMP);
    private static final Set<ResourceKey<Biome>> MEDIUM = Set.of(
        Biomes.BIRCH_FOREST, Biomes.DAPPLED_FOREST, Biomes.CHERRY_GROVE, Biomes.TAIGA, Biomes.SNOWY_TAIGA,
        Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.GROVE, Biomes.WINDSWEPT_FOREST);

    static int denominator(ResourceKey<Biome> biome) {
        // Dense forests and unknown biomes keep the original conservative rate.
        if (OPEN.contains(biome)) return 100;
        if (MEDIUM.contains(biome)) return 150;
        return 200;
    }

    // Keep the same sites when thinning a 1/100 sample. Of 600 equally likely
    // tickets, select 6, 4 or 3. The three original 1/200 tickets always survive.
    static boolean accepts(int ticket, int denominator) {
        return switch (denominator) {
            case 100 -> ticket % 100 == 0;
            case 150 -> ticket % 200 == 0 || ticket == 100;
            case 200 -> ticket % 200 == 0;
            default -> throw new IllegalArgumentException("Unexpected tree rate " + denominator);
        };
    }

    public static void finish(WorldGenLevel world, BoundingBox box, Set<BlockPos> trunks, Set<BlockPos> leaves) {
        boolean wild = world instanceof WorldGenRegion;
        if (!wild && (!SAPLING.isBound() || SAPLING.get() != world)) return;
        var level = world.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD) || trunks.size() < 2) return;
        // Independent of feature RNG. Regrowing on the same plot gets a fresh roll.
        long seed = level.getSeed() ^ BlockPos.asLong(box.minX(), box.minY(), box.minZ())
            ^ 0xd5b9a3025ea8741cL ^ (wild ? 0 : level.getGameTime());
        var random = new SplittableRandom(seed);
        if (wild) {
            int ticket = random.nextInt(600);
            if (!accepts(ticket, 100)) return;
            // Only the rare candidate needs a biome lookup. Use the lowest trunk
            // position with stable tie-breaking, including trees across a border.
            var root = java.util.Collections.min(trunks);
            int rate = CONTROL_RATE != 0 ? CONTROL_RATE
                : denominator(world.getBiome(root).unwrapKey().orElse(Biomes.THE_VOID));
            if (!accepts(ticket, rate)) return;
        } else if (random.nextInt(GROWN) != 0) return;
        placeTree(world, trunks, leaves, random);
    }

    static boolean placeTree(WorldGenLevel world, Set<BlockPos> trunks, Set<BlockPos> leaves, SplittableRandom random) {
        // One roll and at most one replacement. If the first choice cannot fit, try the other.
        return random.nextBoolean()
            ? place(world, trunks, random) || canopy(world, leaves, random)
            : canopy(world, leaves, random) || place(world, trunks, random);
    }

    private static boolean canopy(WorldGenLevel world, Set<BlockPos> leaves, SplittableRandom random) {
        BlockPos chosen = null;
        BlockState disguise = null;
        int sites = 0;
        for (var pos : leaves.stream().sorted().toList()) {
            var state = world.getBlockState(pos);
            var mimic = CreeperDiversity.LEAVES.get(state.getBlock());
            if (mimic == null || state.getValue(LeafMimicBlock.PERSISTENT)
                    || state.getValue(LeafMimicBlock.WATERLOGGED) || state.getValue(LeafMimicBlock.DISTANCE) >= 7
                    || !world.getBlockState(pos.below()).isAir() || !world.ensureCanWrite(pos)
                    || LeafMimicBlock.landing(world, pos) == null || world.getBiome(pos).is(Biomes.DEEP_DARK)) continue;
            var chunk = world.getChunk(pos);
            if (!chunk.getAllReferences().isEmpty() || chunk.getAllStarts().values().stream().anyMatch(s -> s.isValid()))
                continue;
            if (random.nextInt(++sites) == 0) {
                chosen = pos;
                disguise = mimic.withPropertiesOf(state);
            }
        }
        if (chosen == null || !world.setBlock(chosen, disguise, Block.UPDATE_CLIENTS)) return false;
        if (world instanceof WorldGenRegion) world.scheduleTick(chosen, disguise.getBlock(), MimicBlock.INTERVAL);
        return true;
    }

    static boolean place(WorldGenLevel world, Set<BlockPos> trunks, SplittableRandom random) {
        BlockPos chosen = null;
        BlockState disguise = null;
        int sites = 0;
        for (var base : trunks.stream().sorted().toList()) {
            var top = base.above();
            if (!trunks.contains(top)) continue;
            var log = world.getBlockState(base);
            var mimic = CreeperDiversity.MIMICS.get(log.getBlock());
            if (mimic == null || !mimic.variant.isLog() || log.getValue(AXIS) != Direction.Axis.Y
                    || world.getBlockState(top) != log || !world.ensureCanWrite(top)) continue;
            var ground = base.below();
            if (trunks.contains(ground) && world.getBlockState(ground).is(log.getBlock())) continue;
            if (!world.getBlockState(ground).isFaceSturdy(world, ground, Direction.UP)
                    || world.getBiome(top).is(Biomes.DEEP_DARK)) continue;
            var chunk = world.getChunk(top);
            if (!chunk.getAllReferences().isEmpty() || chunk.getAllStarts().values().stream().anyMatch(s -> s.isValid()))
                continue;
            for (var face : Direction.Plane.HORIZONTAL) {
                var exit = ground.relative(face);
                if (!world.hasChunk(exit.getX() >> 4, exit.getZ() >> 4) || !MimicBlock.open(world, top, face)
                        || !world.getBlockState(exit).isFaceSturdy(world, exit, Direction.UP)) continue;
                if (random.nextInt(++sites) == 0) {
                    chosen = top;
                    disguise = mimic.defaultBlockState().setValue(MimicBlock.FACING, face);
                }
            }
        }
        if (chosen == null || !world.setBlock(chosen, disguise, Block.UPDATE_CLIENTS)) return false;
        // Protochunks skip Block.onPlace, so explicitly enqueue the first check.
        if (world instanceof WorldGenRegion) world.scheduleTick(chosen, disguise.getBlock(), MimicBlock.INTERVAL);
        return true;
    }
}
