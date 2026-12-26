package com.aetherworks.node.aura;

/**
 * The numbers behind the node effects. Plain Java without any game classes.
 *
 * <p>Strength scales everything that harms: 1 is the normal setting, and a lasting bonus can lower it. Shares are what is
 * added to 1, so -0.2 means 20% less.
 */
public final class AuraRules {
    /** Seconds in range before harm starts. Help starts at once. */
    public static final int HARM_DELAY = 3;
    /** Seconds before the same warning may come again. */
    public static final int WARNING_PAUSE = 60;
    /** No node affects players this close to a boss, in blocks. */
    public static final double BOSS_RANGE = 48;
    /** Crops this far above and below a node grow faster. Sideways its whole range counts. */
    public static final int CROP_HEIGHT = 4;
    /** Blocks in a chunk section, out of which the game picks some in every tick. */
    private static final double SECTION = 4096;
    private static final int TICKS_PER_SECOND = 20;
    /** More picks than this for one node in one second would only cost time. Reached at more than 50 times the normal random tick speed. */
    private static final int MOST_PICKS = 4096;

    /** Ember: change of the time that a player burns. */
    public static double burningTime(AuraLevel level, double strength) {
        return switch (level) {
            case WEAK -> -0.5;
            case HARM -> strength;
            default -> 0;
        };
    }

    /** Ember: change of damage from fire. */
    public static double fireDamage(AuraLevel level, double strength) {
        return level == AuraLevel.HARM ? 0.25 * strength : 0;
    }

    /** Tide: change of swimming speed. */
    public static double swimSpeed(AuraLevel level, double strength) {
        return level == AuraLevel.HELP ? 0.2 : level == AuraLevel.HARM ? -Math.min(0.4, 0.2 * strength) : 0;
    }

    /** Tide: points of oxygen bonus. One makes the air last twice as long. */
    public static double oxygen(AuraLevel level) {
        return level == AuraLevel.WEAK ? 1 : 0;
    }

    /** Tide: how many times as fast the air runs out. */
    public static double airUse(AuraLevel level, double strength) {
        return level == AuraLevel.HARM ? 1 + strength : 1;
    }

    /** Terra: change of the speed at which blocks break. */
    public static double breakSpeed(AuraLevel level, double strength) {
        return level == AuraLevel.HARM ? -Math.min(0.5, 0.2 * strength) : 0;
    }

    /** Terra: extra random ticks for crops, as a share of those they get anyway. */
    public static double cropGrowth(AuraLevel level) {
        return level == AuraLevel.HELP ? 0.5 : level == AuraLevel.WEAK ? 0.15 : 0;
    }

    /** Gale: change of walking speed. */
    public static double speed(AuraLevel level, double strength) {
        return switch (level) {
            case HELP -> 0.15;
            case WEAK -> 0.05;
            case HARM -> -Math.min(0.4, 0.15 * strength);
            case NONE -> 0;
        };
    }

    /** Gale: blocks added to a safe fall. */
    public static double safeFall(AuraLevel level) {
        return level == AuraLevel.HELP ? 3 : 0;
    }

    /** Lumen: change of all healing. */
    public static double healing(AuraLevel level, double strength) {
        return switch (level) {
            case HELP -> 0.25;
            case WEAK -> 0.1;
            case HARM -> -Math.min(0.8, 0.3 * strength);
            case NONE -> 0;
        };
    }

    /** Lumen: share of the natural monster spawns under open sky that are stopped. */
    public static double spawnsStopped(AuraLevel level) {
        return level == AuraLevel.HELP ? 1 : level == AuraLevel.WEAK ? 0.5 : 0;
    }

    /** Umbra: from how many times as far creatures notice a player. */
    public static double notice(AuraLevel level, double strength) {
        return switch (level) {
            case HELP -> 0.6;
            case WEAK -> 0.85;
            case HARM -> Math.min(2.5, 1 + 0.5 * strength);
            case NONE -> 1;
        };
    }

    /**
     * Positions to try each second, so that every crop in the box gets the same share of extra random ticks wherever it stands.
     *
     * @param randomTickSpeed the game rule: positions that the game picks in each chunk section in each tick
     */
    public static int cropPicks(AuraLevel level, int range, int randomTickSpeed) {
        double side = 2 * range + 1, volume = side * side * (2 * CROP_HEIGHT + 1);
        return (int) Math.min(MOST_PICKS, Math.round(volume * Math.max(0, randomTickSpeed) / SECTION * TICKS_PER_SECOND * cropGrowth(level)));
    }

    private AuraRules() {}
}
