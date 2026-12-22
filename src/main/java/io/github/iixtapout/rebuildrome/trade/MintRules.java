package io.github.iixtapout.rebuildrome.trade;

/** What the mint (Moneta) strikes in a day. Pure (unit-tested). */
public final class MintRules {
    private MintRules() {}

    /** Denarii from one gold ingot, and gold that always stays in the warehouse for building and equipment. */
    public static final int COINS = 8, RESERVE = 8;

    /** Gold ingots the mint can work up in a day: its own capacity plus two per city tier. */
    public static int capacity(int mint, int tierOrder) {
        return mint <= 0 ? 0 : mint + 2 * Math.max(0, tierOrder);
    }

    /** Gold ingots struck today. */
    public static int gold(int capacity, int inStorage) {
        return Math.max(0, Math.min(capacity, inStorage - RESERVE));
    }
}
