package dev.creeperdiversity.client.mixin;

import dev.creeperdiversity.Variant;
import dev.creeperdiversity.client.RockSkins;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobRenderer.class)
abstract class AirShadowMixin {
    @Inject(method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)F",
        at = @At("HEAD"), cancellable = true)
    private void airShadow(LivingEntityRenderState state, CallbackInfoReturnable<Float> result) {
        if (state instanceof CreeperRenderState && Variant.AIR.id.equals(((FabricRenderState) state).getData(RockSkins.ROCK)))
            result.setReturnValue(0f);
    }
}
