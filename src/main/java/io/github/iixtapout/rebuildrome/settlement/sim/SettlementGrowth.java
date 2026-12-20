package io.github.iixtapout.rebuildrome.settlement.sim;

/**
 * Pure growth rule of AI settlements: prosperity accumulates per in-game day (times the configured speed); enough
 * prosperity lifts the settlement one tier. Higher tiers take longer. Unit-tested.
 */
public final class SettlementGrowth {
    public static final int MAX_TIER = 5;

    private SettlementGrowth() {}

    /** In-game days (at speed 1) a settlement needs to grow out of {@code tier}. */
    public static double daysToGrow(int tier) {
        return switch (tier) {
            case 1 -> 2;
            case 2 -> 4;
            case 3 -> 7;
            case 4 -> 11;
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
