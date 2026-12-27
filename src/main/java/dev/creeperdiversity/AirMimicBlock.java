package dev.creeperdiversity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A manually placed, non-solid face. Its occupied cell is never vanilla air. */
final class AirMimicBlock extends MimicBlock {
    private static final VoxelShape NS = box(4, 1, 7, 12, 9, 9);
    private static final VoxelShape EW = box(7, 1, 4, 9, 9, 12);

    AirMimicBlock(Properties properties) { super(properties, Variant.AIR); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NS : EW;
    }

    @Override
    boolean triggers(GameType mode, double distanceSquared) {
        // The builder can arrange the prank in creative without setting it off.
        return mode == GameType.SURVIVAL && super.triggers(mode, distanceSquared);
    }

    @Override
    boolean matchesBase(BlockState state, BlockState lower) { return lower.isAir(); }
}
