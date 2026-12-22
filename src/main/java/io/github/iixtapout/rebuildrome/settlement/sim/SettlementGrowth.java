package io.github.iixtapout.rebuildrome.settlement.sim;

/**
 * Pure growth rule of AI settlements: prosperity accumulates per in-game day (times the configured speed); enough
 * prosperity lifts the settlement one tier. Every tier takes twice as long as the one before, so a village needs about
 * 60 days of peace to become a great town – about as long as a player needs for his own city. Unit-tested.
 */
public final class SettlementGrowth {
    public static final int MAX_TIER = 5;

    private SettlementGrowth() {}

    /** In-game days (at speed 1) a settlement needs to grow out of {@code tier}. */
    public static double daysToGrow(int tier) {
        return switch (tier) {
            case 1 -> 4;
            case 2 -> 8;
            case 3 -> 16;
            case 4 -> 32;
            default -> Double.POSITIVE_INFINITY;
        };
    }

    public record Result(int tier, double prosperity) {}

    /** Adds {@code days × speed} prosperity and climbs as many tiers as it pays for. */
    public static Result advance(int tier, double prosperity, double days, double speed) {
        double p = prosperity + Math.max(0, days) * Math.max(0, speed);
        int t = tier;
        while (t < MAX_TIER && p >= daysToGrow(t)) {
            p -= daysToGrow(t);
            t++;
        }
        if (t >= MAX_TIER) p = 0;
        return new Result(t, p);
    }
}
