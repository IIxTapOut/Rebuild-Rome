package io.github.iixtapout.rebuildrome.military.field;

/** Pure numbers of field camps, the standard and the triumph (unit tests). */
public final class CastraRules {
    private CastraRules() {}

    /** Half size of the camp inside the rampart. */
    public static final int RADIUS = 13;
    /** Camps per player; the oldest is given up when a new one is pitched. */
    public static final int MAX_CAMPS = 6;
    /** No camp closer than this to another camp, a settlement or a colony centre. */
    public static final int MIN_DISTANCE = 64;
    /** Largest height difference of the ground under a camp. */
    public static final int MAX_SPAN = 5;
    /** Ticks between two marches (travel) of the same player. */
    public static final int TRAVEL_COOLDOWN = 1200;
    /** Own soldiers within this distance march along. */
    public static final int ESCORT_RADIUS = 20;
    /** The standard inspires own soldiers within this distance. */
    public static final int AQUILA_RADIUS = 24;
    /** Blocks per tick the head of a triumphal procession walks. */
    public static final double TRIUMPH_SPEED = 0.12;

    /** Roman numeral for camp names (1..3999). */
    public static String roman(int n) {
        int[] v = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] s = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length; i++) while (n >= v[i]) { b.append(s[i]); n -= v[i]; }
        return b.toString();
    }

    /** Reputation every realm grants after a triumph: more for more victories, double through a triumphal arch. */
    public static int triumphReputation(int victories, boolean throughArch) {
        int base = Math.min(15, 4 + 3 * victories);
        return throughArch ? base * 2 : base;
    }
}
