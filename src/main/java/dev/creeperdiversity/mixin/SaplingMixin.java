package dev.creeperdiversity.mixin;

import dev.creeperdiversity.TreeGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Coerce;

@Mixin({SaplingBlock.class, MangrovePropaguleBlock.class})
abstract class SaplingMixin {
    // Bonemeal calls advanceTree from a different method. Bind only the random tick.
    @Redirect(method = "randomTick", at = @At(value = "INVOKE",
        target = "advanceTree(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)V"))
    private void grow(@Coerce SaplingBlock sapling, ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        ScopedValue.where(TreeGeneration.SAPLING, level).run(() -> sapling.advanceTree(level, pos, state, random));
    }
}
