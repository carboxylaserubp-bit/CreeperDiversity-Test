package dev.creeperdiversity;

import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.AABB;

public final class Probe {
    static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    public static void run() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var loader = FabricLoaderImpl.INSTANCE;
        loader.prepareModInit(Path.of("."), null);
        loader.invokeEntrypoints("main", ModInitializer.class, ModInitializer::onInitialize);
        BuiltInRegistries.bootStrap();
        Class.forName("net.fabricmc.fabric.impl.registry.sync.trackers.vanilla.BlockInitTracker")
            .getMethod("postFreeze").invoke(null);
        Class.forName("net.minecraft.client.renderer.entity.CreeperRenderer");
        dev.creeperdiversity.client.AssetTest.run();
        check(CreeperDiversity.MIMICS.size() == 25 && CreeperDiversity.LEAVES.size() == 14, "registry");
        var stone = CreeperDiversity.MIMICS.get(Blocks.STONE);
        check(stone.triggers(GameType.SURVIVAL, 36) && stone.triggers(GameType.CREATIVE, 0)
            && !stone.triggers(GameType.SURVIVAL, 36.01)
            && !stone.triggers(GameType.ADVENTURE, 0)
            && !stone.triggers(GameType.SPECTATOR, 0), "range and modes");
        System.out.println("PASS registry, renderer mixin, modes and radius");
        crowns();
        treeRates();
        var access = LevelStorageSource.createDefault(Path.of("worlds")).createAccess("probe");
        var server = GameTestServer.create(Thread.currentThread(), access,
            ServerPacksSource.createPackRepository(access), Optional.empty(), false, 1);
        var init = GameTestServer.class.getDeclaredMethod("initServer");
        init.setAccessible(true);
        init.invoke(server);
        if ("1".equals(System.getenv("CD_CACTUS_SURVEY"))) {
            CactusProbe.survey(server.overworld());
            return;
        }
        if ("1".equals(System.getenv("CD_STRUCTURE_SURVEY"))) {
            StructureSurvey.run(server.overworld());
            return;
        }
        generationProfiles(server.overworld());
        String region = System.getenv("CD_TREE_REGION");
        if (region != null && !region.isBlank()) {
            var coords = region.split(",");
            treeSurvey(server.overworld(), Integer.parseInt(coords[0]), Integer.parseInt(coords[1]));
            return;
        }
        iceFuses(server.overworld());
        if ("1".equals(System.getenv("CD_ICE_SURVEY"))) {
            iceSurvey(server.overworld());
            return;
        }
        grassColors(server.overworld());
        eggs(server.overworld());
        survey(server.overworld());
        canopySurvey(server.overworld());
        treeApproaches(server.overworld());
        saplings(server.overworld());
        exercise(server.overworld());
        snow(server.overworld());
        proximity(server.overworld());
        var data = server.getWorldData();
        var mode = data.getGameType();
        var difficulty = data.getDifficulty();
        try {
            data.setGameType(GameType.SURVIVAL);
            data.setDifficulty(Difficulty.EASY);
            var easy = generation(server.overworld());
            data.setDifficulty(Difficulty.NORMAL);
            var normal = generation(server.overworld());
            data.setDifficulty(Difficulty.HARD);
            var hard = generation(server.overworld());
            data.setGameType(GameType.CREATIVE);
            var creative = generation(server.overworld());
            check(normal.containsAll(easy) && hard.containsAll(normal)
                && easy.size() < normal.size() && normal.size() < hard.size()
                && creative.equals(normal), "cave sites by game mode and difficulty");
            System.out.println("PASS cave placements easy=" + easy.size() + " normal=" + normal.size()
                + " hard=" + hard.size() + " creative-hard=" + creative.size());
        } finally {
            data.setGameType(mode);
            data.setDifficulty(difficulty);
        }
        iceWalls(server.overworld());
        WinterProbe.run(server.overworld());
        CactusProbe.run(server.overworld());
        System.out.println("PASS CreeperDiversity");
    }

    private static void treeRates() {
        check(TreeGeneration.denominator(Biomes.FOREST) == 100 && TreeGeneration.denominator(Biomes.SAVANNA) == 100,
            "open forest rate");
        check(TreeGeneration.denominator(Biomes.BIRCH_FOREST) == 150 && TreeGeneration.denominator(Biomes.SNOWY_TAIGA) == 150,
            "middle rate");
        for (var key : java.util.List.of(Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DARK_FOREST, Biomes.PALE_GARDEN,
                Biomes.MANGROVE_SWAMP, Biomes.JUNGLE, Biomes.THE_VOID))
            check(TreeGeneration.denominator(key) == 200, "dense or fallback rate " + key);
        for (int rate : new int[]{100, 150, 200}) {
            int easy = 0, normal = 0, hard = 0;
            for (int ticket = 0; ticket < 600; ticket++) {
                boolean a = GenerationRates.EASY.tree(ticket, rate);
                boolean b = GenerationRates.NORMAL.tree(ticket, rate);
                boolean c = GenerationRates.HARD.tree(ticket, rate);
                boolean legacy = rate == 150 ? ticket % 200 == 0 || ticket == 100 : ticket % rate == 0;
                check((!legacy || a) && (!a || b) && (!b || c), "nested tree tickets incl. 0.5.1");
                if (a) easy++;
                if (b) normal++;
                if (c) hard++;
            }
            check(easy == (rate == 100 ? 10 : rate == 150 ? 6 : 4) && normal == 2 * easy
                && hard == (rate == 100 ? 24 : rate == 150 ? 16 : 10), "exact wild rates " + rate);
        }
        check(TreeGeneration.GROWN == 2000, "sapling rate");
        System.out.println("PASS biome groups, nested wild rates and natural saplings");
    }

    private static void generationProfiles(ServerLevel level) {
        var data = level.getServer().getWorldData();
        var previousMode = data.getGameType();
        var previousDifficulty = level.getDifficulty();
        try {
            for (var mode : GameType.values()) for (var difficulty : Difficulty.values()) {
                data.setGameType(mode);
                data.setDifficulty(difficulty);
                var profile = GenerationRates.forWorld(level);
                int tier = mode != GameType.SURVIVAL ? 2 : switch (difficulty) {
                    case EASY, PEACEFUL -> 1;
                    case NORMAL -> 2;
                    case HARD -> 3;
                };
                int caves = 0;
                for (int t = 0; t < 16; t++) {
                    if (profile.cave(t)) caves++;
                    if (tier == 2) check(profile.cave(t) == (t % 8 == 0), "legacy normal caves");
                }
                check(profile.iceTickets == tier && caves == tier, "world mode " + mode + "/" + difficulty);
            }
        } finally {
            data.setGameType(previousMode);
            data.setDifficulty(previousDifficulty);
        }
        System.out.println("PASS world modes x difficulty, ice and cave rates, default restored");
    }

    private static void crowns() {
        check(GrassCrown.byId("fern") == GrassCrown.FERN && GrassCrown.byId(null) == GrassCrown.SHORT_GRASS,
            "crown id fallback");
        for (String biome : new String[]{"old_growth_pine_taiga", "bamboo_jungle", "meadow", "flower_forest",
            "savanna_plateau", "mangrove_swamp", "cherry_grove", "pale_garden", "plains", "dark_forest"}) {
            var allowed = GrassCrown.choicesFor(biome);
            for (long seed = 0; seed < 128; seed++) {
                var picked = GrassCrown.pick(biome, net.minecraft.util.RandomSource.create(seed));
                check(allowed.contains(picked), "biome pool " + biome + " -> " + picked.id);
            }
        }
        check(GrassCrown.choicesFor("deep_dark").equals(java.util.List.of(GrassCrown.SHORT_GRASS))
            && GrassCrown.pick("unknown:biome", net.minecraft.util.RandomSource.create(1)) == GrassCrown.SHORT_GRASS,
            "crown default");
        var seen = new java.util.HashSet<GrassCrown>();
        for (long seed = 0; seed < 128; seed++)
            seen.add(GrassCrown.pick("flower_forest", net.minecraft.util.RandomSource.create(seed)));
        check(seen.size() >= 8 && seen.contains(GrassCrown.RED_TULIP) && seen.contains(GrassCrown.LILY_OF_THE_VALLEY),
            "flower forest variety");
        System.out.println("PASS grass crowns: " + GrassCrown.values().length + " styles, biome pools, legacy fallback");
    }

    private static void iceFuses(ServerLevel level) {
        class Listener extends net.minecraft.world.entity.monster.Creeper {
            net.minecraft.sounds.SoundEvent event;
            float pitch;
            int calls;
            Listener() {
                super(EntityTypes.CREEPER, level);
                setNoAi(true);
                setPos(8.5, 201, 8.5);
                setNoGravity(true);
            }
            @Override public void playSound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
                event = sound;
                this.pitch = pitch;
                calls++;
            }
        }
        var vanilla = new Listener();
        vanilla.setSwellDir(1);
        vanilla.tick();
        vanilla.tick();
        check(vanilla.calls == 1 && vanilla.event == net.minecraft.sounds.SoundEvents.CREEPER_PRIMED
            && vanilla.pitch == .5f, "vanilla warning unchanged");
        var ice = new Listener();
        ((AttachmentTarget) ice).setAttached(CreeperDiversity.SKIN, Variant.PACKED_ICE.id);
        var events = new java.util.HashSet<String>();
        for (int i = 0; i < 128; i++) {
            ice.setSwellDir(1);
            ice.tick();
            ice.tick();
            var id = BuiltInRegistries.SOUND_EVENT.getKey(ice.event);
            check(ice.calls == i+1 && ice.pitch == 1 && ice.getSwelling(1) == vanilla.getSwelling(1)
                && id.getNamespace().equals(CreeperDiversity.ID) && id.getPath().matches("entity[.]packed_ice_creeper[.]prime_[0-4]"),
                "one complete recording per ignition");
            events.add(id.getPath());
            ice.setSwellDir(-1);
            ice.tick();
            ice.tick();
        }
        check(events.size() == 5, "five ice warnings");
        var stone = new Listener();
        ((AttachmentTarget) stone).setAttached(CreeperDiversity.SKIN, Variant.STONE.id);
        stone.ignite();
        stone.tick();
        check(stone.event == vanilla.event && stone.pitch == vanilla.pitch, "stone warning unchanged");
        System.out.println("PASS five ice warnings in 128 re-ignitions, one per fuse, vanilla fuse timing and non-ice hiss");
    }

    private static void iceWalls(ServerLevel level) {
        var biomes = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var ice = (MimicBlock) Variant.PACKED_ICE.mimic();
        var cold = java.util.List.of(Biomes.FROZEN_PEAKS, Biomes.FROZEN_OCEAN, Biomes.DEEP_FROZEN_OCEAN, Biomes.ICE_SPIKES);
        int hits = 0;
        for (var key : cold) check(IceGeneration.eligible(biomes.getOrThrow(key)), "ice biome " + key);
        for (var key : java.util.List.of(Biomes.OCEAN, Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.DEEP_DARK))
            check(!IceGeneration.eligible(biomes.getOrThrow(key)), "no ice in " + key);
        for (int i = 0; i < 96; i++) {
            var pos = new net.minecraft.world.level.ChunkPos(300+i, 200);
            var chunk = new net.minecraft.world.level.chunk.LevelChunk(level, pos);
            var top = new BlockPos(pos.getBlockX(8), 128, pos.getBlockZ(8));
            var front = top.north().below();
            var packed = Blocks.PACKED_ICE.defaultBlockState();
            for (var p : java.util.List.of(top, top.below(), top.below(2), front.below(), front.north().below()))
                chunk.setBlockState(p, packed, Block.UPDATE_SKIP_ON_PLACE);
            chunk.fillBiomesFromNoise((x,y,z) -> biomes.getOrThrow(Biomes.PLAINS));
            CreeperDiversity.generate(level, chunk, true);
            check(chunk.getBlockState(top).is(Blocks.PACKED_ICE), "never place ice via rock roll");
            var frozen = biomes.getOrThrow(cold.get(i % cold.size()));
            chunk.fillBiomesFromNoise((x,y,z) -> frozen);
            CreeperDiversity.generate(level, chunk, false);
            check(chunk.getBlockState(top).is(Blocks.PACKED_ICE), "no retroactive ice");
            for (var obstruction : java.util.List.of(Blocks.WATER.defaultBlockState(), Blocks.POWDER_SNOW.defaultBlockState(),
                    Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 2))) {
                chunk.setBlockState(front, obstruction, Block.UPDATE_SKIP_ON_PLACE);
                IceGeneration.generate(level, chunk);
                check(chunk.getBlockState(top).is(Blocks.PACKED_ICE), "ice blocked by " + obstruction);
            }
            chunk.setBlockState(front, Blocks.SNOW.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            IceGeneration.generate(level, chunk);
            var state = chunk.getBlockState(top);
            if (state.is(ice)) {
                check(state.getValue(MimicBlock.FACING) == Direction.NORTH && chunk.getBlockTicks().hasScheduledTick(top, ice),
                    "ice direction and tick");
                hits++;
            }
        }
        int expected = 0;
        for (int i = 0; i < 96; i++) {
            long key = new net.minecraft.world.level.ChunkPos(300+i, 200).pack();
            if (new java.util.SplittableRandom(level.getSeed() ^ key ^ 0x735c8c8fd12039b7L).nextInt(8) < 2) expected++;
        }
        check(hits == expected, "normal ice wall rate");
        System.out.println("PASS simulated ice walls " + hits + "/96, thin snow, obstructions, existing chunks and biome restrictions");
    }

    private static void iceSurvey(ServerLevel level) {
        var center = level.findClosestBiome3d(IceGeneration::eligible, new BlockPos(0, 72, 0), 5000, 32, 32);
        check(center != null, "icy region");
        int cx = center.getFirst().getX() >> 4, cz = center.getFirst().getZ() >> 4;
        System.out.println("ICE center " + center.getFirst() + " " + center.getSecond().unwrapKey().orElseThrow());
        int[] total = {0};
        for (int x = cx-12; x < cx+12; x++) for (int z = cz-12; z < cz+12; z++) {
            var chunk = level.getChunk(x,z);
            int before = total[0];
            chunk.findBlocks(s -> s.is(Variant.PACKED_ICE.mimic()), (pos, state) -> {
                var face = state.getValue(MimicBlock.FACING);
                check(chunk.getBlockState(pos.below()).is(Blocks.PACKED_ICE)
                    && ((MimicBlock) state.getBlock()).hasExit(chunk, pos, face)
                    && chunk.getBlockTicks().hasScheduledTick(pos, state.getBlock()), "wild ice site");
                total[0]++;
                System.out.println("ICE_SITE " + pos + " " + face + " " + level.getBiome(pos).unwrapKey().orElseThrow());
            });
            check(total[0] - before <= 1, "one ice per chunk");
        }
        check(total[0] > 0, "natural packed ice");
        System.out.println("SURVEY packed ice " + total[0] + " in 576 chunks");
    }

    // This process never loads the colormap either, exactly like a dedicated server.
    private static void grassColors(ServerLevel level) {
        var biomes = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var dark = biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.DARK_FOREST).value();
        var plains = biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).value();
        var pale = biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PALE_GARDEN).value();
        var pos = new BlockPos(8, 64, 8);
        check(net.minecraft.world.level.GrassColor.getDefaultColor() == 0, "colormap absent");
        check(GrassCrown.grassColor(plains, pos) == GrassCrown.DEFAULT_COLOR, "server plains colour");
        check(GrassCrown.grassColor(dark, pos) == 0x5c7831, "server dark forest colour "
            + Integer.toHexString(GrassCrown.grassColor(dark, pos)));
        check(GrassCrown.grassColor(pale, pos) == 0x778272, "server pale garden colour");
        var map = new int[65536];
        java.util.Arrays.fill(map, 0xff79c05a);
        net.minecraft.world.level.GrassColor.init(map);
        try {
            check(GrassCrown.grassColor(plains, pos) == 0x79c05a, "client plains colour");
            check(GrassCrown.grassColor(dark, pos) == (dark.getGrassColor(8.5, 8.5) & 0xffffff), "client dark forest colour");
        } finally {
            net.minecraft.world.level.GrassColor.init(new int[65536]);
        }
        System.out.println("PASS grass colours with and without the client colormap");
    }

    private static void eggs(ServerLevel level) {
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(CreeperDiversity.TAB);
        tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
            level.enabledFeatures(), true, level.registryAccess()));
        check(tab.getDisplayItems().size() == 80, "creative tab");
        check(net.minecraft.world.item.SpawnEggItem.byId(EntityTypes.CREEPER).orElseThrow().value()
            == Items.CREEPER_SPAWN_EGG, "vanilla egg lookup unchanged");
        var pos = new BlockPos(8, 160, 8);
        level.getChunkAt(pos);
        for (var variant : Variant.values()) {
            var stack = new ItemStack(CreeperDiversity.EGGS.get(variant.material));
            var mimic = variant.mimic();
            check(tab.contains(stack) && tab.contains(new ItemStack(mimic)), "tab entry " + variant.id);
            var type = net.minecraft.world.item.SpawnEggItem.getType(stack);
            check(type == EntityTypes.CREEPER, "egg type");
            var mob = type.spawn(level, stack, null, pos, net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE, false, false);
            check(mob != null && variant.id.equals(((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN)),
                "egg attachment " + variant.id);
            if (variant == Variant.GRASS) check(GrassCrown.SHORT_GRASS.id.equals(
                ((AttachmentTarget) mob).getAttached(CreeperDiversity.CROWN))
                && Integer.valueOf(GrassCrown.DEFAULT_COLOR).equals(((AttachmentTarget) mob).getAttached(CreeperDiversity.GRASS_COLOR)),
                "egg default crown");
            mob.discard();
        }
        System.out.println("PASS 80 creative entries, 40 egg spawns and vanilla lookup");
    }

    private static void survey(ServerLevel level) {
        int[] found = new int[5];
        int refs = 0, starts = 0;
        for (int x = 12; x < 24; x++) for (int z = 12; z < 24; z++) {
            var chunk = level.getChunk(x, z);
            if (!chunk.getAllReferences().isEmpty()) refs++;
            if (!chunk.getAllStarts().isEmpty()) starts++;
            int before = found[0], grassy = found[3];
            chunk.findBlocks(s -> s.getBlock() instanceof MimicBlock, (pos, state) -> {
                if (((MimicBlock) state.getBlock()).variant == Variant.CACTUS
                        || ((MimicBlock) state.getBlock()).variant == Variant.PACKED_ICE
                        || ((MimicBlock) state.getBlock()).variant.isObsidian()) return;
                if (((MimicBlock) state.getBlock()).variant.isLog()) {
                    found[4]++;
                    check(chunk.getBlockTicks().hasScheduledTick(pos, state.getBlock()), "natural log tick");
                    System.out.println("TREE " + pos + " " + state);
                    return;
                }
                if (state.getBlock() == CreeperDiversity.MIMICS.get(Blocks.GRASS_BLOCK)) {
                    found[3]++;
                    check(chunk.getBlockState(pos.below()).is(Blocks.DIRT), "natural turf base");
                    check(chunk.getBlockTicks().hasScheduledTick(pos, state.getBlock()), "natural turf tick");
                    return;
                }
                found[0]++;
                var front = pos.relative(state.getValue(MimicBlock.FACING));
                if (chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                        front.getX() & 15, front.getZ() & 15) > pos.getY()) found[1]++;
                if (chunk.getBlockState(front.below(2)).isFaceSturdy(chunk, front.below(2), Direction.UP)) found[2]++;
                check(chunk.getBlockTicks().hasScheduledTick(pos, state.getBlock()), "natural tick");
            });
            check(found[0] - before <= 1 && found[3] - grassy <= 1, "one per natural chunk");
        }
        check(found[4] > 0, "natural tree on fixed terrain");
        check(found[0] > 0 && found[1] > 0 && found[2] == found[0], "walkable natural caves");
        System.out.println("SURVEY seed " + level.getSeed() + " 144 chunks, total " + found[0]
            + ", covered " + found[1] + ", walkable " + found[2] + ", grass " + found[3] + ", trees " + found[4] + ", refs " + refs + ", starts " + starts);
    }

    // Run in a fresh test world per sample. Count completed terrain, not placement attempts.
    private static void treeSurvey(ServerLevel level, int x0, int z0) {
        int[] n = new int[6];
        var biomes = new java.util.TreeMap<String, Integer>();
        for (int x = x0; x < x0 + 32; x++) for (int z = z0; z < z0 + 32; z++) {
            var chunk = level.getChunk(x, z);
            var center = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                new BlockPos(x * 16 + 8, 0, z * 16 + 8));
            biomes.merge(level.getBiome(center).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
            chunk.findBlocks(s -> s.getBlock() instanceof MimicBlock || s.getBlock() instanceof LeafMimicBlock, (pos, state) -> {
                var block = state.getBlock();
                if (block instanceof LeafMimicBlock || block instanceof LogMimicBlock) {
                    boolean leaf = block instanceof LeafMimicBlock;
                    boolean clear = leaf ? LeafMimicBlock.landing(chunk, pos) != null
                        : ((LogMimicBlock) block).matchesBase(state, level.getBlockState(pos.below()))
                            && ((LogMimicBlock) block).hasExit(level, pos, state.getValue(MimicBlock.FACING));
                    n[leaf ? 2 : 0]++;
                    if (clear) n[leaf ? 3 : 1]++;
                    System.out.printf("SITE %d %d %d %s %s %s %s%n", pos.getX(), pos.getY(), pos.getZ(),
                        leaf ? "leaf" : "log", clear, BuiltInRegistries.BLOCK.getKey(block),
                        level.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath());
                } else if (block instanceof GrassMimicBlock) n[4]++;
                else if (block == CreeperDiversity.AIR_FACE) throw new AssertionError("wild air face");
                else if (block instanceof MimicBlock m && !m.variant.isObsidian() && m.variant != Variant.CACTUS && m.variant != Variant.PACKED_ICE) n[5]++;
            });
        }
        System.out.println("SURFACE " + biomes);
        System.out.printf("TREE_AB seed=%d origin=%d,%d chunks=1024 wild=%s logs=%d open=%d leaves=%d clear=%d grass=%d rocks=%d%n",
            level.getSeed(), x0, z0, TreeGeneration.CONTROL_RATE == 0 ? "biome" : "1/" + TreeGeneration.CONTROL_RATE,
            n[0], n[1], n[2], n[3], n[4], n[5]);
    }

    private static void canopySurvey(ServerLevel level) {
        int[] found = {0}, clear = {0};
        for (int x = -12; x < 12; x++) for (int z = -12; z < 12; z++) {
            var chunk = level.getChunk(x,z);
            chunk.findBlocks(s -> s.getBlock() instanceof LeafMimicBlock, (pos, state) -> {
                check(!state.getValue(LeafMimicBlock.PERSISTENT) && !state.getValue(LeafMimicBlock.WATERLOGGED)
                    && chunk.getBlockTicks().hasScheduledTick(pos, state.getBlock()), "wild canopy tick and properties");
                var landing = LeafMimicBlock.landing(chunk, pos);
                if (landing != null) clear[0]++;
                System.out.println("CANOPY " + pos + " " + state + " ground " + landing);
                found[0]++;
            });
        }
        check(clear[0] > 0, "at least one natural canopy with a clear landing in fixed-seed forest");
        System.out.println("SURVEY natural canopy " + found[0] + " in 576 chunks, clear " + clear[0]);
    }

    private static void snow(ServerLevel level) {
        var grass = CreeperDiversity.MIMICS.get(Blocks.GRASS_BLOCK);
        var snowy = net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY;
        var layers = net.minecraft.world.level.block.SnowLayerBlock.LAYERS;
        var top = new BlockPos(6, 141, 6);
        var feet = top.below().north();
        var thin = Blocks.SNOW.defaultBlockState();
        var turf = grass.defaultBlockState();
        check(!turf.getValue(snowy), "old turf defaults to bare");
        level.setBlockAndUpdate(top.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(top, turf);
        level.setBlockAndUpdate(top.above(), thin);
        check(level.getBlockState(top).getValue(snowy), "fresh snowfall");
        level.setBlockAndUpdate(top.above(), Blocks.AIR.defaultBlockState());
        check(level.getBlockState(top) == turf, "shovel or thaw");
        level.setBlockAndUpdate(top.above(), thin.setValue(layers, 3));
        var covered = level.getBlockState(top);
        level.setBlockAndUpdate(feet.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(feet, thin.setValue(layers, 2));
        check(!grass.awaken(covered, level, top), "thick snow blocks exit");
        level.setBlockAndUpdate(feet, Blocks.POWDER_SNOW.defaultBlockState());
        check(!grass.awaken(covered, level, top), "powder snow blocks exit");
        level.setBlockAndUpdate(feet, thin);
        check(!grass.awaken(turf, level, top), "stale bare turf tick");
        check(grass.awaken(covered, level, top), "thin snow at exit");
        check(level.getBlockState(top.above()).isAir() && level.getBlockState(feet) == thin,
            "only unsupported snow removed");
        var mobs = level.getEntities(EntityTypes.CREEPER, new AABB(top).inflate(2), e -> e.isAlive());
        check(mobs.size() == 1, "one snowy creeper");
        var mob = mobs.getFirst();
        var saved = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
            net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
        mob.saveWithoutId(saved);
        var copy = EntityTypes.CREEPER.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
        copy.load(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
        check(GrassCrown.SNOW.id.equals(((AttachmentTarget) copy).getAttached(CreeperDiversity.CROWN)),
            "persistent snow cap");
        mob.discard();
        System.out.println("PASS snow placement, thaw, exit collision, ambush and saved cap");
    }

    private static void proximity(ServerLevel level) {
        var server = level.getServer();
        server.getWorldData().setDifficulty(Difficulty.NORMAL);
        var rules = level.getGameRules();
        rules.set(GameRules.SPAWN_MOBS, true, server);
        rules.set(GameRules.SPAWN_MONSTERS, true, server);
        class Visitor extends net.minecraft.server.level.ServerPlayer {
            GameType mode;
            Visitor() {
                super(level.getServer(), level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Probe"),
                    net.minecraft.server.level.ClientInformation.createDefault());
            }
            @Override public GameType gameMode() { return mode == null ? GameType.SURVIVAL : mode; }
        }
        var visitor = new Visitor();
        visitor.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),
            new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), visitor,
            net.minecraft.server.network.CommonListenerCookie.createInitial(visitor.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
        };
        var top = new BlockPos(8, 128, 8);
        var block = CreeperDiversity.MIMICS.get(Blocks.STONE);
        var state = block.defaultBlockState();
        level.setBlockAndUpdate(top.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(top, state);
        Runnable tick = () -> block.tick(state, level, top, level.getRandom());
        tick.run();
        check(level.getBlockState(top) == state, "no player");
        level.players().add(visitor);
        try {
            var face = CreeperDiversity.AIR_FACE;
            var at = new BlockPos(7, 191, 7);
            var mask = face.defaultBlockState();
            var gap = Blocks.CAVE_AIR.defaultBlockState();
            check(!CreeperDiversity.MIMICS.containsKey(Blocks.AIR) && !mask.isAir(), "no air generation");
            check(mask.getCollisionShape(level, at).isEmpty() && !mask.getShape(level, at).isEmpty(), "passable removable face");
            level.setBlockAndUpdate(at, mask);
            level.setBlockAndUpdate(at.below(2), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.GLASS.defaultBlockState());
            Runnable approach = () -> face.tick(mask, level, at, level.getRandom());
            visitor.setPos(7.5, 190, 4.5);
            approach.run();
            check(level.getBlockState(at) == mask, "do not consume adjacent blocks");
            level.setBlockAndUpdate(at.below(), gap);
            visitor.mode = GameType.CREATIVE;
            approach.run();
            check(level.getBlockState(at) == mask, "creative setup");
            visitor.mode = GameType.SURVIVAL;
            visitor.setPos(7.5, 190, 9.5);
            approach.run();
            check(level.getBlockState(at) == mask, "back of air face");
            visitor.setPos(7.5, 190, 4.5);
            level.setBlockAndUpdate(at.north(2), Blocks.GLASS.defaultBlockState());
            approach.run();
            check(level.getBlockState(at) == mask, "obstructed air face");
            level.setBlockAndUpdate(at.north(2), Blocks.AIR.defaultBlockState());
            approach.run();
            var ghosts = level.getEntities(EntityTypes.CREEPER, new AABB(at).inflate(3), e -> e.isAlive());
            check(ghosts.size() == 1 && level.getBlockState(at).isAir() && level.getBlockState(at.below()) == gap
                && "air".equals(((AttachmentTarget) ghosts.getFirst()).getAttached(CreeperDiversity.SKIN)), "air conversion");
            ghosts.getFirst().discard();
            System.out.println("PASS manual air face, creative setup, backing, glass, air preservation and survival trigger");
            leaves(level, visitor);
            groundCover(level, visitor);
            logs(level, visitor);
            visitor.setPos(8.5, 128.5, 2.49);
            tick.run();
            check(level.getBlockState(top) == state, "outside 6");
            visitor.setPos(8.5, 128.5, 11.5);
            tick.run();
            check(level.getBlockState(top) == state, "behind face");
            visitor.setPos(8.5, 128.5, 2.5);
            var barrier = top.relative(Direction.NORTH, 3);
            level.setBlockAndUpdate(barrier, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(barrier.above(), Blocks.STONE.defaultBlockState());
            tick.run();
            check(level.getBlockState(top) == state, "blocked line of sight");
            level.setBlockAndUpdate(barrier, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(barrier.above(), Blocks.AIR.defaultBlockState());
            visitor.mode = GameType.SPECTATOR;
            tick.run();
            check(level.getBlockState(top) == state, "spectator");
            visitor.mode = GameType.ADVENTURE;
            tick.run();
            check(level.getBlockState(top) == state, "adventure");
            visitor.mode = GameType.SURVIVAL;
            server.getWorldData().setDifficulty(Difficulty.PEACEFUL);
            tick.run();
            check(level.getBlockState(top) == state, "peaceful");
            server.getWorldData().setDifficulty(Difficulty.NORMAL);
            rules.set(GameRules.SPAWN_MONSTERS, false, server);
            tick.run();
            check(level.getBlockState(top) == state, "monsters disabled");
            rules.set(GameRules.SPAWN_MONSTERS, true, server);
            visitor.setPos(8.5, 127, 5.5);
            var warning = net.minecraft.world.level.block.state.properties.BlockStateProperties.TRIGGERED;
            var roof = top.north().above(2);
            for (var variant : java.util.List.of(Variant.OAK, Variant.STONE, Variant.DEEPSLATE,
                    Variant.OBSIDIAN, Variant.CRYING_OBSIDIAN)) {
                var mimic = (WarnedMimicBlock) variant.mimic();
                var idle = mimic.defaultBlockState();
                var lower = variant.base.defaultBlockState();
                level.setBlockAndUpdate(roof, (variant.isLog() ? Blocks.OAK_LEAVES : Blocks.STONE).defaultBlockState());
                level.setBlockAndUpdate(top.below(), lower);
                level.setBlockAndUpdate(top, idle);
                Runnable poll = () -> mimic.tick(level.getBlockState(top), level, top, level.getRandom());
                poll.run();
                check(level.getBlockState(top) == idle.setValue(warning, true), "warning " + variant);
                visitor.setPos(8.5, 127, .5);
                poll.run();
                check(level.getBlockState(top) == idle && level.getBlockState(top.below()) == lower, "retreat " + variant);
                visitor.setPos(8.5, 127, 5.5);
                poll.run();
                level.setBlockAndUpdate(top.north(), Blocks.GLASS.defaultBlockState());
                poll.run();
                check(level.getBlockState(top) == idle, "blocked warning " + variant);
                level.setBlockAndUpdate(top.north(), Blocks.AIR.defaultBlockState());
                poll.run();
                check(level.getBlockState(top) == idle.setValue(warning, true), "rearm " + variant);
                poll.run();
                check(level.getBlockState(top).isAir() && level.getBlockState(top.below()).isAir(), "wake " + variant);
            }
            level.setBlockAndUpdate(roof, Blocks.AIR.defaultBlockState());
            // Clear older tree fixtures above this column for the open-sky control.
            for (int y = roof.getY() + 1; y <= level.getMaxY(); y++)
                level.setBlockAndUpdate(new BlockPos(roof.getX(), y, roof.getZ()), Blocks.AIR.defaultBlockState());
            visitor.setPos(8.5, 128.5, 2.5);
            System.out.println("PASS covered rock and low canopy warning, retreat, obstruction, rearm and wake");
            for (var mode : new GameType[]{GameType.SURVIVAL, GameType.CREATIVE}) {
                visitor.mode = mode;
                level.setBlockAndUpdate(top.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(top, state);
                tick.run();
                check(level.getBlockState(top).isAir(), mode + " 6-block boundary");
            }
            var grass = CreeperDiversity.MIMICS.get(Blocks.GRASS_BLOCK);
            var turf = grass.defaultBlockState();
            visitor.mode = GameType.SURVIVAL;
            level.setBlockAndUpdate(top.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(top, turf);
            level.setBlockAndUpdate(top.above(), Blocks.SHORT_GRASS.defaultBlockState());
            check(level.getBlockState(top.above()).canSurvive(level, top.above()), "short grass support");
            check(!turf.isRandomlyTicking(), "no grass spread");
            visitor.setPos(8.5, 128.5, 3.49);
            grass.tick(turf, level, top, level.getRandom());
            check(level.getBlockState(top) == turf, "outside 5");
            visitor.setPos(8.5, 128.5, 3.5);
            grass.tick(turf, level, top, level.getRandom());
            check(level.getBlockState(top).isAir() && level.getBlockState(top.below()).isAir()
                    && level.getBlockState(top.above()).isAir(), "grass 5-block edge and plant removal");
        } finally {
            level.players().remove(visitor);
        }
        System.out.println("PASS proximity, game modes, difficulty and monster rule");
        var gate = new BlockPos(8, 254, 8);
        var box = new net.minecraft.world.level.levelgen.structure.BoundingBox(4, 250, 4, 12, 256, 12);
        var retreat = gate.north(3).below(2);
        var loot = gate.north(2).east().below();
        level.setBlockAndUpdate(retreat, Blocks.NETHERRACK.defaultBlockState());
        check(ObsidianGeneration.approachWeight(level, box, gate, Direction.NORTH) == 2, "plain side");
        for (var treasure : java.util.List.of(Blocks.CHEST, Blocks.GOLD_BLOCK)) {
            level.setBlockAndUpdate(loot, treasure.defaultBlockState());
            check(ObsidianGeneration.approachWeight(level, box, gate, Direction.NORTH) == 3, "loot side");
        }
        level.setBlockAndUpdate(retreat, Blocks.MAGMA_BLOCK.defaultBlockState());
        check(ObsidianGeneration.approachWeight(level, box, gate, Direction.NORTH) == 2, "unsafe escape");
        System.out.println("PASS portal approach weights and retreat safety");
    }

    private static void treeApproaches(ServerLevel level) {
        var feet = new BlockPos(8, 212, 8);
        var side = Direction.NORTH;
        for (int i = 1; i <= 3; i++) {
            level.setBlockAndUpdate(feet.relative(side, i).below(), Blocks.DIRT.defaultBlockState());
            check(TreeGeneration.approach(level, feet, side) == i, "supported tree approach " + i);
        }
        level.setBlockAndUpdate(feet.north(), Blocks.LEAF_LITTER.defaultBlockState());
        check(TreeGeneration.approach(level, feet, side) == 3, "leaf litter on approach");
        level.setBlockAndUpdate(feet.north(2).above(), Blocks.STONE.defaultBlockState());
        check(TreeGeneration.approach(level, feet, side) == 1, "low ceiling on approach");
        level.setBlockAndUpdate(feet.north(), Blocks.WATER.defaultBlockState());
        check(TreeGeneration.approach(level, feet, side) == 0, "wet tree approach");
        for (int i = 1; i <= 3; i++) for (int y = 1; y >= -1; y--)
            level.setBlockAndUpdate(feet.relative(side, i).above(y), Blocks.AIR.defaultBlockState());
        System.out.println("PASS tree approaches, footing, low ceiling, litter and water");
    }

    private static void saplings(ServerLevel level) {
        var sapling = (net.minecraft.world.level.block.SaplingBlock) Blocks.BIRCH_SAPLING;
        var state = sapling.defaultBlockState().setValue(net.minecraft.world.level.block.SaplingBlock.STAGE, 1);
        for (boolean bonemeal : new boolean[]{false, true}) {
            var pos = new BlockPos(8, bonemeal ? 220 : 195, 8);
            level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(pos, state);
            var rng = net.minecraft.util.RandomSource.create(95);
            if (bonemeal) {
                sapling.performBonemeal(level, rng, pos, state,
                    net.minecraft.world.level.block.BonemealSource.INTERACTION);
            } else {
                for (int i = 0; i < 100 && level.getBlockState(pos).is(sapling); i++)
                    state.randomTick(level, pos, rng);
            }
            check(level.getBlockState(pos).is(Blocks.BIRCH_LOG), "birch growth, bonemeal=" + bonemeal);
            check(!TreeGeneration.SAPLING.isBound(), "growth scope cleared");
            if (bonemeal) check(level.getBlockState(pos.above()).is(Blocks.BIRCH_LOG), "safe bonemeal");
        }
        System.out.println("PASS random tick sapling growth and bonemeal");
    }

    private static void leaves(ServerLevel level, net.minecraft.server.level.ServerPlayer visitor) {
        var pos = new BlockPos(8, 175, 8);
        var floor = pos.below(5);
        var silk = new ItemStack(Items.DIAMOND_HOE);
        silk.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
        for (var mimic : CreeperDiversity.LEAVES.values()) {
            var state = mimic.defaultBlockState().setValue(LeafMimicBlock.PERSISTENT, true);
            check(state.is(BlockTags.LEAVES) && state.is(BlockTags.MINEABLE_WITH_HOE), "leaf tags");
            for (var stack : new ItemStack[]{silk, new ItemStack(Items.SHEARS)}) {
                var drops = Block.getDrops(state, level, pos, null, null, stack);
                check(drops.size() == 1 && drops.getFirst().is(mimic.variant.material.asItem()), "leaf loot " + mimic.variant);
            }
        }
        var oak = CreeperDiversity.LEAVES.get(Blocks.OAK_LEAVES);
        var state = oak.defaultBlockState().setValue(LeafMimicBlock.PERSISTENT, true);
        var triggered = net.minecraft.world.level.block.state.properties.BlockStateProperties.TRIGGERED;
        var dirt = Blocks.DIRT.defaultBlockState();
        var air = Blocks.AIR.defaultBlockState();
        level.setBlockAndUpdate(floor, Blocks.LAVA.defaultBlockState());
        check(LeafMimicBlock.landing(level,pos) == null, "lava");
        level.setBlockAndUpdate(floor, air);
        check(LeafMimicBlock.landing(level,pos) == null, "deep pit");
        level.setBlockAndUpdate(floor, dirt);
        var natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeafMimicBlock.DISTANCE, 1);
        var random = new java.util.SplittableRandom(17);
        var leaves = java.util.Set.of(pos);
        for (var rejected : new net.minecraft.world.level.block.state.BlockState[]{
                natural.setValue(LeafMimicBlock.PERSISTENT, true), natural.setValue(LeafMimicBlock.WATERLOGGED, true)}) {
            level.setBlockAndUpdate(pos, rejected);
            check(!TreeGeneration.placeTree(level, java.util.Set.of(), leaves, random), "skip wet or persistent leaves");
        }
        var trunk = pos.east(2).below(4);
        var wood = java.util.Set.of(trunk, trunk.above());
        level.setBlockAndUpdate(trunk.below(), dirt);
        level.setBlockAndUpdate(trunk.below().north(), dirt);
        for (int i = 0; i < 8; i++) {
            for (var p : wood) level.setBlockAndUpdate(p, Blocks.OAK_LOG.defaultBlockState());
            level.setBlockAndUpdate(pos, natural);
            check(TreeGeneration.placeTree(level, wood, leaves, random), "shared tree placement");
            check(level.getBlockState(pos).is(oak) ^ (level.getBlockState(trunk.above()).getBlock() instanceof LogMimicBlock),
                "only one mimic per tree");
        }
        // Clear the test trunk before placing the visitor in its former position.
        for (var p : wood) level.setBlockAndUpdate(p, air);
        level.setBlockAndUpdate(pos, natural);
        level.setBlockAndUpdate(pos.east(), Blocks.OAK_LOG.defaultBlockState());
        check(TreeGeneration.placeTree(level, java.util.Set.of(), leaves, random), "canopy placement");
        check(level.getBlockState(pos).getValue(LeafMimicBlock.DISTANCE) == 1, "preserve leaf distance");
        level.setBlockAndUpdate(pos.east(), air);
        oak.tick(level.getBlockState(pos), level, pos, level.getRandom());
        var decaying = level.getBlockState(pos);
        check(decaying.isRandomlyTicking() && decaying.getValue(LeafMimicBlock.DISTANCE) == 7, "leaf distance after log loss");
        decaying.randomTick(level, pos, level.getRandom());
        check(level.getBlockState(pos).isAir(), "natural decay");
        visitor.setPos(10.5,171,8.5);
        level.setBlockAndUpdate(pos, state.setValue(LeafMimicBlock.WATERLOGGED, true));
        Runnable tick = () -> oak.tick(level.getBlockState(pos), level, pos, level.getRandom());
        tick.run();
        check(!level.getBlockState(pos).getFluidState().isEmpty() && !level.getBlockState(pos).getValue(triggered), "waterlogged");
        level.setBlockAndUpdate(pos, state);
        level.setBlockAndUpdate(pos.above(), Blocks.SNOW.defaultBlockState());
        visitor.setPos(12.51,171,8.5);
        tick.run();
        check(!level.getBlockState(pos).getValue(triggered), "outside canopy");
        visitor.setPos(12.5,171,8.5);
        tick.run();
        check(level.getBlockState(pos).getValue(triggered), "warning at 4");
        visitor.setPos(14,171,8.5);
        tick.run();
        check(!level.getBlockState(pos).getValue(triggered), "leave during warning");
        visitor.setPos(10.5,171,8.5);
        tick.run();
        level.setBlockAndUpdate(pos.below(), Blocks.GLASS.defaultBlockState());
        tick.run();
        check(!level.getBlockState(pos).getValue(triggered), "cancel if obstructed");
        level.setBlockAndUpdate(pos.below(), air);
        tick.run();
        tick.run();
        var mobs = level.getEntities(EntityTypes.CREEPER, new AABB(pos).inflate(3), e -> e.isAlive());
        check(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
            && level.getBlockState(floor) == dirt && mobs.size() == 1, "one-block drop");
        var mob = mobs.getFirst();
        check("oak_leaves".equals(((AttachmentTarget) mob).getAttached(CreeperDiversity.SKIN))
            && "snow".equals(((AttachmentTarget) mob).getAttached(CreeperDiversity.CROWN)), "snowy canopy skin");
        mob.causeFallDamage(4.0, 1, level.damageSources().fall());
        check(mob.getSwelling(1) > 0 && mob.getSwelling(1) < .5f, "vanilla fall fuse");
        mob.discard();
        System.out.println("PASS canopy, shears, silk touch, decay, water, warning, cancellation, drop and fuse");
    }

    private static void groundCover(ServerLevel level, net.minecraft.server.level.ServerPlayer visitor) {
        var top = new BlockPos(10, 183, 9);
        var base = top.below();
        var feet = base.north();
        var oak = (LogMimicBlock) CreeperDiversity.MIMICS.get(Blocks.OAK_LOG);
        var log = Blocks.OAK_LOG.defaultBlockState();
        var air = Blocks.AIR.defaultBlockState();
        level.setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(feet.below(), Blocks.DIRT.defaultBlockState());
        visitor.setPos(10.5, base.getY(), 6.5);
        var trunks = java.util.Set.of(base, top, top.above());
        var random = new java.util.SplittableRandom(15);
        var covers = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>();
        for (var block : java.util.List.of(Blocks.LEAF_LITTER, Blocks.PINK_PETALS, Blocks.WILDFLOWERS)) {
            var states = block.getStateDefinition().getPossibleStates();
            check(states.size() == 16, "four amounts and four directions " + block);
            covers.addAll(states);
        }
        for (var plant : java.util.List.of(Blocks.SHORT_GRASS, Blocks.SHORT_DRY_GRASS, Blocks.FERN)) {
            covers.add(plant.defaultBlockState());
        }
        for (var flower : BuiltInRegistries.BLOCK) {
            if (flower != Blocks.WITHER_ROSE && flower.defaultBlockState().is(BlockTags.SMALL_FLOWERS))
                covers.add(flower.defaultBlockState());
        }
        check(covers.contains(Blocks.POPPY.defaultBlockState()), "small flower tag available");
        var canopy = feet.above(4);
        var leaf = CreeperDiversity.LEAVES.get(Blocks.OAK_LEAVES);
        var triggered = net.minecraft.world.level.block.state.properties.BlockStateProperties.TRIGGERED;
        level.setBlockAndUpdate(canopy.east(), log);
        for (var cover : covers) {
            level.setBlockAndUpdate(feet, cover);
            level.setBlockAndUpdate(base, log);
            level.setBlockAndUpdate(top, oak.defaultBlockState());
            check(level.getBlockState(feet) == cover && cover.getCollisionShape(level, feet).isEmpty(), "setup " + cover);
            oak.tick(oak.defaultBlockState(), level, top, level.getRandom());
            check(level.getBlockState(top).isAir() && level.getBlockState(base).isAir(), "log wakes over " + cover);
            var mobs = level.getEntities(EntityTypes.CREEPER, new AABB(top).inflate(2), e -> e.isAlive());
            check(mobs.size() == 1, "one log creeper over " + cover);
            var mob = mobs.getFirst();
            mob.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0, 0, -1));
            check(mob.blockPosition().equals(feet) && level.getBlockState(feet) == cover, "walk through intact " + cover);
            mob.discard();
            check(feet.equals(LeafMimicBlock.landing(level, canopy)), "canopy landing over " + cover);
            level.setBlockAndUpdate(canopy, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeafMimicBlock.DISTANCE, 1));
            check(TreeGeneration.placeTree(level, java.util.Set.of(), java.util.Set.of(canopy), random),
                "canopy generation over " + cover);
            leaf.tick(level.getBlockState(canopy), level, canopy, level.getRandom());
            check(level.getBlockState(canopy).getValue(triggered), "warning over " + cover);
            leaf.tick(level.getBlockState(canopy), level, canopy, level.getRandom());
            var falling = level.getEntities(EntityTypes.CREEPER, new AABB(canopy).inflate(2), e -> e.isAlive());
            check(falling.size() == 1 && level.getBlockState(canopy).isAir(), "canopy drop over " + cover);
            var dropped = falling.getFirst();
            dropped.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0, -5, 0));
            check(dropped.blockPosition().equals(feet) && level.getBlockState(feet) == cover, "land in intact " + cover);
            dropped.discard();
            for (var p : trunks) level.setBlockAndUpdate(p, log);
            check(TreeGeneration.place(level, trunks, random)
                && level.getBlockState(top) == oak.defaultBlockState(), "tree generation with " + cover);
        }
        level.setBlockAndUpdate(canopy.east(), air);
        level.setBlockAndUpdate(top.north(), Blocks.GLASS.defaultBlockState());
        check(!oak.hasExit(level, top, Direction.NORTH), "headroom above plants");
        level.setBlockAndUpdate(top.north(), air);
        for (var obstacle : java.util.List.of(Blocks.GLASS, Blocks.WATER, Blocks.POWDER_SNOW, Blocks.MAGMA_BLOCK,
                Blocks.WITHER_ROSE, Blocks.SWEET_BERRY_BUSH, Blocks.COBWEB, Blocks.TORCH)) {
            level.setBlockAndUpdate(feet, obstacle.defaultBlockState());
            check(level.getBlockState(feet).is(obstacle), "obstacle present " + obstacle);
            check(!feet.equals(LeafMimicBlock.landing(level, canopy)), "no landing through " + obstacle);
            check(!oak.awaken(oak.defaultBlockState(), level, top), "reject obstructed exit " + obstacle);
            level.setBlockAndUpdate(top, log);
            check(!TreeGeneration.place(level, trunks, random), "no tree facing " + obstacle);
            level.setBlockAndUpdate(top, oak.defaultBlockState());
        }
        for (var p : trunks) level.setBlockAndUpdate(p, air);
        level.setBlockAndUpdate(feet, air);
        System.out.println("PASS log and canopy placement, warning, movement, landing and preservation over "
            + covers.size() + " ground covers incl. all 48 litter/petal/wildflower states; 8 blockers");
    }

    private static void logs(ServerLevel level, net.minecraft.server.level.ServerPlayer visitor) {
        var top = new BlockPos(5, 155, 5);
        var base = top.below();
        var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        var oak = (LogMimicBlock) CreeperDiversity.MIMICS.get(Blocks.OAK_LOG);
        var log = Blocks.OAK_LOG.defaultBlockState();
        var blocks = java.util.Set.of(base, top, top.above());
        for (var pos : blocks) level.setBlockAndUpdate(pos, log);
        level.setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(base.below().north(), Blocks.DIRT.defaultBlockState());
        var random = new java.util.SplittableRandom(42);
        check(!TreeGeneration.place(level, java.util.Set.of(top, top.above()), random), "protect existing base");
        level.setBlockAndUpdate(base, log.setValue(axis, Direction.Axis.Z));
        check(!TreeGeneration.place(level, blocks, random), "no horizontal trunk");
        level.setBlockAndUpdate(base, log);
        check(!oak.matchesBase(oak.defaultBlockState(), log.setValue(axis, Direction.Axis.Z)), "wrong axis");
        var box = new net.minecraft.world.level.levelgen.structure.BoundingBox(base);
        TreeGeneration.finish(level, box, blocks, java.util.Set.of());
        check(level.getBlockState(top) == log, "unscoped placements excluded");
        check(TreeGeneration.place(level, blocks, random), "tree placement");
        check(level.getBlockState(top) == oak.defaultBlockState() && level.getBlockState(base) == log
            && level.getBlockState(top.above()) == log, "one log, walkable exit");
        check(level.getBlockTicks().hasScheduledTick(top, oak), "grown tree tick");
        check(oak.defaultBlockState().is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY), "leaf support");
        visitor.getAbilities().instabuild = false;
        check(net.minecraft.world.level.block.LeavesBlock.getOptionalDistanceAt(oak.defaultBlockState())
            .orElse(-1) == 0, "leaf distance");
        var axe = new ItemStack(Items.IRON_AXE);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(top), Direction.NORTH, top, false);
        for (var mimic : CreeperDiversity.MIMICS.values()) if (mimic instanceof LogMimicBlock wood) {
            for (var direction : Direction.Axis.values()) {
                var state = wood.defaultBlockState().setValue(axis, direction);
                level.setBlockAndUpdate(top, state);
                wood.useItemOn(axe, state, level, top, visitor, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                check(level.getBlockState(top) == wood.variant.stripped.defaultBlockState().setValue(axis, direction),
                    "strip " + wood.variant + direction);
                check(!wood.awaken(state, level, top), "stale log after stripping");
            }
        }
        check(axe.getDamageValue() == 30, "axe durability " + axe.getDamageValue());
        // Go through the real interaction path: sneaking skips Block.useItemOn.
        visitor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, axe);
        for (boolean sneaking : new boolean[]{false, true}) {
            level.setBlockAndUpdate(top, oak.defaultBlockState());
            visitor.setShiftKeyDown(sneaking);
            visitor.gameMode.useItemOn(visitor, level, axe, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            check(level.getBlockState(top).is(Blocks.STRIPPED_OAK_LOG), "strip through game mode, sneaking=" + sneaking);
        }
        check(axe.getDamageValue() == 32, "one durability per strip " + axe.getDamageValue());
        level.setBlockAndUpdate(top, oak.defaultBlockState());
        var stick = new ItemStack(Items.STICK);
        visitor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stick);
        visitor.gameMode.useItemOn(visitor, level, stick, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        check(level.getBlockState(top).is(oak), "sneaking without an axe");
        visitor.setShiftKeyDown(false);
        visitor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.setBlockAndUpdate(top.above(3), Blocks.YELLOW_POPLAR_LEAVES.defaultBlockState());
        check(LogMimicBlock.poplarLeaves(level, top).equals("yellow_poplar_leaves"), "yellow leaves");
        level.setBlockAndUpdate(top.above(3), Blocks.ORANGE_POPLAR_LEAVES.defaultBlockState());
        check(LogMimicBlock.poplarLeaves(level, top).equals("orange_poplar_leaves"), "orange leaves");
        level.setBlockAndUpdate(top, oak.defaultBlockState());
        visitor.setPos(5.5, 155.5, .49);
        oak.tick(oak.defaultBlockState(), level, top, level.getRandom());
        check(level.getBlockState(top).is(oak), "log outside 5");
        visitor.setPos(5.5, 155.5, .5);
        oak.tick(oak.defaultBlockState(), level, top, level.getRandom());
        check(level.getBlockState(top).isAir() && level.getBlockState(base).isAir()
            && level.getBlockState(top.above()) == log, "log 5-block ambush");
        System.out.println("PASS tree placement, log ambush, leaf support, poplar colours, 30 axe cases");
    }

    private static java.util.Set<Integer> generation(ServerLevel level) {
        var sites = new java.util.HashSet<Integer>();
        var biomes = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var plains = biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
        var dark = biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.DEEP_DARK);
        int placed = 0, grass = 0, snowyHills = 0;
        for (int i = 0; i < 96; i++) {
            var pos = new net.minecraft.world.level.ChunkPos(100 + i, 100);
            var chunk = new net.minecraft.world.level.chunk.LevelChunk(level, pos);
            for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
                var floor = new BlockPos(pos.getBlockX(x), 126, pos.getBlockZ(z));
                chunk.setBlockState(floor, Blocks.STONE.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
                chunk.setBlockState(floor.above(5), Blocks.STONE.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            }
            for (int x = 4; x < 12; x += 3) {
                for (int z = 4; z < 12; z++) {
                    var top = new BlockPos(pos.getBlockX(x), 128, pos.getBlockZ(z));
                    chunk.setBlockState(top, Blocks.STONE.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
                    chunk.setBlockState(top.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
                }
            }
            var hill = new BlockPos(pos.getBlockX(8), 137, pos.getBlockZ(8));
            chunk.setBlockState(hill, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            boolean snow = i % 3 == 0;
            if (snow || i % 3 == 1) chunk.setBlockState(hill.above(),
                (snow ? Blocks.SNOW : Blocks.SHORT_GRASS).defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            if (snow) chunk.setBlockState(hill.below().north(), Blocks.SNOW.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            chunk.setBlockState(hill.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            chunk.setBlockState(hill.below(2), Blocks.DIRT.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            chunk.setBlockState(hill.below(2).north(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_SKIP_ON_PLACE);
            chunk.fillBiomesFromNoise((x,y,z) -> dark);
            CreeperDiversity.generate(level, chunk, true);
            check(count(chunk) == 0 && chunk.getBlockState(hill).is(Blocks.GRASS_BLOCK), "no generation in deep dark");
            chunk.fillBiomesFromNoise((x,y,z) -> plains);
            CreeperDiversity.generate(level, chunk, false);
            check(count(chunk) == 0 && chunk.getBlockState(hill).is(Blocks.GRASS_BLOCK), "old chunk protected");
            CreeperDiversity.generate(level, chunk, true);
            int n = count(chunk);
            check(n <= 1, "per-chunk limit");
            placed += n;
            if (n > 0) sites.add(i);
            if (chunk.getBlockState(hill).getBlock() instanceof MimicBlock m) {
                check(m.variant == Variant.GRASS && chunk.getBlockState(hill).getValue(MimicBlock.FACING) == Direction.NORTH
                    && chunk.getBlockTicks().hasScheduledTick(hill, m), "hillside placement");
                check(chunk.getBlockState(hill).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY)
                    == snow, "natural snow appearance");
                if (snow) {
                    check(chunk.getBlockState(hill.above()).is(Blocks.SNOW), "preserve cover");
                    snowyHills++;
                }
                grass++;
            }
        }
        check(snowyHills > 0 && snowyHills < grass, "both snow and ordinary grass hills");
        System.out.println("SURVEY simulated grass hills " + grass + "/96 including " + snowyHills + " snowy");
        check(grass > 0 && grass < 36, "grass generation");
        check(placed > 0 && placed < 55, "rare generation");
        System.out.println("PASS simulated walls: plains " + placed + "/96, deep dark 0/96, existing 0/96");
        return sites;
    }

    static int count(net.minecraft.world.level.chunk.LevelChunk chunk) {
        int n = 0;
        for (var p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 128, chunk.getPos().getMinBlockZ(),
                chunk.getPos().getMinBlockX() + 15, 128, chunk.getPos().getMinBlockZ() + 15)) {
            var state = chunk.getBlockState(p);
            if (state.getBlock() instanceof MimicBlock block) {
                check(MimicBlock.open(chunk, p, state.getValue(MimicBlock.FACING)), "open direction");
                check(chunk.getBlockTicks().hasScheduledTick(p, block), "generated tick");
                n++;
            }
        }
        return n;
    }

    private static void exercise(ServerLevel level) {
        var top = new BlockPos(8, 128, 8);
        var base = top.below();
        var front = top.relative(Direction.NORTH);
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        var silk = pick.copy();
        silk.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
        level.setChunkForced(0, 0, true);
        level.getChunkAt(top);
        long deadline = System.nanoTime() + 15_000_000_000L;
        while (!level.isPositionEntityTicking(top) && System.nanoTime() < deadline) {
            if (!level.getChunkSource().pollTask()) Thread.yield();
        }
        check(level.isPositionEntityTicking(top), "test chunk is ticking");
        for (var mimic : CreeperDiversity.MIMICS.values()) {
            var state = mimic.defaultBlockState();
            if (mimic.variant == Variant.CACTUS) {
                level.setBlockAndUpdate(base.below(), Blocks.SAND.defaultBlockState());
                check(!state.is(BlockTags.MINEABLE_WITH_PICKAXE), "cactus tool");
            } else check(state.is(mimic.variant.isLog() ? BlockTags.MINEABLE_WITH_AXE : mimic.variant == Variant.GRASS ? BlockTags.MINEABLE_WITH_SHOVEL : BlockTags.MINEABLE_WITH_PICKAXE), "tool " + mimic.variant.id);
            check(mimic.asItem() != Items.AIR, "block item " + mimic.variant.id);
            var real = mimic.variant.material.defaultBlockState();
            check(state.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP_NO_LEAVES) && state.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP)
                && state.isSuffocating(level, top) == real.isSuffocating(level, top), "solid like " + mimic.variant.id);
            var loot = Block.getDrops(state, level, top, null, null, pick);
            var silkLoot = Block.getDrops(state, level, top, null, null, silk);
            check(silkLoot.size() == 1 && silkLoot.getFirst().getItem() == mimic.variant.material.asItem(), "silk touch");
            var vanilla = Block.getDrops(mimic.variant.material.defaultBlockState(), level, top, null, null, pick);
            if (mimic.variant == Variant.PACKED_ICE) check(loot.isEmpty() && vanilla.isEmpty(), "ice needs silk touch");
            else check(loot.size() == 1 && loot.getFirst().getCount() == 1 &&
                loot.getFirst().getItem() == vanilla.getFirst().getItem(), "loot " + mimic.variant.id);
            level.setBlockAndUpdate(top, state);
            check(level.getBlockTicks().hasScheduledTick(top, mimic), "scheduled tick");
            level.setBlockAndUpdate(base, Blocks.GLASS.defaultBlockState());
            check(!mimic.awaken(state, level, top), "mismatched base");
            level.setBlockAndUpdate(base, mimic.variant.base.defaultBlockState());
            level.setBlockAndUpdate(front.below(), Blocks.GLASS.defaultBlockState());
            check(!mimic.awaken(state, level, top), "blocked lower side");
            level.setBlockAndUpdate(front.below(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(front, Blocks.WATER.defaultBlockState());
            check(!mimic.awaken(state, level, top), "submerged face");
            level.setBlockAndUpdate(front, Blocks.AIR.defaultBlockState());
            check(mimic.awaken(state, level, top), "awaken " + mimic.variant.id);
            check(level.getBlockState(top).isAir() && level.getBlockState(base).isAir(), "consumption");
            check(!mimic.awaken(state, level, top), "stale tick");
            var entities = level.getEntities(EntityTypes.CREEPER, new AABB(base).inflate(2), e -> e.isAlive());
            check(entities.size() == 1, "expected one creeper, got " + entities.size());
            var entity = entities.getFirst();
            check(entity.getDeltaMovement().z < 0, "step toward open side");
            check(mimic.variant.id.equals(((AttachmentTarget) entity).getAttached(CreeperDiversity.SKIN)), "skin");
            String crown = ((AttachmentTarget) entity).getAttached(CreeperDiversity.CROWN);
            Integer grassColor = ((AttachmentTarget) entity).getAttached(CreeperDiversity.GRASS_COLOR);
            if (mimic.variant == Variant.GRASS) {
                String biome = level.getBiome(top).unwrapKey().map(key -> key.identifier().getPath()).orElse("");
                check(crown != null && GrassCrown.choicesFor(biome).contains(GrassCrown.byId(crown)),
                    "biome crown " + biome + " -> " + crown);
                check(Integer.valueOf(GrassCrown.grassColor(level, top)).equals(grassColor),
                    "biome grass colour " + biome + " -> " + grassColor);
            } else if (mimic.variant == Variant.POPLAR) check("red_poplar_leaves".equals(crown), "poplar fallback");
            else check(crown == null, "no dynamic crown");
            var reporter = net.minecraft.util.ProblemReporter.DISCARDING;
            var saved = net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, level.registryAccess());
            entity.saveWithoutId(saved);
            var copy = EntityTypes.CREEPER.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
            copy.load(net.minecraft.world.level.storage.TagValueInput.create(reporter, level.registryAccess(), saved.buildResult()));
            check(mimic.variant.id.equals(((AttachmentTarget) copy).getAttached(CreeperDiversity.SKIN)), "saved skin");
            if (mimic.variant == Variant.GRASS)
                check(crown.equals(((AttachmentTarget) copy).getAttached(CreeperDiversity.CROWN))
                    && grassColor.equals(((AttachmentTarget) copy).getAttached(CreeperDiversity.GRASS_COLOR)), "saved crown");
            if (mimic.variant == Variant.POPLAR)
                check(crown.equals(((AttachmentTarget) copy).getAttached(CreeperDiversity.CROWN)), "saved poplar");
            entity.discard();
            System.out.println("PASS " + mimic.variant.id + " -> " + loot);
        }
    }
}
