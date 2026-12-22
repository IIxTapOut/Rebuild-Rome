package io.github.iixtapout.rebuildrome.trade.market;

/** Prices of the city's own market. Pure (unit-tested); how they fit to income and war: docs/systeme/balance.md. */
public final class CityMarketRules {
    private CityMarketRules() {}

    /** Buildings and skills together never take more off: gold must stay dearer than what the mint makes of it. */
    public static final double LEAST = 0.75;
    public static final int MOST_LOTS = 64;

    /** @param buildings percent (market hall, harbour …) @param skill share 0…1 @param pace price factor of the settings */
    public static double factor(int buildings, double skill, double pace) {
        return Math.max(LEAST, (100 - Math.max(0, buildings)) / 100.0 * (1 - Math.max(0, skill))) * pace;
    }

    /** Denarii for so many lots; rounded up over the whole purchase, so that small lots profit from a discount too. */
    public static int cost(int price, int lots, double factor) {
        return lots <= 0 ? 0 : Math.max(1, (int) Math.ceil(price * lots * factor - 1e-9));
    }

    /** How many lots he can buy: as many as he wants, can pay and has room for. */
    public static int lots(int wanted, int price, double factor, int denarii, int count, int room) {
        int n = Math.min(Math.min(wanted, MOST_LOTS), room / count);
        while (n > 0 && cost(price, n, factor) > denarii) n--;
        return Math.max(0, n);
    }
}
