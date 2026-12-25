package io.github.iixtapout.rebuildrome.military.recruit;

/** Pure rules of the daily pay: a twentieth of what the men cost when they were hired. Numbers: docs/systeme/balance.md. */
public final class StipendRules {
    private StipendRules() {}

    /** Share of the hiring price a soldier gets every day. */
    static final double SHARE = 0.05;
    /** Days without pay the men put up with before they fight worse. */
    static final int PATIENCE = 1;
    /** What unpaid men lack in damage. */
    static final double GRUDGE = 0.10;

    /** Denarii due today for men who cost {@code prices} denarii altogether when they were hired; {@code factor} = price factor of the settings. */
    public static int due(int prices, double factor) {
        return prices <= 0 || factor <= 0 ? 0 : Math.max(1, (int) Math.round(prices * SHARE * factor));
    }

    public static boolean grumbling(int unpaidDays) { return unpaidDays > PATIENCE; }
}
