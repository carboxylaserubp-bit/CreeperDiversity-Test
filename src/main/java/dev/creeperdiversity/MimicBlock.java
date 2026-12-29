package dev.creeperdiversity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MimicBlock extends HorizontalDirectionalBlock {
    static final int INTERVAL = 5;
    public final Variant variant;

    MimicBlock(Properties properties, Variant variant) {
        super(properties);
        this.variant = variant;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical()) face = context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, face);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide()) level.scheduleTick(pos, this, INTERVAL);
    }

    static boolean open(BlockGetter world, BlockPos top, Direction side) {
        BlockPos front = top.relative(side);
        return world.getBlockState(front).isAir() && world.getBlockState(front.below()).isAir();
    }

    boolean hasExit(BlockGetter world, BlockPos top, Direction side) {
        if (variant == Variant.PACKED_ICE || variant == Variant.GRASS) {
            var front = top.relative(side);
            if (!world.getBlockState(front).isAir()) return false;
            var feet = world.getBlockState(front.below());
            return feet.isAir() || (feet.is(Blocks.SNOW)
                && feet.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) == 1);
        }
        if (variant.isObsidian()) {
            // A player may have built a working portal against the base since generation.
            for (Direction d : Direction.values()) {
                var neighbor = top.below().relative(d);
                if (world instanceof ServerLevel level && !level.isLoaded(neighbor)) return false;
                if (world.getBlockState(neighbor).is(Blocks.NETHER_PORTAL)) return false;
            }
        }
        return open(world, top, side);
    }

    // Grass camouflage is inert. In particular it cannot propagate via random ticks.
    @Override
    protected boolean isRandomlyTicking(BlockState state) { return false; }

    boolean triggers(GameType mode, double distanceSquared) {
        return (mode == GameType.SURVIVAL || mode == GameType.CREATIVE) && distanceSquared <= variant.range * variant.range;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos top, RandomSource random) {
        if (level.getDifficulty() != Difficulty.PEACEFUL && level.isSpawningMonsters()) {
            Direction face = state.getValue(FACING);
            Vec3 origin = Vec3.atCenterOf(top).relative(face, variant == Variant.AIR ? 0 : .501);
            for (var player : level.players()) {
                if (!player.isAlive() || !triggers(player.gameMode(),
                        player.distanceToSqr(top.getX() + .5, top.getY() + .5, top.getZ() + .5))) continue;
                // The player can have their back turned, but the rock must see the player.
                Vec3 eyes = player.getEyePosition();
                if (eyes.subtract(origin).dot(face.getUnitVec3()) <= 0
                        || !level.isLoaded(top.relative(face))) continue;
                var sight = new ClipContext(origin, eyes, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
                if (level.clip(sight).getType() != HitResult.Type.MISS) continue;
                if (awaken(state, level, top)) return;
                break;
            }
        }
        level.scheduleTick(top, this, INTERVAL);
    }

    boolean matchesBase(BlockState state, BlockState lower) {
        return lower.is(variant.base) || (variant == Variant.CRYING_OBSIDIAN && lower.is(Blocks.OBSIDIAN));
    }

    boolean awaken(BlockState state, ServerLevel level, BlockPos top) {
        Direction side = state.getValue(FACING);
        BlockPos base = top.below();
        BlockState lower = level.getBlockState(base);
        if (level.getBlockState(top) != state || !matchesBase(state, lower) ||
                !level.isLoaded(top.relative(side)) || !hasExit(level, top, side)) return false;
        var creeper = EntityTypes.CREEPER.create(level, EntitySpawnReason.TRIGGERED);
        if (creeper == null) return false;
        creeper.snapTo(base.getX() + .5, base.getY(), base.getZ() + .5, side.toYRot(), 0);
        creeper.setYHeadRot(side.toYRot());
        creeper.setYBodyRot(side.toYRot());
        ((AttachmentTarget) creeper).setAttached(CreeperDiversity.SKIN, variant.id);
        if (variant == Variant.GRASS) {
            var crown = level.getBlockState(top.above()).is(Blocks.SNOW)
                ? GrassCrown.SNOW : GrassCrown.pick(level, top, level.getRandom());
            ((AttachmentTarget) creeper).setAttached(CreeperDiversity.CROWN, crown.id);
            ((AttachmentTarget) creeper).setAttached(CreeperDiversity.GRASS_COLOR, GrassCrown.grassColor(level, top));
        } else if (variant == Variant.POPLAR) {
            ((AttachmentTarget) creeper).setAttached(CreeperDiversity.CROWN, LogMimicBlock.poplarLeaves(level, top));
        }

        // Insert first. A rejected entity must never consume either block. Recheck
        // after third-party spawn callbacks, before changing the world.
        if (!level.addFreshEntity(creeper)) return false;
        if (creeper.isRemoved() || level.getBlockState(top) != state || level.getBlockState(base) != lower
                || !hasExit(level, top, side)) {
            creeper.discard();
            return false;
        }
        if (variant == Variant.AIR) {
            // Leave the cell below completely untouched, including cave and void air.
            if (!level.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState())) {
                creeper.discard();
                return false;
            }
            creeper.spawnAnim();
            return true;
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        int flags = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;
        if (!level.setBlock(top, air, flags)) {
            creeper.discard();
            return false;
        }
        if (level.getBlockState(base) != lower || !level.setBlock(base, air, flags)) {
            if (level.getBlockState(top).isAir()) level.setBlockAndUpdate(top, state);
            creeper.discard();
            return false;
        }
        // Notify supports only once the complete two-block opening exists.
        for (BlockPos pos : new BlockPos[]{top, base}) {
            level.updateNeighborsAt(pos, pos.equals(top) ? this : lower.getBlock());
            air.updateNeighbourShapes(level, pos, UPDATE_ALL);
        }
        // A short step into the opening. Fuse timing and target selection remain vanilla.
        creeper.setDeltaMovement(side.getStepX() * .23, .11, side.getStepZ() * .23);
        // Use the vanilla spawner event only after the full conversion succeeds.
        creeper.spawnAnim();
        return true;
    }
}
