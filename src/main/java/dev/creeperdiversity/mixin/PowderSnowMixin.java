package dev.creeperdiversity.mixin;

import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.Variant;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
abstract class PowderSnowMixin extends Monster {
    @Shadow @Final private static EntityDataAccessor<Boolean> DATA_IS_POWERED;
    @Shadow @Final private static EntityDataAccessor<Boolean> DATA_IS_IGNITED;
    @Shadow private int swell;
    @Shadow private int oldSwell;

    protected PowderSnowMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Unique private static final String CD_SNOW_TIME = "creeperdiversity:powder_snow_ticks";
    @Unique private static final int CD_CHILL = 140;
    @Unique private static final int CD_COMPLETE = CD_CHILL + 300;
    @Unique private int cdSnowTicks;
    @Unique private boolean cdClientIce;

    // As with skeletons, powder snow still registers contact even when it cannot freeze us.
    @Override
    public boolean canFreeze() {
        if (getType() == EntityTypes.CREEPER) {
            var skin = ((AttachmentTarget) this).getAttached(CreeperDiversity.SKIN);
            if (skin == null || Variant.PACKED_ICE.id.equals(skin)) return false;
        }
        return super.canFreeze();
    }

    // The direction is synchronized, but both counters are simulated locally.
    @Inject(method = "tick", at = @At("HEAD"))
    private void resetClientFlash(CallbackInfo ci) {
        if (!level().isClientSide() || cdClientIce) return;
        if (Variant.PACKED_ICE.id.equals(((AttachmentTarget) this).getAttached(CreeperDiversity.SKIN))) {
            oldSwell = swell = 0;
            cdClientIce = true;
        }
    }

    // After movement, isInPowderSnow describes this tick's actual block contacts.
    // Keep the counter server-local and preserve identity, persistence and active effects.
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
            mob.setHealth(mob.getMaxHealth());
            mob.setTicksFrozen(0);
            mob.getEntityData().set(DATA_IS_POWERED, false);
            mob.getEntityData().set(DATA_IS_IGNITED, false);
            mob.setSwellDir(-1);
            oldSwell = swell = 0;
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
