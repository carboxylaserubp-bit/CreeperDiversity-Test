package dev.creeperdiversity.client.mixin;

import dev.creeperdiversity.Variant;
import dev.creeperdiversity.client.RockSkins;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(CreeperModel.class)
abstract class CreeperModelMixin {
    @Shadow @Final private ModelPart head;

    @Inject(method = "createBodyLayer", at = @At("RETURN"), cancellable = true)
    private static void tuft(CubeDeformation deformation, CallbackInfoReturnable<LayerDefinition> result) {
        if (deformation != CubeDeformation.NONE) return; // Exclude the charged overlay.
        result.setReturnValue(result.getReturnValue().apply(mesh -> {
            var head = mesh.getRoot().getChild("head");
            for (int i = 0; i < 2; i++) {
                head.addOrReplaceChild("cd_grass_" + i,
                    CubeListBuilder.create().texOffs(32, 0).addBox(-8, -16, 0, 16, 16, 0),
                    PartPose.offsetAndRotation(0, -7.95f, 0, 0, i == 0 ? .7854f : -.7854f, 0).scaled(.58f));
            }
            head.addOrReplaceChild("cd_leaves",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4, -4, -4, 8, 4, 8),
                PartPose.offset(0, -7.95f, 0));
            return mesh;
        }));
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;)V", at = @At("TAIL"))
    private void visible(CreeperRenderState state, CallbackInfo ci) {
        if (!head.hasChild("cd_grass_0")) return;
        String skin = ((FabricRenderState) state).getData(RockSkins.ROCK);
        boolean show = Variant.GRASS.id.equals(skin);
        head.getChild("cd_leaves").visible = skin != null && skin.endsWith("_log");
        head.getChild("cd_grass_0").visible = show;
        head.getChild("cd_grass_1").visible = show;
    }
}
