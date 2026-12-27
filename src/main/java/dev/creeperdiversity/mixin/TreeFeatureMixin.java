package dev.creeperdiversity.mixin;

import dev.creeperdiversity.TreeGeneration;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TreeFeature.class)
abstract class TreeFeatureMixin {
    // Called once for a successfully placed tree, after vanilla computes leaf distances.
    @Inject(method = "updateLeaves", at = @At("RETURN"))
    private static void finish(LevelAccessor level, BoundingBox box, Set<BlockPos> trunks,
                               Set<BlockPos> decorations, Set<BlockPos> roots,
                               CallbackInfoReturnable<DiscreteVoxelShape> callback) {
        if (level instanceof WorldGenLevel world) TreeGeneration.finish(world, box, trunks);
    }
}
