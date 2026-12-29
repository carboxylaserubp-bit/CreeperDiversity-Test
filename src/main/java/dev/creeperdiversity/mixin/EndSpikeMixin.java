package dev.creeperdiversity.mixin;

import dev.creeperdiversity.ObsidianGeneration;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndSpikeFeature.class)
abstract class EndSpikeMixin {
    @Inject(method = "placeSpike", at = @At("TAIL"))
    private void flank(ServerLevelAccessor world, RandomSource random, EndSpikeFeature.EndSpike spike, CallbackInfo ci) {
        ObsidianGeneration.spike(world, spike);
    }
}
