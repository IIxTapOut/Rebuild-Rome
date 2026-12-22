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

    /** So many days a town that lost a battle at home lies open: another defeat may cost it its freedom. */
    public static final int RAVAGED_DAYS = 16;

    public static boolean ravaged(long lastDefeat, long today) {
        return lastDefeat >= 0 && today - lastDefeat <= RAVAGED_DAYS;
    }

    /**
     * After a won attack: does the winner take the settlement? Only a town still ravaged by an earlier defeat can fall,
     * never to a smaller realm; the chance grows with the tier difference.
     */
    public static boolean conquers(boolean ravaged, int winnerTier, int loserTier, double roll) {
        if (!ravaged || winnerTier < loserTier) return false;
        return roll < 0.35 + 0.1 * Math.min(3, winnerTier - loserTier);
    }

    /** Daily chance that a war ends (wars get tiring). */
    public static double peaceChance(int daysAtWar) {
        return Math.min(0.9, 0.10 + 0.04 * daysAtWar);
    }
}
