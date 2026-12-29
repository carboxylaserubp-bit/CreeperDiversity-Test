package dev.creeperdiversity;

import java.util.List;
import java.util.SplittableRandom;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import static dev.creeperdiversity.Probe.check;

final class WinterProbe {
    static void run(ServerLevel level) {
        var pos = new BlockPos(15, 200, 8);
        var plain = (MimicBlock) Variant.OBSIDIAN.mimic();
        var crying = (MimicBlock) Variant.CRYING_OBSIDIAN.mimic();
        var normal = Blocks.OBSIDIAN.defaultBlockState();
        var tears = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        for (var block : List.of(plain, crying)) {
            var state = block.defaultBlockState();
            check(state.is(BlockTags.DRAGON_IMMUNE) && state.is(BlockTags.NEEDS_DIAMOND_TOOL)
                && !Items.IRON_PICKAXE.getDefaultInstance().isCorrectToolForDrops(state)
                && Items.DIAMOND_PICKAXE.getDefaultInstance().isCorrectToolForDrops(state)
                && Items.NETHERITE_PICKAXE.getDefaultInstance().isCorrectToolForDrops(state), "obsidian mining");
            check(block.getExplosionResistance() == block.variant.material.getExplosionResistance()
                && state.getDestroySpeed(level, pos) == normal.getDestroySpeed(level, pos)
                && state.getLightEmission() == (block == crying ? 10 : 0), "obsidian properties");
            check(block.triggers(net.minecraft.world.level.GameType.SURVIVAL, 25)
                && !block.triggers(net.minecraft.world.level.GameType.SURVIVAL, 25.01), "five blocks");
        }
        check(!plain.matchesBase(plain.defaultBlockState(), tears)
            && crying.matchesBase(crying.defaultBlockState(), normal)
            && crying.matchesBase(crying.defaultBlockState(), tears), "asymmetric base rule");
        var box = new BoundingBox(11, 198, 4, 20, 204, 12);
        var frame = new BoundingBox(12, 199, 6, 12, 203, 10);
        for (int x = 11; x <= 20; x++) for (int z = 4; z <= 12; z++)
            level.setBlock(new BlockPos(x,198,z), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_CLIENTS);
        var upright = new BlockPos(12,199,6);
        level.setBlock(upright, normal, Block.UPDATE_CLIENTS);
        level.setBlock(upright.above(), tears, Block.UPDATE_CLIENTS);
        var portal = new BlockPos(12,199,7);
        level.setBlock(portal, Blocks.NETHER_PORTAL.defaultBlockState(), Block.UPDATE_CLIENTS);
        ObsidianGeneration.rubble(level, box, frame, new SplittableRandom(1));
        check(find(level, box).isEmpty(), "leave active portal alone");
        level.setBlock(portal, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int i = 0; i < 4; i++) ObsidianGeneration.rubble(level, box, frame, new SplittableRandom(i));
        var sites = find(level, box);
        check(sites.size() == 1 && level.getBlockState(upright) == normal
            && level.getBlockState(upright.above()) == tears, "cross chunk placement and frame");
        var site = sites.getFirst();
        check(site.getX() > 13 && level.getBlockState(site.below()) == normal, "detached column");
        var state = level.getBlockState(site);
        var behind = site.below().relative(state.getValue(MimicBlock.FACING).getOpposite());
        level.setBlock(behind, Blocks.NETHER_PORTAL.defaultBlockState(), Block.UPDATE_CLIENTS);
        check(!((MimicBlock) state.getBlock()).awaken(state, level, site)
            && level.getBlockState(site) == state && level.getBlockState(site.below()) == normal,
            "portal built after placement");
        System.out.println("PASS obsidian mining, light, resistance, asymmetric bases, portal protection and deduplication");
        snow(level);
        powder(level);
    }

    private static net.minecraft.nbt.CompoundTag save(Creeper mob) {
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
            net.minecraft.util.ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(output);
        return output.buildResult();
    }

    private static void powder(ServerLevel level) {
        var p = new BlockPos(8, 228, 8);
        var key = "creeperdiversity:powder_snow_ticks";
        for (int x = 6; x <= 10; x++) for (int z = 6; z <= 10; z++) {
            level.setBlockAndUpdate(new BlockPos(x,227,z), Blocks.STONE.defaultBlockState());
            for (int y = 228; y <= 230; y++) level.setBlockAndUpdate(new BlockPos(x,y,z),
                (x == 6 || x == 10 || z == 6 || z == 10 ? Blocks.GLASS : Blocks.POWDER_SNOW).defaultBlockState());
        }
        var mob = EntityTypes.CREEPER.create(level, EntitySpawnReason.COMMAND);
        mob.setCustomName(net.minecraft.network.chat.Component.literal("Frost"));
        mob.setPersistenceRequired();
        mob.setHealth(1);
        check(!mob.canFreeze(), "ordinary creeper frost immunity");
        mob.setPos(8.5, 228, 8.5);
        for (int i = 0; i < 139; i++) level.tickNonPassenger(mob);
        mob.setPos(8.5, 233, 8.5);
        level.tickNonPassenger(mob);
        check(!save(mob).contains(key), "interrupt before conversion");
        mob.setPos(8.5, 228, 8.5);
        for (int i = 1; i <= 439; i++) {
            level.tickNonPassenger(mob);
            if (i == 139 || i == 140 || i == 439)
                check(save(mob).getIntOr(key, 0) == i, "continuous contact " + i + " " + mob.position());
        }
        check(((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN) == null
            && mob.getHealth() == 1 && mob.getTicksFrozen() == 0, "no frost damage or early heal");
        mob.setPos(8.5, 233, 8.5);
        level.tickNonPassenger(mob);
        check(!save(mob).contains(key) && ((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN) == null,
            "cancel at 439");
        mob.setPos(8.5, 228, 8.5);
        mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 1000, 1));
        for (int i = 0; i < 200; i++) level.tickNonPassenger(mob);
        var saved = save(mob);
        check(saved.getIntOr(key, 0) == 200, "progress persisted");
        saved.putBoolean("powered", true);
        var id = mob.getUUID();
        mob.discard();
        mob = EntityTypes.CREEPER.create(level, EntitySpawnReason.LOAD);
        mob.load(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved));
        for (int i = 200; i < 425; i++) level.tickNonPassenger(mob);
        mob.ignite();
        for (int i = 425; i < 439; i++) level.tickNonPassenger(mob);
        check(((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN) == null
            && mob.getHealth() == 1 && mob.isPowered() && mob.isIgnited() && mob.getSwelling(1) > 0,
            "charged, injured and mid-fuse at tick 439");
        level.tickNonPassenger(mob);
        check(Variant.PACKED_ICE.id.equals(((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN))
            && !save(mob).contains(key) && mob.getUUID().equals(id) && mob.isPersistenceRequired()
            && mob.getCustomName().getString().equals("Frost") && mob.isAlive()
            && mob.getEffect(MobEffects.SPEED).getAmplifier() == 1
            && mob.getEffect(MobEffects.SPEED).getDuration() == 560, "preserved identity and effects");
        check(mob.getHealth() == mob.getMaxHealth() && !mob.isPowered() && !mob.isIgnited()
            && mob.getSwellDir() == -1 && mob.getSwelling(0) == 0 && mob.getSwelling(1) == 0,
            "heal and disarm at tick 440");
        for (int i = 0; i < 240; i++) level.tickNonPassenger(mob);
        check(!mob.canFreeze() && mob.getHealth() == mob.getMaxHealth() && mob.getTicksFrozen() == 0
            && mob.isAlive() && !mob.isIgnited(), "ice survives in snow without a stale fuse");
        mob.ignite();
        level.tickNonPassenger(mob);
        check(mob.getSwelling(1) > 0 && mob.getSwelling(0) == 0, "fresh ignition starts at zero");
        mob.discard();
        for (var variant : Variant.values()) {
            var other = EntityTypes.CREEPER.create(level, EntitySpawnReason.COMMAND);
            other.setPos(8.5, p.getY(), 8.5);
            ((AttachmentTarget) other).setAttached(CreeperDiversity.SKIN, variant.id);
            check(other.canFreeze() == (variant != Variant.PACKED_ICE), "freeze rule " + variant);
            level.tickNonPassenger(other);
            check(other.isInPowderSnow && !save(other).contains(key)
                && variant.id.equals(((AttachmentTarget) other).getAttached(CreeperDiversity.SKIN)), "exclude " + variant);
            if (variant == Variant.STONE) {
                for (int i = 0; i < 200; i++) level.tickNonPassenger(other);
                check(other.getHealth() < other.getMaxHealth(), "stone still takes freeze damage");
            }
            other.discard();
        }
        System.out.println("PASS powder snow 139/140/439, interruption, reload at 200, conversion at 440,"
            + " preserved name/UUID/persistence/effects, full health, charge and fuse reset, frost immunity, 39 exclusions");
    }

    private static List<BlockPos> find(ServerLevel level, BoundingBox box) {
        return BlockPos.betweenClosedStream(box).filter(p -> level.getBlockState(p).getBlock()
            instanceof MimicBlock m && m.variant.isObsidian()).map(BlockPos::immutable).toList();
    }

    private static void snow(ServerLevel level) {
        var registry = level.registryAccess().lookupOrThrow(Registries.BIOME);
        var snowy = List.of(Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.FROZEN_RIVER, Biomes.FROZEN_OCEAN,
            Biomes.DEEP_FROZEN_OCEAN, Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS, Biomes.SNOWY_SLOPES);
        var pos = new BlockPos(104, 246, 104);
        var chunk = level.getChunkAt(pos);
        var natural = EntitySpawnReason.NATURAL;
        for (var key : snowy) {
            var biome = registry.getOrThrow(key);
            chunk.fillBiomesFromNoise((x,y,z) -> biome);
            check(level.getBiome(pos).is(key) && level.canSeeSky(pos), "open sky " + key);
            spawn(level, pos, natural, SnowPack.ICE, 42);
        }
        var rng = new java.util.Random(453);
        int ice = 0;
        for (int i = 0; i < 500; i++) {
            var group = spawn(level, pos, natural, null, rng.nextLong());
            check(group instanceof SnowPack, "group initialized");
            if (group == SnowPack.ICE) ice++;
            for (int k = 1; k < 4; k++)
                check(spawn(level, pos.east(k), natural, group, rng.nextLong()) == group, "pack continuity");
        }
        check(ice > 65 && ice < 135, "snow share " + ice);
        var below = new BlockPos(104, level.getMinY() + 2, 104);
        check(!level.canSeeSky(below), "roof for test");
        spawn(level, below, natural, SnowPack.ICE, 42);
        for (var reason : EntitySpawnReason.values()) if (reason != natural)
            check(spawn(level, pos, reason, null, 42) == null, "non-natural " + reason);
        chunk.fillBiomesFromNoise((x,y,z) -> registry.getOrThrow(Biomes.PLAINS));
        spawn(level, pos, natural, SnowPack.ICE, 42);
        System.out.println("PASS snow packs " + ice + "/500, four members each, eight biomes, roof, border, non-natural");
    }

    private static SpawnGroupData spawn(ServerLevel level, BlockPos pos, EntitySpawnReason reason,
                                        SpawnGroupData previous, long seed) {
        var mob = EntityTypes.CREEPER.create(level, reason);
        mob.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        mob.getRandom().setSeed(seed);
        var data = mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, previous);
        var skin = ((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN);
        boolean expected = data == SnowPack.ICE && !level.getBiome(pos).is(Biomes.PLAINS) && level.canSeeSky(pos);
        check(expected ? Variant.PACKED_ICE.id.equals(skin) : skin == null, "pack skin " + pos + " " + reason);
        mob.discard();
        return data;
    }
}
