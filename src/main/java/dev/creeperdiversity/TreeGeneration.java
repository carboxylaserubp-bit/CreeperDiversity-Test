package dev.creeperdiversity;

import java.util.Set;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBedBlock;
import net.minecraft.world.level.block.FlowerBlock;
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
        // Original denominators identify biome groups; GenerationRates applies difficulty.
        if (OPEN.contains(biome)) return 100;
        if (MEDIUM.contains(biome)) return 150;
        return 200;
    }

    // Shared by site selection and activation. Collision alone would also admit
    // cobwebs, fire and other hazards. The real floor must still be checked.
    static boolean passableGroundCover(BlockGetter world, BlockPos pos, BlockState state) {
        boolean cover = state.is(Blocks.LEAF_LITTER) || state.getBlock() instanceof FlowerBedBlock
            || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.SHORT_DRY_GRASS) || state.is(Blocks.FERN)
            || (state.getBlock() instanceof FlowerBlock && state.is(BlockTags.SMALL_FLOWERS)
                && !state.is(Blocks.WITHER_ROSE));
        return cover && state.getFluidState().isEmpty() && state.getCollisionShape(world, pos).isEmpty();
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
            if (ticket % 25 != 0) return;
            // Only the rare candidate needs a biome lookup. Use the lowest trunk
            // position with stable tie-breaking, including trees across a border.
            var root = java.util.Collections.min(trunks);
            int rate = CONTROL_RATE != 0 ? CONTROL_RATE
                : denominator(world.getBiome(root).unwrapKey().orElse(Biomes.THE_VOID));
            if (CONTROL_RATE != 0) {
                if (ticket % CONTROL_RATE != 0) return;
            } else if (!GenerationRates.forWorld(level).tree(ticket, rate)) return;
        } else if (random.nextInt(GROWN) != 0) return;
        placeTree(world, trunks, leaves, random);
    }

    static boolean placeTree(WorldGenLevel world, Set<BlockPos> trunks, Set<BlockPos> leaves, SplittableRandom random) {
        // One roll and at most one replacement. If the first choice cannot fit, try the other.
        return random.nextBoolean()
            ? place(world, trunks, random) || canopy(world, leaves, random)
            : canopy(world, leaves, random) || place(world, trunks, random);
    }

    // Prefer a clear approach while retaining the old one-block fallback on slopes.
    // Only read generated terrain. Never request a live chunk beyond the tree.
    static int approach(WorldGenLevel world, BlockPos feet, Direction side) {
        for (int step = 1; step <= 3; step++) {
            var p = feet.relative(side, step);
            if (!world.hasChunk(p.getX() >> 4, p.getZ() >> 4)) return step - 1;
            var state = world.getBlockState(p);
            if ((!state.isAir() && !passableGroundCover(world, p, state))
                    || !world.getBlockState(p.above()).isAir()) return step - 1;
            var floor = p.below();
            if (!world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP)) return step - 1;
        }
        return 3;
    }

    private static boolean canopy(WorldGenLevel world, Set<BlockPos> leaves, SplittableRandom random) {
        BlockPos chosen = null;
        BlockState disguise = null;
        int sites = 0, best = -1;
        for (var pos : leaves.stream().sorted().toList()) {
            var state = world.getBlockState(pos);
            var mimic = CreeperDiversity.LEAVES.get(state.getBlock());
            if (mimic == null || state.getValue(LeafMimicBlock.PERSISTENT)
                    || state.getValue(LeafMimicBlock.WATERLOGGED) || state.getValue(LeafMimicBlock.DISTANCE) >= 7
                    || !world.getBlockState(pos.below()).isAir() || !world.ensureCanWrite(pos)
                    || world.getBiome(pos).is(Biomes.DEEP_DARK)) continue;
            var feet = LeafMimicBlock.landing(world, pos);
            if (feet == null) continue;
            var chunk = world.getChunk(pos);
            if (!chunk.getAllReferences().isEmpty() || chunk.getAllStarts().values().stream().anyMatch(s -> s.isValid()))
                continue;
            int score = 0;
            if (world instanceof WorldGenRegion) {
                for (var side : Direction.Plane.HORIZONTAL) score += approach(world, feet, side);
            }
            if (score < best) continue;
            if (score > best) { best = score; sites = 0; }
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
        int sites = 0, best = -1;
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
                if (!world.hasChunk(exit.getX() >> 4, exit.getZ() >> 4) || !mimic.hasExit(world, top, face)
                        || !world.getBlockState(exit).isFaceSturdy(world, exit, Direction.UP)) continue;
                int score = world instanceof WorldGenRegion ? approach(world, base, face) : 0;
                if (score < best) continue;
                if (score > best) { best = score; sites = 0; }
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
