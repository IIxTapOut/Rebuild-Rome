package io.github.iixtapout.rebuildrome.captive;

/** Pure rules of captives: how often a beaten soldier gives up, and what he is worth. */
public final class CaptiveRules {
    private CaptiveRules() {}

    /** Captives one colony can hold. */
    public static final int ROOM = 10;
    /** Days a captive rests after a lost fight in the arena. */
    public static final double REST = 1;
    public static final int FREED_REP = 6, RANSOM_REP = 2;

    /** Chance that a beaten man lays down his arms; in front of the player himself more often than before his soldiers. */
    public static double surrender(boolean elite, boolean officer, boolean byPlayer) {
        double base = officer ? 0.4 : elite ? 0.25 : 0.14;
        return byPlayer ? Math.min(0.6, base * 1.5) : base;
    }

    /** Denarii his people pay for him. */
    public static int ransom(int minTier, boolean elite, boolean officer, boolean mounted) {
        return 8 + 5 * Math.max(0, minTier - 1) + (elite ? 14 : 0) + (officer ? 16 : 0) + (mounted ? 6 : 0);
    }

    /** How strong he is in the arena (a Thraex = 1). */
    public static double rating(int minTier, boolean elite) { return 0.7 + 0.12 * minTier + (elite ? 0.5 : 0); }
}
