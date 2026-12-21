package io.github.iixtapout.rebuildrome.diplomacy;

/**
 * Pure rules of the background wars between AI settlements (ADR-0005: numbers only, news for the player).
 */
public final class WarRules {
    /** Settlements further apart than this never fight each other. */
    public static final int MAX_DISTANCE = 1600;

    private WarRules() {}

    /**
     * Daily chance that two neighbours go to war: aggressive cultures, bad reputation and different cultures raise it;
     * friends (reputation ≥ 10) never start a war.
     */
    public static double declareChance(double aggressionA, double aggressionB, int reputation, boolean sameCulture, double distance) {
        if (reputation >= 10 || distance > MAX_DISTANCE) return 0;
        double base = 0.03 * (aggressionA + aggressionB) / 2.0;
        base *= reputation < -30 ? 2.5 : reputation < 0 ? 1.5 : 1.0;
        base *= sameCulture ? 0.3 : 1.5;
        base *= 1.0 - Math.min(0.8, distance / MAX_DISTANCE);
        return Math.min(0.25, base);
    }

    /** Military strength of a settlement for the battle roll. */
    public static double strength(int tier, int garrison) {
        return tier * 10 + garrison * 2;
    }

    /** +1 if A wins, −1 if B wins; rolls are 0..1 random numbers (luck counts for up to 15 points). */
    public static int battle(double strengthA, double strengthB, double rollA, double rollB) {
        return strengthA + rollA * 15 >= strengthB + rollB * 15 ? 1 : -1;
    }

    /** Daily chance that a war ends (wars get tiring). */
    /**
     * After a won battle: does the winner take the settlement? Only a settlement already beaten down (no prosperity
     * left) can fall, never to a smaller realm; the chance grows with the tier difference.
     */
    public static boolean conquers(double loserProsperity, int winnerTier, int loserTier, double roll) {
        if (loserProsperity > 0 || winnerTier < loserTier) return false;
        return roll < 0.25 + 0.1 * Math.min(3, winnerTier - loserTier);
    }

    public static double peaceChance(int daysAtWar) {
        return Math.min(0.9, 0.10 + 0.04 * daysAtWar);
    }
}
