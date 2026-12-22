package io.github.iixtapout.rebuildrome.diplomacy;

/**
 * What war brings in. Finn, 23.12.2026: war shall make one really rich, as Gaul did Caesar. A conquest pays the whole legion of that
 * time at least twice. Pure (unit-tested); all numbers side by side in docs/systeme/balance.md.
 */
public final class WarSpoils {
    private WarSpoils() {}

    /** Denarii in the treasury of a conquered town: 260, 540, 940, 1460, 2100. */
    public static int treasury(int tier) {
        int t = Math.max(1, tier);
        return 100 + 100 * t + 60 * t * t;
    }

    /** So many market lots of the town's own goods go to the victor's storehouse. */
    public static int lots(int tier) { return 8 * Math.max(1, tier); }

    /** Denarii for every man of a raid or an army that was beaten. */
    public static final int PER_ATTACKER = 8;

    /** The purse of a fallen soldier. @param worth glory for him (8 light infantry … 33 elite) @param roll 0…1 */
    public static int purse(double worth, double roll) {
        return 1 + (int) (Math.min(0.999, Math.max(0, roll)) * (4 + Math.max(0, worth) / 4));
    }
}
