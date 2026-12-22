package io.github.iixtapout.rebuildrome.retinue;

import java.util.Map;

/** Ranks, traits and recovery of the player's bodyguards and his horse. Pure (unit-tested). */
public final class RetinueRules {
    private RetinueRules() {}

    public static final int MAX_LEVEL = 12;
    /** Experience from rank 1 to 2; every further step costs as much more. An enemy soldier is worth 8–25. */
    public static final int STEP = 40;
    /** Without a camp or town he has to mend himself by the roadside. */
    public static final double NO_CAMP = 2;
    /** Health share with which a wounded one is brought in. */
    public static final double LEFT_OVER = 0.1;

    /** Experience needed altogether for a rank. */
    public static int experience(int level) {
        return STEP * level * (level - 1) / 2;
    }

    public static int level(double xp) {
        int l = 1;
        while (l < MAX_LEVEL && xp >= experience(l + 1)) l++;
        return l;
    }

    public static int spent(Map<String, Integer> ranks) {
        return ranks.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** One point per rank, the first one included. */
    public static int free(int level, Map<String, Integer> ranks) {
        return Math.max(0, level - spent(ranks));
    }

    /** Why a trait can (not) be learnt: LEVEL = his rank is too low. */
    public enum Answer { OK, MAXED, NO_POINTS, LEVEL }

    public static Answer check(int most, int needsLevel, int rank, int level, int free) {
        if (rank >= most) return Answer.MAXED;
        if (level < needsLevel) return Answer.LEVEL;
        return free < 1 ? Answer.NO_POINTS : Answer.OK;
    }

    /** Ticks until a wounded one is well again. */
    public static long recovery(double minutes, boolean camp, double faster) {
        return Math.max(200, Math.round(minutes * 1200 * (camp ? 1 : NO_CAMP) * (1 - Math.min(0.8, faster))));
    }

    /** Share of his health while he recovers. */
    public static double health(long woundedAt, long healedAt, long now) {
        if (healedAt <= woundedAt || now >= healedAt) return 1;
        double part = Math.max(0, now - woundedAt) / (double) (healedAt - woundedAt);
        return LEFT_OVER + (1 - LEFT_OVER) * part;
    }
}
