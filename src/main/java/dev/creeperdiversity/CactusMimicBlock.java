package dev.creeperdiversity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A dormant terminal cactus segment. It can support a real flower, but never grows a new disguise. */
final class CactusMimicBlock extends MimicBlock {
    CactusMimicBlock(Properties properties) {
        super(properties, Variant.CACTUS);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        return world.getBlockState(pos.below()).is(Blocks.CACTUS)
            && Blocks.CACTUS.defaultBlockState().canSurvive(world, pos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) level.destroyBlock(pos, true);
        else super.tick(state, level, pos, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
        return Blocks.CACTUS.defaultBlockState().getShape(world, pos, ctx);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
        return Blocks.CACTUS.defaultBlockState().getCollisionShape(world, pos, ctx);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                InsideBlockEffectApplier effects, boolean inside) {
        Blocks.CACTUS.defaultBlockState().entityInside(level, pos, entity, effects, inside);
    }

    @Override
    boolean hasExit(BlockGetter world, BlockPos top, Direction side) {
        var cap = world.getBlockState(top.above());
        return (cap.isAir() || cap.is(Blocks.CACTUS_FLOWER)) && open(world, top, side);
    }
}
