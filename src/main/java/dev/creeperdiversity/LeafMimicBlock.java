package dev.creeperdiversity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.TRIGGERED;

/** A real leaf block. Vanilla owns distance, decay, waterlogging and tool drops. */
public final class LeafMimicBlock extends LeavesBlock {
    public final Variant variant;
    static final int WARNING_TICKS = 10;

    LeafMimicBlock(Properties properties, Variant variant) {
        super(AmbientLeavesBlockSoundPlayer.noAmbientSound(), properties);
        this.variant = variant;
        registerDefaultState(defaultBlockState().setValue(TRIGGERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TRIGGERED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide() && !old.is(this)) level.scheduleTick(pos, this, MimicBlock.INTERVAL);
    }

    // Look through low plants and thin snow, then check the actual floor beneath them.
    static BlockPos landing(BlockGetter world, BlockPos pos) {
        for (int height = 1; height <= 7; height++) {
            var p = pos.below(height);
            var state = world.getBlockState(p);
            if (state.isAir() || TreeGeneration.passableGroundCover(world, p, state)) continue;
            if (state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1) continue;
            if (height < 4 || !state.getFluidState().isEmpty() || !state.isFaceSturdy(world, p, Direction.UP)
                    || state.is(BlockTags.LEAVES) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS)
                    || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))
                return null;
            return p.above();
        }
        return null;
    }

    private ServerPlayer target(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getValue(WATERLOGGED) || decaying(state) || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.isSpawningMonsters() || level.players().isEmpty()) return null;
        var feet = landing(level, pos);
        if (feet == null) return null;
        var below = Vec3.atCenterOf(pos).add(0, -.51, 0);
        for (var player : level.players()) {
            if (!player.isAlive() || (player.gameMode() != GameType.SURVIVAL && player.gameMode() != GameType.CREATIVE)
                    || player.getEyeY() >= pos.getY() || Math.abs(player.getY() - feet.getY()) > 1.5) continue;
            double dx = player.getX() - below.x, dz = player.getZ() - below.z;
            if (dx * dx + dz * dz > variant.range * variant.range) continue;
            var sight = new ClipContext(below, player.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player);
            if (level.clip(sight).getType() == HitResult.Type.MISS) return player;
        }
        return null;
    }

    private ParticleOptions particles() {
        return switch (variant) {
            case CHERRY_LEAVES -> ParticleTypes.CHERRY_LEAVES;
            case PALE_OAK_LEAVES -> ParticleTypes.PALE_OAK_LEAVES;
            case RED_POPLAR_LEAVES -> ParticleTypes.RED_POPLAR_LEAVES;
            case ORANGE_POPLAR_LEAVES -> ParticleTypes.ORANGE_POPLAR_LEAVES;
            case YELLOW_POPLAR_LEAVES -> ParticleTypes.YELLOW_POPLAR_LEAVES;
            default -> ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xff79aa43);
        };
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos) != state) return;
        super.tick(state, level, pos, random);
        state = level.getBlockState(pos);
        if (!state.is(this)) return;
        var player = target(level, pos, state);
        boolean warned = state.getValue(TRIGGERED);
        if (warned && player != null && drop(state, level, pos, player)) return;
        boolean warn = !warned && player != null;
        if (warn != warned) level.setBlock(pos, state.setValue(TRIGGERED, warn), UPDATE_CLIENTS);
        if (warn) {
            level.sendParticles(particles(), pos.getX() + .5, pos.getY() - .25, pos.getZ() + .5,
                6, .32, .15, .32, .02);
            level.sendParticles(particles(), pos.getX() + .5, Math.min(pos.getY() - .25, player.getEyeY() + .15),
                pos.getZ() + .5, 4, .24, .1, .24, .01);
            level.playSound(null, pos, SoundEvents.LEAF_LITTER_BREAK, SoundSource.HOSTILE, .75f, 1.15f);
        }
        level.scheduleTick(pos, this, warn ? WARNING_TICKS : MimicBlock.INTERVAL);
    }

    private boolean drop(BlockState state, ServerLevel level, BlockPos pos, ServerPlayer player) {
        var mob = EntityTypes.CREEPER.create(level, EntitySpawnReason.TRIGGERED);
        if (mob == null) return false;
        double x = pos.getX() + .5, z = pos.getZ() + .5;
        float yaw = (float) Math.toDegrees(Math.atan2(x - player.getX(), player.getZ() - z));
        // Occupy only the selected leaf and air below. The canopy above stays intact.
        mob.snapTo(x, pos.getY() - .8, z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        ((AttachmentTarget) mob).setAttached(CreeperDiversity.SKIN, variant.id);
        if (level.getBlockState(pos.above()).is(Blocks.SNOW))
            ((AttachmentTarget) mob).setAttached(CreeperDiversity.CROWN, GrassCrown.SNOW.id);
        if (!level.addFreshEntity(mob)) return false;
        if (mob.isRemoved() || level.getBlockState(pos) != state || target(level, pos, state) == null
                || !level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())) {
            mob.discard();
            return false;
        }
        mob.spawnAnim();
        return true;
    }
}
