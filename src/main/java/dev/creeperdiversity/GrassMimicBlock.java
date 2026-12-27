package dev.creeperdiversity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY;

final class GrassMimicBlock extends MimicBlock {
    GrassMimicBlock(Properties properties) {
        super(properties, Variant.GRASS);
        registerDefaultState(defaultBlockState().setValue(SNOWY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SNOWY);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var cover = context.getLevel().getBlockState(context.getClickedPos().above());
        return super.getStateForPlacement(context).setValue(SNOWY, cover.is(BlockTags.SNOW));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
                                     BlockPos pos, Direction side, BlockPos neighborPos,
                                     BlockState neighbor, RandomSource random) {
        if (side == Direction.UP) return state.setValue(SNOWY, neighbor.is(BlockTags.SNOW));
        return super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
    }
}
