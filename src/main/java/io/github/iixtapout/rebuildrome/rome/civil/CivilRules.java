package io.github.iixtapout.rebuildrome.rome.civil;

import java.util.Map;

/**
 * Numbers of the civil war and of what comes after it (docs/systeme/buergerkrieg.md). Pure (unit-tested).
 */
public final class CivilRules {
    private CivilRules() {}

    // ------------------------------------------------------------------ the generals

    /** What a general asks for his sword, to be paid when the war is won. */
    public enum Want {
        /** Coins. */
        GOLD,
        /** A high office: the old families do not like it. */
        OFFICE,
        /** A province to himself: it takes its share of the taxes of the empire. */
        PROVINCE,
        /** Land for his veterans: grain, wood and stone. */
        LAND,
        /** To ride through Rome himself. */
        TRIUMPH;
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public enum Side { YOURS, WAITS, ROME }

    public static final int YOURS = 25, AGAINST = -12;
    /** A letter with a present may be sent every so many days. */
    public static final int LETTERS = 2;
    public static final int PROMISE = 28, RIVAL = 45, WON = 10, LOST = 8;
    /** Days after the victory until a promise has to be kept. */
    public static final int DUE = 8;
    public static final int GOLD = 160, TRIUMPH = 90, OFFICE_OPTIMATES = 12, OFFICE_POPULARES = 5;
    public static final double PROVINCE_SHARE = 0.15;
    public static final Map<String, Integer> LAND = Map.of("minecraft:wheat", 128, "minecraft:oak_log", 64, "minecraft:stone_bricks", 64);

    /**
     * Where a general stands, −100 to 100.
     *
     * @param own    what the player has done for him or to him, {@code regard} what he thinks of him if they know each other
     * @param share  the player's part of all men who have taken a side, 0 to 1
     */
    public static double lean(General g, double own, int militares, int party, int regard, double share, boolean rival) {
        double v = g.base + own + militares * 0.35 + party * 0.25 + (g.figure != null ? regard * 0.45 : 0) + (g == General.CAECINA ? (share - 0.5) * 60 : 0) - (rival ? RIVAL : 0);
        return Math.clamp(v, -100, 100);
    }

    public static Side side(double lean) { return lean >= YOURS ? Side.YOURS : lean <= AGAINST ? Side.ROME : Side.WAITS; }

    public static int present(int given) { return 40 * (1 + Math.min(given, 4)); }

    /** The first presents count, later ones are taken for granted. */
    public static int pleased(int given) { return given == 0 ? 9 : given == 1 ? 7 : given == 2 ? 5 : 2; }

    // ------------------------------------------------------------------ the war

    /** Rome's army in the field: what the senate has under arms and the legions of its generals. More is not brought into one battle. */
    public static int field(int romans, double strength) { return (int) Math.clamp(Math.round((16 + romans * 0.35) * strength), 8, 56); }

    /** Men of the generals on the player's side who come to a battle. */
    public static int allies(int yours) { return Math.min(26, (int) Math.round(yours * 0.35)); }

    /** Men sent against the player's city. */
    public static int strike(int romans, double strength) { return (int) Math.clamp(Math.round((10 + romans * 0.12) * strength), 6, 30); }

    public static final int STRIKE_EVERY = 3;

    /** The gate, the street, the forum. With friends among the people somebody opens the gate. */
    public static int[] city(double strength, boolean friends) {
        int[] n = {18, 16, 22};
        for (int i = 0; i < 3; i++) n[i] = Math.max(4, (int) Math.round(n[i] * strength));
        if (friends) n[0] = Math.max(3, n[0] / 2);
        return n;
    }

    /** An army that has lost so many runs. */
    public static boolean broken(int left, int of, boolean leader) { return left <= of * (leader ? 0.25 : 0.5); }

    /** Pardon after three lost battles is cheaper: the senate has had enough, too. */
    public static int mercy(int price, int lost) { return lost >= 3 ? price / 2 : price; }

    // ------------------------------------------------------------------ the emperor

    public static final int[] TAX = {18, 38, 60}, SPENT = {0, 8, 18};
    public static final double[] TAX_MOOD = {1, 0, -1.2}, SPENT_MOOD = {-2, 0, 2};

    /** Denarii a day; {@code shares} = provinces promised to generals. */
    public static int income(int tax, int shares) { return (int) Math.round(TAX[tax] * Math.max(0.2, 1 - shares * PROVINCE_SHARE)); }

    public static int spent(int dole, int pay, int court) { return SPENT[dole] + SPENT[pay] + SPENT[court]; }

    /** How the favour of a party moves a day. Everything wears off a little: nobody is grateful for long. */
    public static double mood(int tax, int spent, int favour) { return TAX_MOOD[tax] + SPENT_MOOD[spent] - Math.signum(favour) * (Math.abs(favour) > 25 ? 0.6 : 0.2); }

    /** Chance a day that a general rises. {@code lean} of the least content one, {@code quiet} days since the last trouble. */
    public static double usurper(double lean, int militares, int quiet, double factor) {
        if (quiet < 6 || lean >= 10 || factor <= 0) return 0;
        return Math.clamp((0.05 + (10 - lean) / 220 + Math.max(0, -militares) / 250.0) * factor, 0, 0.4);
    }

    /** Chance a day that senators whisper. */
    public static double plot(int optimates, boolean lists, int quiet, double factor) {
        if (quiet < 4 || factor <= 0) return 0;
        return Math.clamp((Math.max(0, -5 - optimates) / 150.0 + (lists ? 0.05 : 0)) * factor, 0, 0.3);
    }

    /** Men of a usurper. */
    public static int rising(int men, double strength) { return (int) Math.clamp(Math.round((8 + men) * strength), 8, 48); }

    /** Days until a usurper who is left alone stands before Rome. */
    public static final int PATIENCE = 6;
}
