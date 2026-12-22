package io.github.iixtapout.rebuildrome.settlement.sim;

/**
 * How fast a town replaces its fallen soldiers: a quarter of the garrison per in-game day, so a beaten town stays weak
 * for a few days but is never defenceless for good. Unit-tested.
 */
public final class MusterRules {
    public static final double PER_DAY = 0.25;

    private MusterRules() {}

    /** Men who may join today: {@code strength} = full garrison, {@code days} since the last roll call. */
    public static int recruits(int strength, int alive, double days) {
        if (days < 1 || alive >= strength) return 0;
        return Math.min(strength - alive, (int) Math.ceil(strength * Math.min(1, days * PER_DAY)));
    }
}
