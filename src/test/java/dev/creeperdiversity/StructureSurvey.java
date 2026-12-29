package dev.creeperdiversity;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalPiece;

import static dev.creeperdiversity.Probe.check;

final class StructureSurvey {
    // Call the actual 26.3 pack spawner on a dark, open-air platform in a temporary world.
    private static void natural(ServerLevel level) {
        var server = level.getServer();
        server.getWorldData().setDifficulty(net.minecraft.world.Difficulty.NORMAL);
        var clock = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_CLOCK)
            .getOrThrow(net.minecraft.world.clock.WorldClocks.OVERWORLD);
        level.clockManager().setTotalTicks(clock, 18000L);
        level.updateSkyBrightness();
        var pos = new BlockPos(104, 241, 104);
        var chunk = level.getChunkAt(pos);
        var biome = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
            .getOrThrow(net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS);
        chunk.fillBiomesFromNoise((x,y,z) -> biome);
        for (int x = 97; x < 111; x++) for (int z = 97; z < 111; z++)
            level.setBlockAndUpdate(new BlockPos(x,240,z), Blocks.SNOW_BLOCK.defaultBlockState());
        var visitor = new net.minecraft.server.level.ServerPlayer(server, level,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Observer"),
            net.minecraft.server.level.ClientInformation.createDefault());
        visitor.setPos(144, 241, 104);
        int[] count = new int[2];
        level.players().add(visitor);
        try {
            System.out.println("SURVEY sky darken " + level.getSkyDarken() + " sky " + level.canSeeSky(pos));
            for (int i = 0; i < 2000 && count[0] < 128; i++) {
                net.minecraft.world.level.NaturalSpawner.spawnCategoryForPosition(
                    net.minecraft.world.entity.MobCategory.MONSTER, level, chunk, pos,
                    (type, world, p, c) -> type == net.minecraft.world.entity.EntityTypes.CREEPER && c == chunk,
                    (mob, c) -> {
                        count[0]++;
                        var target = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) mob;
                        if (Variant.PACKED_ICE.id.equals(target.getAttached(CreeperDiversity.SKIN))) count[1]++;
                        mob.discard();
                    });
            }
        } finally {
            level.players().remove(visitor);
        }
        System.out.println("SURVEY natural snow creepers " + count[1] + "/" + count[0]);
        check(count[1] > 0 && count[1] < count[0], "both natural creeper types");
    }

    private static int scan(ServerLevel level, BoundingBox box) {
        int found = 0;
        var sites = new java.util.ArrayList<BlockPos>();
        var faces = new java.util.HashSet<net.minecraft.core.Direction>();
        for (var p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(p);
            if (!(state.getBlock() instanceof MimicBlock m) || !m.variant.isObsidian()) continue;
            check(m.matchesBase(state, level.getBlockState(p.below())), "structural base");
            if (level.dimension() == Level.END) {
                check(faces.add(state.getValue(MimicBlock.FACING)), "distinct spike sides");
                for (var site : sites) {
                    int dx = site.getX() - p.getX(), dz = site.getZ() - p.getZ();
                    check(dx * dx + dz * dz >= 16, "spike spacing");
                }
                sites.add(p.immutable());
            }
            check(level.getBlockTicks().hasScheduledTick(p, m), "wild structural tick");
            System.out.println("WILD " + level.dimension().identifier() + " " + p + " " + state);
            found++;
        }
        check(found <= (level.dimension() != Level.END ? 1 : box.getXSpan() >= 9 ? 3 : 2), "site cap");
        return found;
    }

    static void run(ServerLevel overworld) {
        natural(overworld);
        var server = overworld.getServer();
        var end = server.getLevel(Level.END);
        int pillars = 0, occupied = 0;
        for (var s : EndSpikeFeature.getSpikesForLevel(end)) {
            int x = s.getCenterX(), z = s.getCenterZ(), y = s.getHeight(), r = s.getRadius();
            end.getChunk(x >> 4, z >> 4);
            check(end.getBlockState(new BlockPos(x,y,z)).is(Blocks.BEDROCK), "pillar cap");
            int count = scan(end, new BoundingBox(x-r, 46, z-r, x+r, y, z+r));
            pillars += count;
            if (count > 0) occupied++;
        }
        System.out.println("SURVEY natural End spikes " + occupied + "/10, mimics " + pillars);
        check(pillars > occupied, "multiple ambushes on at least one spike");
        for (var s : EndSpikeFeature.getSpikesForLevel(end)) {
            int x = s.getCenterX(), z = s.getCenterZ(), y = s.getHeight(), r = s.getRadius();
            var center = new BlockPos(x, y, z);
            var feature = new EndSpikeFeature(java.util.List.of(s), true, java.util.Optional.of(new BlockPos(0,128,0)));
            feature.place(end, end.getChunkSource().getGenerator(), end.getRandom(), center);
            check(end.getBlockState(center).is(Blocks.BEDROCK), "rebuilt cap");
            scan(end, new BoundingBox(x-r, 46, z-r, x+r, y, z+r));
        }
        System.out.println("PASS rebuilt all ten spikes without duplicates");
        for (var level : java.util.List.of(overworld, server.getLevel(Level.NETHER))) {
            var seen = new HashSet<BlockPos>();
            int found = 0, portals = 0;
            for (int i = 0; i < 18; i++) {
                var p = level.findNearestMapStructure(StructureTags.RUINED_PORTAL,
                    new BlockPos((i % 6) * 880, 65, (i / 6) * 880), 80, false);
                if (p == null || !seen.add(p)) continue;
                for (var start : level.getChunkAt(p).getAllStarts().values()) {
                    for (var piece : start.getPieces()) if (piece instanceof RuinedPortalPiece portal) {
                        var box = portal.template().getBoundingBox(portal.placeSettings(), portal.templatePosition());
                        level.getChunkAt(box.getCenter());
                        portals++;
                        found += scan(level, box);
                    }
                }
            }
            System.out.println("SURVEY natural portals " + level.dimension().identifier() + " " + found + "/" + portals);
            check(found > 0, "wild portal");
        }
    }
}
