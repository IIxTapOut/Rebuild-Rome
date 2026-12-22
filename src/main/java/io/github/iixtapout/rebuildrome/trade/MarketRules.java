package io.github.iixtapout.rebuildrome.trade;

/**
 * Pure rules of the markets: a merchant only has so much stock and so many coins a day. That keeps farms from turning
 * into endless money and gives a reason to trade with several towns. Unit-tested.
 */
public final class MarketRules {
    private MarketRules() {}

    /** How often each offer of a merchant can be used per day. */
    public static int dealsPerDay(int tier) {
        return 2 + 2 * Math.max(1, tier);
    }

    /** Price for the buyer at a price factor. */
    public static int price(int base, double factor) {
        return Math.max(1, (int) Math.round(base * factor));
    }

    /** What the merchant pays at a price factor. */
    public static int pay(int base, double factor) {
        return Math.max(1, (int) Math.round(base / factor));
    }
}
