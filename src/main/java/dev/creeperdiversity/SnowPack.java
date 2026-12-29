package dev.creeperdiversity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;

/** Share a single roll via vanilla's per-pack data. Never add another mob to the cap. */
public enum SnowPack implements SpawnGroupData {
    NORMAL, ICE;

    static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, CreeperDiversity.id("ice_creeper_spawns"));

    public static SnowPack choose(Creeper mob, SnowPack group) {
        if (!(mob.level() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) return group;
        var attachments = (AttachmentTarget) mob;
        if (group == NORMAL || attachments.getAttached(CreeperDiversity.SKIN) != null) return group;
        var pos = mob.blockPosition();
        if (!level.getBiome(pos).is(BIOMES)) return group == null ? NORMAL : group;
        // Like 26.3 Stray.checkStraySpawnRules, look past contiguous powder snow.
        while (level.getBlockState(pos.above()).is(Blocks.POWDER_SNOW)) pos = pos.above();
        if (!level.canSeeSky(pos)) return group == null ? NORMAL : group;
        if (group == null && mob.getRandom().nextInt(5) != 0) return NORMAL;
        attachments.setAttached(CreeperDiversity.SKIN, Variant.PACKED_ICE.id);
        return ICE;
    }
}
