package dev.creeperdiversity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.biome.Biome;

/**
 * Plants or snow carried on top of a grass creeper's head. The crown is
 * chosen once, where the ambush wakes, and then stored on the entity so the
 * silhouette stays stable while it follows the player.
 */
public enum GrassCrown {
    SHORT_GRASS("short_grass", true, 1.05),
    FERN("fern", true, 1.05),
    DANDELION("dandelion", false, 1),
    POPPY("poppy", false, 1),
    BLUE_ORCHID("blue_orchid", false, 1),
    OXEYE_DAISY("oxeye_daisy", false, 1),
    CORNFLOWER("cornflower", false, 1),
    AZURE_BLUET("azure_bluet", false, 1),
    RED_TULIP("red_tulip", false, 1),
    ORANGE_TULIP("orange_tulip", false, 1),
    WHITE_TULIP("white_tulip", false, 1),
    PINK_TULIP("pink_tulip", false, 1),
    ALLIUM("allium", false, 1),
    LILY_OF_THE_VALLEY("lily_of_the_valley", false, 1),
    SHORT_DRY_GRASS("short_dry_grass", false, 1),
    WILDFLOWERS("wildflowers", false, 1),
    PINK_PETALS("pink_petals", false, 1),
    OPEN_EYEBLOSSOM("open_eyeblossom", false, 1),
    SNOW("snow", false, 1);

    private static final java.util.Map<String, GrassCrown> BY_ID = java.util.Arrays.stream(values())
        .collect(java.util.stream.Collectors.toUnmodifiableMap(plant -> plant.id, plant -> plant));

    public static final int DEFAULT_COLOR = 0x91bd59;
    public final String id;
    public final boolean followsGrassColor;
    public final double gain;

    GrassCrown(String id, boolean followsGrassColor, double gain) {
        this.id = id;
        this.followsGrassColor = followsGrassColor;
        this.gain = gain;
    }

    /** Vanilla grayscale plants take the local grass tint; flowers keep their painted colours. */
    public int color(int grassColor) {
        return followsGrassColor ? grassColor & 0xffffff : 0xffffff;
    }

    /** Missing/unknown values come from older saves and default to the original tuft. */
    public static GrassCrown byId(String id) {
        return id == null ? SHORT_GRASS : BY_ID.getOrDefault(id, SHORT_GRASS);
    }

    public static GrassCrown pick(ServerLevel level, BlockPos pos, RandomSource random) {
        String biome = level.getBiome(pos).unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        return pick(biome, random);
    }

    public static int grassColor(ServerLevel level, BlockPos pos) {
        return grassColor(level.getBiome(pos).value(), pos);
    }

    static int grassColor(Biome biome, BlockPos pos) {
        double x = pos.getX() + .5, z = pos.getZ() + .5;
        int color = biome.getGrassColor(x, z) & 0xffffff;
        // A dedicated server never loads the client colormap, so every lookup is 0.
        // Biome modifiers then hide that 0 (dark forests turn almost black), so
        // apply them to the default colour instead.
        var effects = biome.getSpecialEffects();
        if (GrassColor.getDefaultColor() == 0 && effects.grassColorOverride().isEmpty())
            color = effects.grassColorModifier().modifyColor(x, z, DEFAULT_COLOR) & 0xffffff;
        return color == 0 || color == 0xff00ff ? DEFAULT_COLOR : color;
    }

    static GrassCrown pick(String biome, RandomSource random) {
        var choices = choicesFor(biome);
        return choices.get(random.nextInt(choices.size()));
    }

    // Duplicates are deliberate weights. The lists keep the identifying plants
    // of a biome common while allowing the occasional grass tuft for variety.
    private static final List<GrassCrown> FOREST = List.of(
        SHORT_GRASS, SHORT_GRASS, SHORT_GRASS, SHORT_GRASS,
        POPPY, DANDELION, ALLIUM, LILY_OF_THE_VALLEY, LILY_OF_THE_VALLEY);
    private static final List<GrassCrown> FLOWER_FOREST = List.of(
        ALLIUM, AZURE_BLUET, CORNFLOWER, OXEYE_DAISY, POPPY, DANDELION,
        RED_TULIP, ORANGE_TULIP, WHITE_TULIP, PINK_TULIP, LILY_OF_THE_VALLEY);
    private static final List<GrassCrown> MEADOW = List.of(
        ALLIUM, AZURE_BLUET, CORNFLOWER, OXEYE_DAISY, DANDELION,
        RED_TULIP, ORANGE_TULIP, WHITE_TULIP, PINK_TULIP, WILDFLOWERS, WILDFLOWERS);
    private static final List<GrassCrown> PLAINS = List.of(
        SHORT_GRASS, SHORT_GRASS, SHORT_GRASS, SHORT_GRASS,
        DANDELION, DANDELION, POPPY, OXEYE_DAISY, OXEYE_DAISY,
        CORNFLOWER, AZURE_BLUET, WILDFLOWERS);
    private static final List<GrassCrown> WET_GREEN = List.of(
        FERN, FERN, FERN, FERN, SHORT_GRASS, SHORT_GRASS);
    private static final List<GrassCrown> SWAMP = List.of(
        BLUE_ORCHID, BLUE_ORCHID, BLUE_ORCHID, BLUE_ORCHID, FERN, SHORT_GRASS);
    private static final List<GrassCrown> DRY = List.of(
        SHORT_DRY_GRASS, SHORT_DRY_GRASS, SHORT_DRY_GRASS, SHORT_GRASS);
    private static final List<GrassCrown> CHERRY = List.of(
        PINK_PETALS, PINK_PETALS, PINK_PETALS, PINK_TULIP, SHORT_GRASS);
    private static final List<GrassCrown> PALE = List.of(
        OPEN_EYEBLOSSOM, OPEN_EYEBLOSSOM, OPEN_EYEBLOSSOM, SHORT_GRASS);
    private static final List<GrassCrown> DEFAULT = List.of(SHORT_GRASS);

    static List<GrassCrown> choicesFor(String biome) {
        if (biome.contains("pale_garden")) return PALE;
        if (biome.contains("cherry_grove")) return CHERRY;
        if (biome.contains("flower_forest")) return FLOWER_FOREST;
        if (biome.contains("meadow")) return MEADOW;
        if (biome.contains("swamp") || biome.contains("mangrove")) return SWAMP;
        if (biome.contains("savanna")) return DRY;
        if (biome.contains("jungle") || biome.contains("bamboo") || biome.contains("taiga")) return WET_GREEN;
        if (biome.contains("plains")) return PLAINS;
        if (biome.contains("forest") || biome.contains("grove")) return FOREST;
        return DEFAULT;
    }
}
