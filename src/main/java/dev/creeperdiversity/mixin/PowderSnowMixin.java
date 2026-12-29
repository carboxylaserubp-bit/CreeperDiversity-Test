package dev.creeperdiversity.mixin;

import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.Variant;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
abstract class PowderSnowMixin {
    @Unique private static final String CD_SNOW_TIME = "creeperdiversity:powder_snow_ticks";
    @Unique private static final int CD_CHILL = 140;
    @Unique private static final int CD_COMPLETE = CD_CHILL + 300;
    @Unique private int cdSnowTicks;

    // After movement, isInPowderSnow describes this tick's actual block contacts.
    // Keep the counter server-local. Only the finished skin needs attachment sync.
    @Inject(method = "tick", at = @At("TAIL"))
    private void chill(CallbackInfo ci) {
        var mob = (Creeper) (Object) this;
        if (!(mob.level() instanceof ServerLevel level)) return;
        if (!mob.isInPowderSnow || !mob.isAlive() || mob.isNoAi() || mob.getType() != EntityTypes.CREEPER
                || ((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN) != null) {
            cdSnowTicks = 0;
            return;
        }
        if (++cdSnowTicks < CD_CHILL) return;
        boolean done = cdSnowTicks == CD_COMPLETE;
        if (cdSnowTicks % 20 == 0) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY() + 1.5, mob.getZ(),
                done ? 24 : 4, .35, .35, .35, .02);
        }
        if (done) {
            ((AttachmentTarget) mob).setAttached(CreeperDiversity.SKIN, Variant.PACKED_ICE.id);
            cdSnowTicks = 0;
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void saveChill(ValueOutput out, CallbackInfo ci) {
        if (cdSnowTicks > 0) out.putInt(CD_SNOW_TIME, cdSnowTicks);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void loadChill(ValueInput in, CallbackInfo ci) {
        int ticks = in.getIntOr(CD_SNOW_TIME, 0);
        cdSnowTicks = ticks >= 0 && ticks < CD_COMPLETE ? ticks : 0;
    }
}
