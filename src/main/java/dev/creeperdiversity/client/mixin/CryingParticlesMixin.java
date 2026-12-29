package dev.creeperdiversity.client.mixin;

import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.Variant;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
abstract class CryingParticlesMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void tears(CallbackInfo ci) {
        var mob = (Creeper) (Object) this;
        if (!mob.level().isClientSide() || mob.tickCount % 6 != 0 || mob.isInvisible() || !mob.isAlive()
                || !Variant.CRYING_OBSIDIAN.id.equals(((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN))) return;
        mob.level().addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR,
            mob.getRandomX(1.4), mob.getY() + 1.35, mob.getRandomZ(1.4), 0, 0, 0);
    }
}
