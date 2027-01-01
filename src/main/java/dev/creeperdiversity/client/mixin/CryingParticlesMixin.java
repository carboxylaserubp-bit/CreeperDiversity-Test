package dev.creeperdiversity.client.mixin;

import dev.creeperdiversity.CreeperDiversity;
import dev.creeperdiversity.Variant;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
abstract class CryingParticlesMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void movementParticles(CallbackInfo ci) {
        var mob = (Creeper) (Object) this;
        if (!mob.level().isClientSide() || mob.tickCount % 6 != 0 || mob.isInvisible() || !mob.isAlive()) return;
        var skin = ((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN);
        if (Variant.CRYING_OBSIDIAN.id.equals(skin)) {
            mob.level().addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR,
                mob.getRandomX(1.4), mob.getY() + 1.35, mob.getRandomZ(1.4), 0, 0, 0);
        } else if (Variant.PACKED_ICE.id.equals(skin) && mob.onGround()) {
            double dx = mob.getX() - mob.xo, dz = mob.getZ() - mob.zo;
            if (dx * dx + dz * dz > .0004)
                mob.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                    mob.getRandomX(1.2), mob.getY() + .16, mob.getRandomZ(1.2), 0, .04, 0);
        }
    }
}
