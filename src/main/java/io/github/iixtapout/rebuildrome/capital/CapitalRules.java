package io.github.iixtapout.rebuildrome.capital;

/** Strength of a capital in numbers (Finn, 23 December, 14:43: "a touch weaker"). Pure (unit-tested). */
public final class CapitalRules {
    private CapitalRules() {}

    /** Rank of a capital wherever a tier decides about soldiers, armies, spoils and tribute: one above the largest town. */
    public static final int RANK = 6;
    /** Foot soldiers (one in five of the guard) and riders. */
    public static final int FOOT = 28, RIDERS = 8;
    /** Men who replace the fallen, per day. */
    public static final int RECRUITS = 4;
    /** Men a loyal town sends when the capital is attacked, and how many come at most. */
    public static final int HELP_PER_TOWN = 3, HELP_MOST = 15;
    /** Every town of its people the king has lost to another realm weakens him. */
    public static final double LOSS = 0.1, LOSS_MOST = 0.4;
    /** A place where fewer buildings than this find room is given up for a better one. */
    public static final int LOTS = 30;
    /** Score below which a place is worse than none (see {@link #score}). */
    public static final double WORST = -5;
    /** Days until help comes again. */
    public static final int HELP_AGAIN = 3;

    /** Share of the full strength with so many towns lost. */
    public static double strength(int lost) { return 1 - Math.min(LOSS_MOST, LOSS * Math.max(0, lost)); }

    public static int foot(int lost) { return (int) Math.round(FOOT * strength(lost)); }

    public static int riders(int lost) { return (int) Math.round(RIDERS * strength(lost)); }

    public static int help(int loyal) { return Math.min(HELP_MOST, HELP_PER_TOWN * Math.max(0, loyal)); }

    /** What it is worth to a capital if its people can live in all the country around: there its villages will be. */
    public static final double COUNTRY = 90;
    /** Capitals keep so far from each other that each has a realm of its own. */
    public static final int APART = 1900;

    /**
     * How well a place suits a capital; the best of the candidates is taken.
     *
     * @param fitting share of the land around with a fitting biome, {@code span} = difference of height over the city in blocks,
     * @param wet     share of water inside the city, {@code water} = there is water around it
     */
    public static double score(double fitting, int span, double wet, boolean water, boolean wantsWater) {
        // up to twenty blocks are terraces and stairs, beyond that it is a mountain, and no fair country around makes up for that
        double s = 40 * fitting - 0.9 * Math.max(0, span - 6) - 1.6 * Math.max(0, span - 20) - (wet > 0.12 ? 160 * (wet - 0.12) : 0);
        return wantsWater && water && wet < 0.3 ? s + 12 : s;
    }

    /** What a trial plan says about a place: no palace or a single gate spoils it, great buildings, houses and gates are worth something. */
    public static double trial(boolean palace, int great, int lots, int gates) {
        return (palace ? 0 : -60) + (gates < 2 ? -40 : 4 * gates) + 14 * great + 0.4 * lots + (lots < LOTS ? -40 : 0);
    }
}
