package dev.creeperdiversity;

import java.util.ArrayList;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature.EndSpike;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalPiece;

public final class ObsidianGeneration {
    private record Site(BlockPos top, Direction side) {}

    // Run once in the same owning chunk as vanilla. Use the actual transformed template,
    // not the clipping box, which vanilla expands to include the whole structure.
    @SuppressWarnings("deprecation") // Only read the dimension key, never access live chunks.
    public static void portal(WorldGenRegion world, RuinedPortalPiece piece, ChunkPos chunk) {
        var dimension = world.getLevel().dimension();
        boolean nether = dimension.equals(Level.NETHER);
        if (!nether && !dimension.equals(Level.OVERWORLD)) return;
        var template = piece.template();
        var origin = piece.templatePosition();
        var settings = piece.placeSettings().copy().setBoundingBox(null);
        var box = template.getBoundingBox(settings, origin);
        if (!chunk.contains(box.getCenter()) || !world.getCenter().equals(chunk)) return;
        var random = new SplittableRandom(world.getSeed() ^ box.getCenter().asLong() ^ 0x6932cc5617e92bb1L);
        if (random.nextInt(100) >= (nether ? 90 : 80)) return;
        if (box.getXSpan() > 24 || box.getZSpan() > 24 || box.getYSpan() > 32) return;
        rubble(world, box, random);
    }

    // Prefer a real upright in the ruin. Only add a fragment if no upright has an exit.
    static void rubble(ServerLevelAccessor world, BoundingBox box, SplittableRandom random) {
        Site upright = null, fragment = null;
        int pairs = 0, gaps = 0;
        for (var p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = world.getBlockState(p);
            if (state.getBlock() instanceof MimicBlock m && m.variant.isObsidian()) return;
            if (world instanceof WorldGenRegion region && !region.isWithinWriteZone(p)) continue;
            if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN)) {
                var base = p.below();
                var lower = world.getBlockState(base);
                if (!box.isInside(base) || !(lower.is(Blocks.OBSIDIAN)
                        || (state.is(Blocks.CRYING_OBSIDIAN) && lower.is(Blocks.CRYING_OBSIDIAN)))) continue;
                if (!world.getBlockState(p.below(2)).isFaceSturdy(world, p.below(2), Direction.UP)) continue;
                for (var side : Direction.Plane.HORIZONTAL) {
                    if (!path(world, p, side)) continue;
                    int weight = approachWeight(world, box, p, side);
                    pairs += weight;
                    if (random.nextInt(pairs) < weight) upright = new Site(p.immutable(), side);
                }
            } else if (upright == null && state.is(Blocks.NETHERRACK)) {
                var top = p.above(2);
                if (!box.isInside(top) || !world.getBlockState(p.above()).isAir()
                        || !world.getBlockState(top).isAir() || !world.getBlockState(top.above()).isAir()) continue;
                for (var side : Direction.Plane.HORIZONTAL) {
                    if (!path(world, top, side)) continue;
                    int weight = approachWeight(world, box, top, side);
                    gaps += weight;
                    if (random.nextInt(gaps) < weight) fragment = new Site(top, side);
                }
            }
        }
        if (upright != null) {
            place(world, upright, world.getBlockState(upright.top).is(Blocks.CRYING_OBSIDIAN)
                ? Variant.CRYING_OBSIDIAN : Variant.OBSIDIAN);
        } else if (fragment != null) {
            var variant = random.nextBoolean() ? Variant.CRYING_OBSIDIAN : Variant.OBSIDIAN;
            var base = fragment.top.below();
            var old = world.getBlockState(base);
            if (!world.setBlock(base, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS)) return;
            if (!place(world, fragment, variant)) world.setBlock(base, old, Block.UPDATE_CLIENTS);
        }
    }

    // Favor loot beside the approach only if the player can back up a third step.
    static int approachWeight(ServerLevelAccessor world, BoundingBox box, BlockPos top, Direction side) {
        if (!clearStep(world, top.relative(side, 3))) return 2;
        for (int step = 1; step <= 3; step++) {
            for (var flank : new Direction[]{side.getClockWise(), side.getCounterClockWise()}) {
                var column = top.relative(side, step).relative(flank);
                for (int y = -1; y <= 1; y++) {
                    var at = column.above(y);
                    if (!box.isInside(at)) continue;
                    var state = world.getBlockState(at);
                    if (state.is(Blocks.CHEST) || state.is(Blocks.GOLD_BLOCK)) return 3;
                }
            }
        }
        return 2;
    }

    public static void spike(ServerLevelAccessor world, EndSpike spike) {
        var level = world.getLevel();
        if (!level.dimension().equals(Level.END) || spike.getRadius() < 2 || spike.getRadius() > 5) return;
        // Vanilla has just rebuilt the entire column, including the old ambush.
        // Do not consume the RNG used for crystals, iron bars or other features.
        long cycle = world instanceof WorldGenRegion ? 0 : level.getGameTime();
        long key = new BlockPos(spike.getCenterX(), 0, spike.getCenterZ()).asLong();
        var random = new SplittableRandom(level.getSeed() ^ key ^ cycle ^ 0x26123c72a7b426a3L);
        if (random.nextInt(100) < 70) flank(world, spike, random);
    }

    static void flank(ServerLevelAccessor world, EndSpike spike, SplittableRandom random) {
        int r = spike.getRadius();
        var candidates = new ArrayList<Site>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (dx * dx + dz * dz > r * r + 1) continue;
            for (int y = 46; y <= Math.min(72, spike.getHeight() - 8); y++) {
                var top = new BlockPos(spike.getCenterX() + dx, y, spike.getCenterZ() + dz);
                var state = world.getBlockState(top);
                if (state.getBlock() instanceof MimicBlock m && m.variant.isObsidian()) return;
                if (!state.is(Blocks.OBSIDIAN) || !world.getBlockState(top.below()).is(Blocks.OBSIDIAN)
                        || !world.getBlockState(top.below(2)).is(Blocks.OBSIDIAN)) continue;
                for (var side : Direction.Plane.HORIZONTAL) {
                    int x = dx + side.getStepX(), z = dz + side.getStepZ();
                    if (x * x + z * z <= r * r + 1 || !world.getBlockState(top.relative(side).below(2)).is(Blocks.END_STONE)) continue;
                    if (path(world, top, side)) candidates.add(new Site(top, side));
                }
            }
        }
        // Spread ambushes around the pillar. On narrow columns prefer the opposite side.
        int limit = r >= 4 ? 3 : 2;
        for (int i = 0; i < limit && !candidates.isEmpty(); i++) {
            var chosen = candidates.get(random.nextInt(candidates.size()));
            if (!place(world, chosen, Variant.OBSIDIAN)) return;
            candidates.removeIf(other -> {
                int dx = other.top.getX() - chosen.top.getX(), dz = other.top.getZ() - chosen.top.getZ();
                return other.side == chosen.side || dx * dx + dz * dz < 16;
            });
        }
    }

    private static boolean path(ServerLevelAccessor world, BlockPos top, Direction side) {
        return clearStep(world, top.relative(side)) && clearStep(world, top.relative(side, 2));
    }

    private static boolean clearStep(ServerLevelAccessor world, BlockPos p) {
        var floor = p.below(2);
        var support = world.getBlockState(floor);
        return world.getBlockState(p).isAir() && world.getBlockState(p.below()).isAir()
            && !support.is(Blocks.MAGMA_BLOCK) && support.getFluidState().isEmpty()
            && support.isFaceSturdy(world, floor, Direction.UP);
    }

    private static boolean place(ServerLevelAccessor world, Site site, Variant variant) {
        var block = variant.mimic();
        if (!world.setBlock(site.top, block.defaultBlockState().setValue(MimicBlock.FACING, site.side),
                Block.UPDATE_CLIENTS)) return false;
        if (world instanceof WorldGenRegion) world.scheduleTick(site.top, block, MimicBlock.INTERVAL);
        return true;
    }
}
