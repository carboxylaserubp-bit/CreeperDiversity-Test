package dev.creeperdiversity;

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
        if (random.nextInt(100) >= (nether ? 35 : 30)) return;
        if (box.getXSpan() > 24 || box.getZSpan() > 24 || box.getYSpan() > 32) return;
        var frame = BoundingBox.encapsulatingPositions(template.filterBlocks(origin, settings, Blocks.OBSIDIAN)
            .stream().map(info -> info.pos()).toList());
        if (frame.isEmpty()) return;
        rubble(world, box, frame.get(), random);
    }

    // Add a detached fragment. Never replace a template block or fill a missing frame corner.
    static void rubble(ServerLevelAccessor world, BoundingBox box, BoundingBox frame, SplittableRandom random) {
        Site chosen = null;
        int seen = 0;
        for (var floor : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = world.getBlockState(floor);
            if (state.is(Blocks.NETHER_PORTAL) || state.getBlock() instanceof MimicBlock m && m.variant.isObsidian()) return;
            if (!state.is(Blocks.NETHERRACK)) continue;
            int x = floor.getX(), z = floor.getZ();
            if (frame.intersects(x - 1, z - 1, x + 1, z + 1)) continue;
            var base = floor.above();
            var top = base.above();
            if (!box.isInside(top) || !world.getBlockState(base).isAir()
                    || !world.getBlockState(top).isAir() || !world.getBlockState(top.above()).isAir()) continue;
            if (world instanceof WorldGenRegion region && !region.isWithinWriteZone(top)) continue;
            boolean clear = true;
            for (var d : Direction.Plane.HORIZONTAL) {
                var neighbor = base.relative(d);
                var next = world.getBlockState(neighbor);
                if (!next.getFluidState().isEmpty() || next.hasBlockEntity() || next.is(Blocks.OBSIDIAN)
                        || next.is(Blocks.CRYING_OBSIDIAN) || next.is(Blocks.NETHER_PORTAL)) clear = false;
            }
            if (!clear) continue;
            for (var side : Direction.Plane.HORIZONTAL) {
                if (path(world, top, side) && random.nextInt(++seen) == 0) chosen = new Site(top, side);
            }
        }
        if (chosen == null) return;
        var variant = random.nextBoolean() ? Variant.CRYING_OBSIDIAN : Variant.OBSIDIAN;
        var base = chosen.top.below();
        var old = world.getBlockState(base);
        if (!old.isAir() || !world.getBlockState(chosen.top).isAir()) return;
        if (!world.setBlock(base, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS)) return;
        if (!place(world, chosen, variant)) world.setBlock(base, old, Block.UPDATE_CLIENTS);
    }

    public static void spike(ServerLevelAccessor world, EndSpike spike) {
        var level = world.getLevel();
        if (!level.dimension().equals(Level.END) || spike.getRadius() < 2 || spike.getRadius() > 5) return;
        // Vanilla has just rebuilt the entire column, including the old ambush.
        // Do not consume the RNG used for crystals, iron bars or other features.
        long cycle = world instanceof WorldGenRegion ? 0 : level.getGameTime();
        long key = new BlockPos(spike.getCenterX(), 0, spike.getCenterZ()).asLong();
        var random = new SplittableRandom(level.getSeed() ^ key ^ cycle ^ 0x26123c72a7b426a3L);
        if (random.nextInt(100) < 15) flank(world, spike, random);
    }

    static void flank(ServerLevelAccessor world, EndSpike spike, SplittableRandom random) {
        int r = spike.getRadius();
        int seen = 0;
        Site chosen = null;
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
                    if (path(world, top, side) && random.nextInt(++seen) == 0) chosen = new Site(top, side);
                }
            }
        }
        if (chosen != null) place(world, chosen, Variant.OBSIDIAN);
    }

    private static boolean path(ServerLevelAccessor world, BlockPos top, Direction side) {
        for (int step = 1; step <= 2; step++) {
            var p = top.relative(side, step);
            var floor = p.below(2);
            var support = world.getBlockState(floor);
            if (!world.getBlockState(p).isAir() || !world.getBlockState(p.below()).isAir()
                    || support.is(Blocks.MAGMA_BLOCK) || !support.getFluidState().isEmpty()
                    || !support.isFaceSturdy(world, floor, Direction.UP)) return false;
        }
        return true;
    }

    private static boolean place(ServerLevelAccessor world, Site site, Variant variant) {
        var block = variant.mimic();
        if (!world.setBlock(site.top, block.defaultBlockState().setValue(MimicBlock.FACING, site.side),
                Block.UPDATE_CLIENTS)) return false;
        if (world instanceof WorldGenRegion) world.scheduleTick(site.top, block, MimicBlock.INTERVAL);
        return true;
    }
}
