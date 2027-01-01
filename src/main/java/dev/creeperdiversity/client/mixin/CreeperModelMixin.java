package dev.creeperdiversity.client.mixin;

import dev.creeperdiversity.GrassCrown;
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
            head.addOrReplaceChild("cd_air",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4, -8, 0, 8, 8, 0), PartPose.ZERO);
            // A small stepped sprig on one temple. Keep both eyes clear.
            head.addOrReplaceChild("cd_leaves", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-2, -1.75f, -1.5f, 3, 2, 3)
                .texOffs(44, 0).addBox(.75f, -2.6f, -.6f, 2, 3, 2)
                .texOffs(32, 6).addBox(-2.8f, -.8f, -1.9f, 2, 1, 2),
                PartPose.offsetAndRotation(1.45f, -8, -2.5f, 0, -.2f, -.12f));
            head.addOrReplaceChild("cd_snow",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4, -1, -4, 8, 1, 8),
                PartPose.offset(0, -8, 0));
            return mesh;
        }));
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/CreeperRenderState;)V", at = @At("TAIL"))
    private void visible(CreeperRenderState state, CallbackInfo ci) {
        if (!head.hasChild("cd_grass_0")) return;
        String skin = ((FabricRenderState) state).getData(RockSkins.ROCK);
        head.getChild("cd_air").visible = Variant.AIR.id.equals(skin);
        boolean grass = Variant.GRASS.id.equals(skin);
        boolean snowy = (grass || (skin != null && skin.endsWith("_leaves")))
            && GrassCrown.SNOW.id.equals(((FabricRenderState) state).getData(RockSkins.CROWN));
        var cap = head.getChild("cd_snow");
        cap.visible = snowy;
        cap.yScale = grass ? 1f : .75f;
        boolean flower = Variant.CACTUS.id.equals(skin)
            && "cactus_flower".equals(((FabricRenderState) state).getData(RockSkins.CROWN));
        boolean show = (grass && !snowy) || flower;
        head.getChild("cd_leaves").visible = skin != null && skin.endsWith("_log");
        for (int i = 0; i < 2; i++) {
            var plane = head.getChild("cd_grass_" + i);
            plane.visible = show;
            // The vanilla flower has ten visible rows. Raise its tip by 1.8 model pixels.
            plane.yScale = flower ? .76f : .58f;
        }
    }
}
