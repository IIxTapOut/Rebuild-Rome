package io.github.iixtapout.rebuildrome.military.raid;

/** Pure numbers for raids (unit tests). */
public final class RaidRules {
    private RaidRules() {}

    /** Farthest settlement that still sends raid parties to a colony. */
    public static final int MAX_DISTANCE = 1500;
    /** Ticks a raid party plunders before it takes its loot home (6 min). */
    public static final int PLUNDER_AFTER = 7200;
    /** Ticks after the retreat began until the rest of the party is gone (2 min). */
    public static final int GONE_AFTER = 2400;

    /** Chance per in-game day that a realm sends a raid party: at war likely, hostile barbarians sometimes. */
    public static double dailyChance(boolean atWar, boolean hostile, double aggression, double distance) {
        if (distance > MAX_DISTANCE) return 0;
        double near = 1.0 - distance / MAX_DISTANCE * 0.5;
        if (atWar) return (0.25 + 0.25 * aggression) * near;
        if (hostile) return 0.06 * aggression * near;
        return 0;
    }

    /** Size of the party: grows with the realm's tier. */
    public static int partySize(int tier) {
        return Math.min(12, 3 + 2 * Math.max(1, tier));
    }
}
