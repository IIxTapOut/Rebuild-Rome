package io.github.iixtapout.rebuildrome.military.tactics;

/** How a general draws up his army: blocks of the line, the reserve, where everybody stands. Pure (unit-tested). */
public final class FieldPlan {
    private FieldPlan() {}

    /** Fewer men, or fewer who fight in the ranks, need no general. */
    public static final int ARMY = 20, LINE = 12;
    /** Free ground between two blocks of the line, and how far the reserve stands behind it. */
    public static final double GAP = 2.2, BEHIND = 11;

    /** Men held back: a fifth of an army that can spare them. */
    public static int reserve(int linesmen) { return linesmen < 24 ? 0 : Math.max(5, linesmen / 5); }

    /** Sizes of the blocks from left to right for so many men in the line: about thirteen each, two at least. */
    public static int[] blocks(int men) {
        int n = Math.max(2, Math.min(5, (int) Math.round(men / 13.0)));
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = men / n + (i < men % n ? 1 : 0);
        return out;
    }

    /** Middle of every block, measured to the right from the middle of the line; {@code widths} of the blocks. */
    public static double[] stations(double[] widths) {
        double all = GAP * (widths.length - 1);
        for (double w : widths) all += w;
        double[] out = new double[widths.length];
        double at = -all / 2;
        for (int i = 0; i < widths.length; i++) {
            out[i] = at + widths[i] / 2;
            at += widths[i] + GAP;
        }
        return out;
    }

    /**
     * Whether the reserve goes in: a block of the line is breaking, or the fight has stood for so long that fresh men decide it.
     *
     * @param worst share of its men the weakest block still has, {@code turned}: the enemy has got round one
     * @param ticks since the lines met
     */
    public static boolean commit(double worst, boolean turned, long ticks) { return ticks > 40 && (worst < 0.55 || turned) || ticks > 420; }

    /** Horse against the flank once the lines hold each other fast; at once if the enemy's archers stand open. */
    public static boolean ride(long ticksOfFight, int enemyShooters, int enemies) { return ticksOfFight > (enemyShooters * 3 > enemies ? 0 : 60); }

    /** A people that keeps its head lets the enemy come through its arrows first. */
    public static boolean await(double aggression, int shooters, int enemyShooters, long ticks) { return aggression < 0.5 && shooters >= 4 && shooters > enemyShooters * 1.2 && ticks < 260; }
}
