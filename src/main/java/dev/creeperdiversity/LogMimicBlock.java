package dev.creeperdiversity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;

final class LogMimicBlock extends MimicBlock {
    LogMimicBlock(Properties properties, Variant variant) {
        super(properties, variant);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Y));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var axis = context.getClickedFace().getAxis();
        var facing = context.getHorizontalDirection().getOpposite();
        if (axis == facing.getAxis()) facing = facing.getClockWise();
        return defaultBlockState().setValue(AXIS, axis).setValue(FACING, facing);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        var axis = state.getValue(AXIS);
        if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90) {
            if (axis != Direction.Axis.Y) axis = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        }
        return super.rotate(state, rotation).setValue(AXIS, axis);
    }

    @Override
    boolean hasExit(BlockGetter world, BlockPos top, Direction side) {
        var front = top.relative(side);
        if (!world.getBlockState(front).isAir()) return false;
        var feet = front.below();
        var state = world.getBlockState(feet);
        return state.isAir() || passableLitter(world, feet, state);
    }

    static boolean passableLitter(BlockGetter world, BlockPos pos, BlockState state) {
        return state.is(Blocks.LEAF_LITTER) && state.getFluidState().isEmpty()
            && state.getCollisionShape(world, pos).isEmpty();
    }

    @Override
    boolean matchesBase(BlockState state, BlockState lower) {
        return super.matchesBase(state, lower) && state.getValue(AXIS) == lower.getValue(AXIS);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                           Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ItemTags.AXES) || !player.mayBuild()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            var stripped = variant.stripped.defaultBlockState().setValue(AXIS, state.getValue(AXIS));
            if (!level.setBlockAndUpdate(pos, stripped)) return InteractionResult.FAIL;
            server.playSound(null, pos, SoundEvents.AXE_STRIP.value(), SoundSource.BLOCKS, 1, 1);
            server.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, stripped));
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    // Vanilla never calls useItemOn while a sneaking player holds an item. Real logs
    // still strip then, because the axe does the work, so cover that case here.
    static InteractionResult stripWhileSneaking(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        var pos = hit.getBlockPos();
        var state = level.getBlockState(pos);
        if (!player.isSecondaryUseActive() || !(state.getBlock() instanceof LogMimicBlock log)) return InteractionResult.PASS;
        return log.useItemOn(player.getItemInHand(hand), state, level, pos, player, hand, hit);
    }

    static String poplarLeaves(ServerLevel level, BlockPos top) {
        // Search upwards first, near the trunk. Never load a neighbouring chunk.
        for (int y = 1; y <= 16; y++) {
            var center = top.above(y);
            for (var p : BlockPos.spiralAround(center, 2, Direction.EAST, Direction.SOUTH)) {
                if (!level.isLoaded(p)) continue;
                var leaf = level.getBlockState(p);
                if (leaf.is(Blocks.YELLOW_POPLAR_LEAVES)) return "yellow_poplar_leaves";
                if (leaf.is(Blocks.ORANGE_POPLAR_LEAVES)) return "orange_poplar_leaves";
                if (leaf.is(Blocks.RED_POPLAR_LEAVES)) return "red_poplar_leaves";
            }
        }
        return Variant.POPLAR.leaves();
    }
}
