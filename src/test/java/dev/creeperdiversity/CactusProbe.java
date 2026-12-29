package dev.creeperdiversity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import static dev.creeperdiversity.Probe.check;

final class CactusProbe {
    static void survey(ServerLevel level) {
        // Select a desert interior, not the first sliver on a biome boundary.
        int cx = 0, cz = 0, best = 0;
        for (int x = -480; x <= 480; x += 16) for (int z = -480; z <= 480; z += 16) {
            if (!level.getUncachedNoiseBiome(x * 4, 18, z * 4).is(Biomes.DESERT)) continue;
            int score = 0;
            for (int dx = -16; dx <= 16; dx += 4) for (int dz = -16; dz <= 16; dz += 4)
                if (level.getUncachedNoiseBiome((x+dx)*4, 18, (z+dz)*4).is(Biomes.DESERT)) score++;
            if (score > best) {
                best = score;
                cx = x;
                cz = z;
            }
        }
        check(best > 0, "find desert");
        int[] n = new int[4];
        var flowers = new java.util.ArrayList<BlockPos>();
        for (int x = cx-16; x < cx+16; x++) for (int z = cz-16; z < cz+16; z++) {
            var chunk = level.getChunk(x,z);
            int before = n[0];
            chunk.findBlocks(s -> s.is(Variant.CACTUS.mimic()) || s.is(Blocks.CACTUS), (p,s) -> {
                if (!chunk.getBlockState(p.below()).is(Blocks.CACTUS)) return;
                var cap = chunk.getBlockState(p.above());
                if (!cap.isAir() && !cap.is(Blocks.CACTUS_FLOWER)) return;
                n[2]++;
                if (cap.is(Blocks.CACTUS_FLOWER)) n[3]++;
                if (!s.is(Variant.CACTUS.mimic())) return;
                n[0]++;
                if (cap.is(Blocks.CACTUS_FLOWER)) {
                    n[1]++;
                    flowers.add(p.immutable());
                }
                check(level.getBiome(p).is(Biomes.DESERT) && s.canSurvive(level, p)
                    && chunk.getBlockTicks().hasScheduledTick(p, s.getBlock()), "desert cactus");
                System.out.println("CACTUS_SITE " + p + " " + s.getValue(MimicBlock.FACING)
                    + " flower=" + cap.is(Blocks.CACTUS_FLOWER));
            });
            check(n[0]-before <= 1, "one per chunk");
        }
        System.out.println("SURVEY desert centered at chunk " + cx + "," + cz + " in 1024 chunks: "
            + n[0] + " mimics, " + n[1] + " flowering, " + n[2] + " tall cacti including " + n[3] + " in bloom");
        check(n[0] > n[1] && n[1] > 0, "wild cacti with and without flowers");
        var top = flowers.getFirst();
        var state = level.getBlockState(top);
        check(((CactusMimicBlock) state.getBlock()).awaken(state, level, top), "wild cactus awakens");
        var mobs = level.getEntities(EntityTypes.CREEPER, new AABB(top).inflate(3),
            e -> "cactus_flower".equals(((AttachmentTarget) e).getAttached(CreeperDiversity.CROWN)));
        check(mobs.size() == 1 && level.getBlockState(top.above()).isAir(), "wild flower transferred");
        System.out.println("PASS wild cactus flower transferred at " + top);
    }

    static void run(ServerLevel level) {
        var block = (CactusMimicBlock) Variant.CACTUS.mimic();
        var state = block.defaultBlockState();
        var stem = Blocks.CACTUS.defaultBlockState();
        var flower = Blocks.CACTUS_FLOWER.defaultBlockState();
        var top = new BlockPos(8, 176, 8);
        var air = Blocks.AIR.defaultBlockState();
        var box = new AABB(top).inflate(3);
        for (int height : new int[]{2, 3}) {
            var floor = top.below(height);
            level.setBlockAndUpdate(floor, Blocks.SAND.defaultBlockState());
            level.setBlockAndUpdate(floor.north(), Blocks.SAND.defaultBlockState());
            for (int i=1; i<height; i++) level.setBlockAndUpdate(floor.above(i), stem);
            level.setBlockAndUpdate(top, state);
            check(state.canSurvive(level, top) && !state.isRandomlyTicking()
                && state.getCollisionShape(level,top).bounds().equals(stem.getCollisionShape(level,top).bounds()),
                "stable cactus geometry");
            var victim = EntityTypes.CREEPER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            float health = victim.getHealth();
            block.entityInside(state, level, top, victim, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
            check(victim.getHealth() == health - 1, "cactus contact damage");
            victim.discard();
            check(flower.canSurvive(level,top.above()), "support real flower");
            level.setBlockAndUpdate(top.above(),flower);
            level.setBlockAndUpdate(top.north(),Blocks.WATER.defaultBlockState());
            check(!block.awaken(state,level,top) && level.getBlockState(top.above()) == flower, "no flower loss on failure");
            level.setBlockAndUpdate(top.north(),air);
            boolean blooming = height == 3;
            if (!blooming) level.setBlockAndUpdate(top.above(),air);
            check(block.awaken(state,level,top) && !block.awaken(state,level,top), "one ambush");
            check(level.getBlockState(top.above()).isAir() && level.getBlockState(top.below()).isAir()
                && level.getBlockState(top).isAir() && level.getEntities(EntityTypes.ITEM, box, e -> true).isEmpty(),
                "no duplicate flower item");
            if (height == 3) check(level.getBlockState(top.below(2)) == stem, "leave root");
            var mobs = level.getEntities(EntityTypes.CREEPER, box, e -> e.isAlive());
            check(mobs.size() == 1, "one cactus");
            var mob = mobs.getFirst();
            var data = (AttachmentTarget) mob;
            check("cactus".equals(data.getAttached(CreeperDiversity.SKIN)) && blooming ==
                "cactus_flower".equals(data.getAttached(CreeperDiversity.CROWN)), "sample current flower");
            if (blooming) {
                var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                    net.minecraft.util.ProblemReporter.DISCARDING,level.registryAccess());
                mob.saveWithoutId(out);
                var copy = EntityTypes.CREEPER.create(level,net.minecraft.world.entity.EntitySpawnReason.LOAD);
                copy.load(net.minecraft.world.level.storage.TagValueInput.create(
                    net.minecraft.util.ProblemReporter.DISCARDING,level.registryAccess(),out.buildResult()));
                check("cactus_flower".equals(((AttachmentTarget) copy).getAttached(CreeperDiversity.CROWN)), "saved flower");
                copy.discard();
            }
            mob.discard();
            level.setBlockAndUpdate(floor, air);
            level.setBlockAndUpdate(floor.north(), air);
        }
        level.setBlockAndUpdate(top.below(),air);
        level.setBlockAndUpdate(top,state);
        block.tick(state, level,top,level.getRandom());
        check(level.getBlockState(top).isAir(), "no floating mimic");
        System.out.println("PASS cactus geometry and contact damage, two heights, picked and saved flowers, no duplication, support loss");
    }
}
