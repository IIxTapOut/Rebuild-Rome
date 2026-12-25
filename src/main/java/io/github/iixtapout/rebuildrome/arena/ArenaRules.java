package io.github.iixtapout.rebuildrome.arena;

/** Pure rules of the games: odds, purses, the favour of the crowd and how the challenges after the career grow. */
public final class ArenaRules {
    private ArenaRules() {}

    public static final int[] STAKES = {5, 20, 50};
    /** The book keeps this share of every bet. */
    static final double MARGIN = 0.06;
    /** Winnings of a bout that has been won before. */
    static final double AGAIN = 0.4;
    /** Good and bad days of the gladiators in show fights: spread of health and strength. */
    static final double FORM = 0.2;
    /** Gladiators among themselves hit harder, otherwise two men with large shields would fight for minutes. */
    /** How often a gladiator catches the blow of another one with his shield. */
    private static final double BLOCKS = 0.5, HOOKED = 0.28;

    static double blocks(boolean hook) { return hook ? HOOKED : BLOCKS; }

    static final float SHOW_BLOWS = 2.1f, NET_BLOWS = 1.3f;
    /** How surely the stronger one wins (measured, see ArenaGameTests.arena_balance). */
    static final double SURE = 5;
    /** Favour lost per day. */
    static final double FADE = 4;
    static final int GAMES_PRICE = 100, GAMES_REST = 3;

    /** Chance of the first side to win: a fifth stronger wins seven times out of ten. */
    public static double chance(double a, double b) {
        double x = Math.pow(a, SURE), y = Math.pow(b, SURE);
        return x + y <= 0 ? 0.5 : x / (x + y);
    }

    /** What a denarius on this side brings if it wins, in tenths (16 = 1.6 for 1). */
    public static int odds(double chance) {
        return Math.clamp((long) ((1 - MARGIN) / chance * 10), 11, 90);
    }

    public static int payout(int stake, int odds) { return stake * odds / 10; }

    /** The crowd's favour (0–100) makes purses up to twice as large. */
    public static int purse(int denarii, double favour, boolean again) {
        return Math.max(1, (int) Math.round(denarii * (1 + favour / 100) * (again ? AGAIN : 1)));
    }

    /**
     * @param foes   rating of all opponents together
     * @param health share of his health the winner has left: a narrow victory is loved most
     */
    public static double cheer(double foes, double health) { return 3 + 3 * foes + 5 * (1 - Math.clamp(health, 0, 1)); }

    public static double faded(double favour, double days) { return Math.max(0, favour - FADE * Math.max(0, days)); }

    /** Strength of the opponents in the endless challenge after {@code wins} victories in a row. */
    public static double challenge(int wins) { return 2 + 0.6 * wins; }

    public static int challengePurse(int wins) { return 30 + 8 * Math.min(wins, 20); }
}
