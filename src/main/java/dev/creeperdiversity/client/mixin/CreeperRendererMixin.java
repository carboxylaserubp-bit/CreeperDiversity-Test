package dev.creeperdiversity.client.mixin;

import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.GrassCrown;
import dev.creeperdiversity.Variant;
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
        String crown = ((AttachmentTarget) creeper).getAttachedOrElse(CreeperDiversity.CROWN, "");
        int grassColor = ((AttachmentTarget) creeper).getAttachedOrElse(
            CreeperDiversity.GRASS_COLOR, GrassCrown.DEFAULT_COLOR);
        if (Variant.CRYING_OBSIDIAN.id.equals(skin)) {
            state.lightCoords = net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, 10);
        }
        ((FabricRenderState) state).setData(RockSkins.ROCK, skin);
        ((FabricRenderState) state).setData(RockSkins.CROWN, crown);
        ((FabricRenderState) state).setData(RockSkins.GRASS_COLOR, grassColor);
    }

    @Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;)Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
    private void texture(CreeperRenderState state, CallbackInfoReturnable<Identifier> cir) {
        var texture = RockSkins.texture(((FabricRenderState) state).getData(RockSkins.ROCK),
            ((FabricRenderState) state).getData(RockSkins.CROWN),
            ((FabricRenderState) state).getData(RockSkins.GRASS_COLOR));
        if (texture != null) cir.setReturnValue(texture);
    }
}
