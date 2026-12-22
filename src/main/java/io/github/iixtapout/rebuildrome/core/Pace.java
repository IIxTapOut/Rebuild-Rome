package io.github.iixtapout.rebuildrome.core;

/** How fast things go and what they cost: the factors of the settings menu, in one place. */
public final class Pace {
    private Pace() {}

    /** A price or a number of goods to hand over; never free. */
    public static int price(int n) {
        return n <= 0 ? n : Math.max(1, (int) Math.round(n * RRConfig.PRICE_FACTOR.get()));
    }

    /** Denarii won in battle, by orders and escorts (not by trading, else one could buy cheap and sell dear). */
    public static int reward(int n) {
        return n <= 0 ? n : Math.max(1, (int) Math.round(n * RRConfig.REWARD_FACTOR.get()));
    }
}
