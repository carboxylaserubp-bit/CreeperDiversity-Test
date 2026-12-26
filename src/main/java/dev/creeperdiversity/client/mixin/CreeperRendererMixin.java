package dev.creeperdiversity.client.mixin;

import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.client.RockSkins;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreeperRenderer.class)
abstract class CreeperRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/Creeper;Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;F)V", at = @At("TAIL"))
    private void capture(Creeper creeper, CreeperRenderState state, float partialTick, CallbackInfo ci) {
        // Always overwrite, including for ordinary creepers when a state is reused.
        String skin = ((AttachmentTarget) creeper).getAttachedOrElse(CreeperDiversity.SKIN, "");
        ((FabricRenderState) state).setData(RockSkins.ROCK, skin);
    }

    @Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;)Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
    private void texture(CreeperRenderState state, CallbackInfoReturnable<Identifier> cir) {
        var texture = RockSkins.texture(((FabricRenderState) state).getData(RockSkins.ROCK));
        if (texture != null) cir.setReturnValue(texture);
    }
}
