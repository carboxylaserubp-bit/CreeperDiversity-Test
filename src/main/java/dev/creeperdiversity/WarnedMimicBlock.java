package dev.creeperdiversity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.TRIGGERED;

/** Only concealed faces give advance notice. The next tick repeats the full proximity check. */
class WarnedMimicBlock extends MimicBlock {
    static final int WARNING_TICKS = 8;

    WarnedMimicBlock(Properties properties, Variant variant) {
        super(properties, variant);
        registerDefaultState(defaultBlockState().setValue(TRIGGERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TRIGGERED);
    }

    private boolean concealed(ServerLevel level, BlockPos front) {
        if (variant.isLog()) {
            return level.getBlockState(front.above()).is(BlockTags.LEAVES)
                || level.getBlockState(front.above(2)).is(BlockTags.LEAVES);
        }
        return level.dimension().equals(Level.OVERWORLD)
            && level.getHeight(Heightmap.Types.MOTION_BLOCKING, front.getX(), front.getZ()) > front.getY();
    }

    boolean warn(BlockState state, ServerLevel level, BlockPos top, Direction face) {
        if (state.getValue(TRIGGERED) || !concealed(level, top.relative(face))
                || !matchesBase(state, level.getBlockState(top.below())) || !hasExit(level, top, face)
                || level.getBlockState(top) != state) return false;
        if (!level.setBlock(top, state.setValue(TRIGGERED, true), UPDATE_CLIENTS)) return false;
        level.scheduleTick(top, this, WARNING_TICKS);
        var source = Vec3.atCenterOf(top).relative(face, .67);
        var chips = variant.isLog() ? variant.material : Blocks.CALCITE;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, chips.defaultBlockState()),
            source.x, source.y + .1, source.z, 9, .09, .13, .09, .04);
        return true;
    }

    void cancelWarning(BlockState state, ServerLevel level, BlockPos top) {
        if (state.getValue(TRIGGERED) && level.getBlockState(top) == state)
            level.setBlock(top, state.setValue(TRIGGERED, false), UPDATE_CLIENTS);
    }
}
