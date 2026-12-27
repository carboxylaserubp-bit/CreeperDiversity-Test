package dev.creeperdiversity.mixin;

import com.google.common.collect.Iterables;
import dev.creeperdiversity.TreeGeneration;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(TreeFeature.class)
abstract class TreeFeatureMixin {
    // In 26.3 the first four locals are the positions actually written by this tree.
    // Use only its own foliage, even where two canopies touch.
    @Inject(method = "place", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
    private void finish(WorldGenLevel world, ChunkGenerator generator, RandomSource random, BlockPos origin,
                        CallbackInfoReturnable<Boolean> callback, Set<BlockPos> roots, Set<BlockPos> trunks,
                        Set<BlockPos> leaves, Set<BlockPos> decorations) {
        if (!callback.getReturnValueZ() || trunks.isEmpty()) return;
        var box = BoundingBox.encapsulatingPositions(Iterables.concat(roots, trunks, leaves, decorations));
        if (box.isPresent()) TreeGeneration.finish(world, box.get(), trunks, leaves);
    }
}
