package io.github.iixtapout.rebuildrome.military.veteran;

/** Experience of the player's soldiers: ranks, what they bring, and when a man moves up into the next unit. Pure (unit-tested). */
public final class VeteranRules {
    private VeteranRules() {}

    /** Experience for Miles, Veteranus, Evocatus; a battle of ten against ten brings a man about 35. */
    private static final int[] NEEDED = {0, 40, 120, 260};
    public static final int HIGHEST = 3;
    /** With this rank he moves up (Hastatus → Princeps → Triarius) and starts there as a Miles. */
    public static final int PROMOTION = 2, STARTS_AS = 1;
    /** Share of a victory for the comrades around, and what a triumph is worth. */
    public static final double COMRADES = 0.2, TRIUMPH = 25;
    public static final double DAMAGE = 0.05, GUARD = 0.04, HEALTH = 2;

    public static int rank(double xp) {
        int r = 0;
        while (r < HIGHEST && xp >= NEEDED[r + 1]) r++;
        return r;
    }

    public static int needed(int rank) {
        return NEEDED[Math.max(0, Math.min(HIGHEST, rank))];
    }

    /** Way to the next rank, 0–1; 1 at the top. */
    public static double progress(double xp) {
        int r = rank(xp);
        return r == HIGHEST ? 1 : (xp - NEEDED[r]) / (NEEDED[r + 1] - NEEDED[r]);
    }

    /** Factor on the damage a man of this rank deals, and on what he takes. */
    public static double dealt(int rank) { return 1 + DAMAGE * rank; }

    public static double taken(int rank) { return 1 - GUARD * rank; }

    public static String id(int rank) {
        return switch (rank) { case 1 -> "miles"; case 2 -> "veteranus"; case 3 -> "evocatus"; default -> "tiro"; };
    }
}
