package dev.creeperdiversity.mixin;

import dev.creeperdiversity.SnowPack;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
abstract class SnowPackMixin {
    @Inject(method = "finalizeSpawn", at = @At("RETURN"), cancellable = true)
    private void snowPack(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
                          SpawnGroupData previous, CallbackInfoReturnable<SpawnGroupData> cir) {
        if (reason != EntitySpawnReason.NATURAL || !((Object) this instanceof Creeper mob)
                || mob.getType() != EntityTypes.CREEPER) return;
        var data = cir.getReturnValue();
        if (data != null && !(data instanceof SnowPack)) return;
        if (previous != null && !(previous instanceof SnowPack)) return;
        var group = SnowPack.choose(mob, (SnowPack) (data == null ? previous : data));
        if (group != data) cir.setReturnValue(group);
    }
}
