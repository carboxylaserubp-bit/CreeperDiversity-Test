package dev.creeperdiversity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;

/** Generation is shared by all players. Never select a profile from the nearest player. */
enum GenerationRates {
    // Ice tickets out of 8, then wild tree tickets out of 600 by biome group.
    EASY(1, 10, 6, 4),
    NORMAL(2, 20, 12, 8),
    HARD(3, 24, 16, 10);

    final int iceTickets;
    private final int open, medium, dense;

    GenerationRates(int iceTickets, int open, int medium, int dense) {
        this.iceTickets = iceTickets;
        this.open = open;
        this.medium = medium;
        this.dense = dense;
    }

    static GenerationRates forWorld(ServerLevel level) {
        if (level.getServer().getWorldData().getGameType() != GameType.SURVIVAL) return NORMAL;
        // Peaceful suppresses awakening independently, including after a difficulty change.
        return switch (level.getDifficulty()) {
            case PEACEFUL, EASY -> EASY;
            case NORMAL -> NORMAL;
            case HARD -> HARD;
        };
    }

    boolean cave(int ticket) {
        // nextInt(16) preserves the old nextInt(8) in the low three bits.
        return ticket == 0 || (ticket == 8 && this != EASY) || (ticket == 1 && this == HARD);
    }

    boolean tree(int ticket, int baseDenominator) {
        if (ticket % 25 != 0) return false;
        // Keep ranks 0..11 from 0.6.1 and interleave 12 new candidates.
        int rank = ticket / 200 + (ticket % 50 == 0 ? 0 : 12) + switch (ticket % 200 / 50) {
            case 0 -> 0;
            case 2 -> 3;
            case 1 -> 6;
            default -> 9;
        };
        return rank < switch (baseDenominator) {
            case 100 -> open;
            case 150 -> medium;
            case 200 -> dense;
            default -> throw new IllegalArgumentException("Unexpected tree rate " + baseDenominator);
        };
    }
}
