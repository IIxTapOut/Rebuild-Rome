package io.github.iixtapout.rebuildrome.industry;

/** How much the resource buildings bring, how much fits into the storehouse, and what the warehouse is kept filled with. Pure (unit-tested). */
public final class IndustryRules {
    private IndustryRules() {}

    /** Without a storehouse the goods wait at the sites; every storehouse holds so many of each kind. */
    public static final int AT_THE_SITES = 2048, STOREHOUSE = 16384;
    public static final long DAY = 24000;

    /** A bigger city works more: vicus 1, caput imperii 2.5. */
    public static double city(int tierOrder) { return 1 + 0.3 * Math.max(0, tierOrder); }

    /** Output of all buildings of a kind per day. */
    public static double perDay(int base, int buildings, int tierOrder, double factor) {
        return base * Math.max(0, buildings) * city(tierOrder) * factor;
    }

    public static int capacity(int storehouses) { return storehouses <= 0 ? AT_THE_SITES : STOREHOUSE * storehouses; }

    /** What came in since the last time; a slept night counts, but never more than one day at once. */
    public static double produced(double perDay, long since, long now) {
        return perDay * Math.max(0, Math.min(DAY, now - since)) / DAY;
    }

    /** So many of each kind are kept in the warehouse, by its level: small ones must not be clogged. */
    public static int keep(int warehouseLevel) {
        return switch (Math.max(0, warehouseLevel)) { case 0 -> 0; case 1 -> 256; case 2 -> 384; case 3 -> 640; case 4 -> 1024; default -> 1536; };
    }

    /** How many to bring over now. */
    public static int refill(int warehouseLevel, int inWarehouse, double inStore) {
        return (int) Math.max(0, Math.min(Math.floor(inStore), keep(warehouseLevel) - inWarehouse));
    }
}
