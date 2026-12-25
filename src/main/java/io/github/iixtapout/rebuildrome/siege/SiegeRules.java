package io.github.iixtapout.rebuildrome.siege;

/** Pure numbers of the siege: how much a gate stands, what a ram does to it, who is needed for it. See docs/systeme/belagerung.md. */
public final class SiegeRules {
    private SiegeRules() {}

    /** Strength of a gate of a village (by its tier) and of a capital or the player's city. */
    public static int gate(int tier, boolean capital) { return capital ? 340 : 120 + 20 * Math.max(1, Math.min(5, tier)); }

    /** Men at the ram, at most and at least; a player pushing counts as two. */
    public static final int CREW = 6, LEAST = 2;
    /** Ticks between two blows of the ram. */
    public static final int SWING = 45;

    public static int blow(int crew) { return crew < LEAST ? 0 : 8 + 2 * Math.min(CREW, crew); }

    /** An explosion of this radius (TNT 4, creeper 3) right at the gate; nothing from ten blocks on. */
    public static int blast(double radius, double distance) { return (int) Math.round(Math.max(0, 1 - distance / 10) * radius * 12); }

    /** What an axe or a sword does to the timber with one blow. */
    public static int chop(double attackDamage) { return Math.max(1, (int) Math.round(attackDamage / 4)); }

    /** 0 = sound … 3 = about to give way. */
    public static int wear(int left, int full) { return left * 4 > full * 3 ? 0 : left * 2 > full ? 1 : left * 4 > full ? 2 : 3; }

    /** Pace of the ram in blocks per tick. */
    public static double pace(int crew) { return crew < LEAST ? 0 : 0.05 + 0.012 * Math.min(CREW, crew); }

    /** Enemies this near close the gates; this far away (and for this many ticks) they open again. */
    public static final double CLOSE = 44, OPEN = 60;
    public static final int CALM = 600;
    /** A broken gate is mended when it has been quiet for so long. */
    public static final int MEND = 24000;

    /** Rams and ladders an army of this size brings before a closed gate. */
    public static int rams(int men) { return men >= 6 ? 1 : 0; }
    public static int ladders(int men) { return men < 5 ? 0 : Math.min(3, 1 + men / 12); }
}
