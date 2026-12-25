package io.github.iixtapout.rebuildrome.rome.ludus;

import java.util.Random;

/** Pure sums of the player's school of gladiators (docs/systeme/gladiatorenschule.md): what a man can do, how he learns, what he earns, what he is worth. */
public final class LudusRules {
    private LudusRules() {}

    /** What the men practise: how hard one hits, how much one can take, how one pleases the crowd. */
    public enum Craft { POWER, GUARD, SHOW;
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Names of the ranks in a school, from the newcomer to the first post. */
    public enum Grade { NOVICIUS, TIRO, VETERANUS, SECUNDUS, PRIMUS;
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** DUEL: one against one; PAIR: two against two, the player may be one of them; BEAST: against a lion or bear; LAST: without mercy, for twice the money. */
    public enum Terms { DUEL(1), PAIR(1.9), BEAST(1.15), LAST(2.1);
        public final double pays;
        Terms(double pays) { this.pays = pays; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Cells of the school at each of its three stages. */
    private static final int[] CELLS = {0, 3, 5, 7};
    public static final int STAGES = 3, PRICE = 220;
    private static final int[] BUILDS = {0, 0, 140, 240};
    /** Days between two markets, and between two rounds of challenges. */
    public static final int MARKET_DAYS = 3, MARKET = 3, OFFER_DAYS = 2, OFFERS = 3;
    /** What a man with middling skill has of everything; there he is as strong as all others of his kind. */
    static final double USUAL = 30;

    public static int cells(int stage) { return CELLS[Math.clamp(stage, 0, STAGES)]; }

    /** What the next stage costs. */
    public static int build(int next) { return next < 2 || next > STAGES ? 0 : BUILDS[next]; }

    /** What Brocchus asks for his school: a friend pays a third less. */
    public static int price(int regard) { return (int) Math.round(PRICE * (1 - Math.clamp(regard, -20, 60) / 180.0)); }

    // ------------------------------------------------------------------ what he can do

    public static double blows(double power) { return 0.79 + 0.7 * power / 100; }

    public static double body(double guard) { return 0.79 + 0.7 * guard / 100; }

    /** How good he is compared to others of his kind, as a factor on the rating of the kind (see {@code ArenaGameTests.arena_balance}, measured). */
    public static double strength(double power, double guard) { return Math.pow(blows(power) * body(guard), WORTH); }

    /** So that {@link #SURE} times this is what was measured: 1.4 times as hard blows win seven times out of ten. */
    static final double WORTH = 0.61, SURE = 5;

    /** Chance to win if equal men of both kinds would win with {@code kinds}, and one is {@code a}, the other {@code b} times as good as usual. */
    public static double chance(double kinds, double a, double b) {
        double k = Math.clamp(kinds, 0.02, 0.98), odds = k / (1 - k) * Math.pow(a / b, SURE);
        return Math.clamp(odds / (1 + odds), 0.03, 0.97);
    }

    public static Grade grade(double power, double guard, double show, int wins) {
        double m = (power + guard + show) / 3;
        if (m >= 72 && wins >= 10) return Grade.PRIMUS;
        if (m >= 56 && wins >= 6) return Grade.SECUNDUS;
        if (m >= 38 && wins >= 3) return Grade.VETERANUS;
        return wins >= 1 ? Grade.TIRO : Grade.NOVICIUS;
    }

    // ------------------------------------------------------------------ practice

    /** As far as somebody of this talent (0–3) gets. */
    public static double most(int talent) { return 55 + 15 * Math.clamp(talent, 0, 3); }

    /** What a day in the school adds. {@code lessons} 0–3: how good the teacher is; {@code main}: it is what he practises. */
    public static double practice(double now, int talent, double lessons, boolean main, boolean paid) {
        double left = 1 - now / most(talent);
        return left <= 0 ? 0 : Math.min(most(talent) - now, (main ? 5.5 : 1.1) * (1 + 0.3 * lessons) * Math.pow(left, 0.6) * (paid ? 1 : 0.3));
    }

    /** What a fight before the crowd teaches. */
    public static double lesson(double now, int talent, double strong) {
        double left = 1 - now / most(talent);
        return left <= 0 ? 0 : 2.5 * Math.clamp(strong, 0.5, 2) * left;
    }

    // ------------------------------------------------------------------ the fight and after

    /** Denarii for a victory over somebody of this strength (a Thraex = 1). A loser gets a quarter. */
    public static int purse(double foe, Terms terms, double fame, double show, boolean great) {
        return (int) Math.round((9 + 17 * foe) * terms.pays * (1 + fame / 140) * (0.85 + show / 250) * (great ? 1.5 : 1));
    }

    public static int consolation(int purse) { return purse / 4; }

    public static double fame(double fame, boolean won, double foe, double own, double show, Terms terms) {
        double by = won ? (4 + 5 * Math.clamp(foe / Math.max(0.2, own), 0.4, 2)) * (0.6 + show / 110) * (terms == Terms.LAST ? 1.6 : 1) : -2;
        return Math.clamp(fame + by, 0, 100);
    }

    /** The crowd forgets. */
    public static double faded(double fame) { return Math.max(0, fame - 0.6); }

    /** Days he has to lie in bed. {@code left}: share of his health at the end; {@code physician} 0–3. */
    public static int hurt(boolean won, double left, double guard, int physician) {
        double days = won ? left < 0.3 ? 1 : 0 : 3.4 - guard / 45;
        return days <= 0 ? 0 : (int) Math.max(1, Math.round(days - physician * 0.6));
    }

    /** A fight without mercy: how likely the loser does not get up again. The crowd wants to see those again whom it loves. */
    public static double death(double guard, double fame) { return Math.clamp(0.6 - guard / 400 - fame / 300, 0.08, 0.6); }

    public static int keep(Grade g) { return 1 + g.ordinal() / 2; }

    /** What another school pays for him. */
    public static int worth(double kind, double power, double guard, double show, double fame, int talent) {
        return (int) Math.round(6 + 24 * kind * strength(power, guard) + show * 0.12 + fame * 0.7 + 5 * talent);
    }

    public static int asks(int worth, int regard) { return (int) Math.round(worth * (1.2 - Math.clamp(regard, 0, 60) / 300.0)); }

    // ------------------------------------------------------------------ the wooden sword

    /** He has earned his freedom. */
    public static boolean earned(int wins, double fame) { return wins >= 5 || fame >= 60; }

    /** How good a teacher he becomes, 0.5–3. */
    public static double lessons(double power, double guard, double show, int wins) { return Math.clamp((power + guard + show) / 90 + wins / 25.0, 0.5, 3); }

    /** Favour of the people for setting free somebody they know. */
    public static int thanks(double fame) { return (int) Math.round(3 + fame / 8); }

    /** Glory of a bodyguard who has spent his years in the arena. */
    public static double glory(double power, double guard, double show) { return (power + guard + show) * 2; }

    // ------------------------------------------------------------------ those who come

    /** Power, guard, show of somebody new. {@code grown}: the older the player's school, the better are those who come. */
    public static double[] talentless(Random r, double grown) {
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) v[i] = Math.clamp(8 + r.nextDouble() * 22 + grown * (6 + r.nextDouble() * 10), 5, 60);
        return v;
    }

    public static int talent(Random r) { double x = r.nextDouble(); return x < 0.2 ? 0 : x < 0.6 ? 1 : x < 0.9 ? 2 : 3; }

    /** Somebody who has been a soldier already; {@code rating} as in the arena of a city. */
    public static double[] captive(Random r, double rating) {
        double base = Math.clamp((rating - 0.7) * 38, 0, 45);
        return new double[]{10 + base + r.nextDouble() * 12, 8 + base + r.nextDouble() * 12, 4 + r.nextDouble() * 14};
    }

    /** Strength of an opponent for somebody this good: mostly a little weaker or stronger. */
    public static double opponent(double own, Random r) { return own * (0.72 + r.nextDouble() * 0.56); }

    /** Power and guard (equal) with which somebody of this kind is as strong as {@code rating}. */
    public static double skill(double kind, double rating) {
        double f = Math.pow(rating / kind, 1 / WORTH);
        return Math.clamp((Math.sqrt(f) - 0.79) / 0.7 * 100, 0, 100);
    }
}
