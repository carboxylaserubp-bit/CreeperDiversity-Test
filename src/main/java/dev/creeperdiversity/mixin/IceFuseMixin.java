package dev.creeperdiversity.mixin;

import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.IceSounds;
import dev.creeperdiversity.Variant;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Creeper.class)
abstract class IceFuseMixin {
    @ModifyArgs(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/monster/Creeper;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"))
    private void iceWarning(Args args) {
        if (args.get(0) != SoundEvents.CREEPER_PRIMED || ((Creeper) (Object) this).level().isClientSide()) return;
        if (!Variant.PACKED_ICE.id.equals(((AttachmentTarget) this).getAttached(CreeperDiversity.SKIN))) return;
        args.set(0, IceSounds.pick());
        args.set(2, 1.0f); // The five recordings are already pitched. Preserve vanilla volume.
    }
}
