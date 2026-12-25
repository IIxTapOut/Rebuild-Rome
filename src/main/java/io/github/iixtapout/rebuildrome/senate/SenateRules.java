package io.github.iixtapout.rebuildrome.senate;

import java.util.List;

/** Offices, votes and what counts with the fathers of the senate: pure sums (docs/systeme/senat.md). */
public final class SenateRules {
    private SenateRules() {}

    /** The three groups of the senate with their seats and what they care for: old families, the friends of the people, the men of the legions. */
    public enum Party {
        OPTIMATES(120, "monuments"), POPULARES(110, "orders"), MILITARES(70, "camps");

        public final int seats;
        /** A promise to them is kept by this deed. */
        public final String wish;

        Party(int seats, String wish) { this.seats = seats; this.wish = wish; }
    }

    public static final int SEATS = 300;

    /** The ladder of offices; {@link #tier} = stage the player's own city must have reached, {@link #standing} = what the senate must think of him. */
    public enum Office {
        TRIBUNE(0, 0, "tribune"), QUAESTOR(1, 20, "quaestor"), AEDILE(2, 35, "aedilis"), PRAETOR(3, 50, "praetor"), CONSUL(4, 65, "consul"), EMPEROR(5, 0, "imperator");

        public final int tier, standing;
        public final String key;

        Office(int tier, int standing, String key) { this.tier = tier; this.standing = standing; this.key = key; }

        public static Office of(int i) { return values()[Math.clamp(i, 0, values().length - 1)]; }
    }

    /** The next office one can stand for, or null. Emperors are not elected. */
    public static Office next(int office) { return office >= Office.CONSUL.ordinal() ? null : Office.of(office + 1); }

    // ------------------------------------------------------------------ what a deed is worth

    /** What a deed does: {@code standing} in the whole senate, and favour with each of the parties. */
    public record Worth(double standing, int optimates, int populares, int militares) {
        public int of(Party p) { return switch (p) { case OPTIMATES -> optimates; case POPULARES -> populares; case MILITARES -> militares; }; }
    }

    /** Deeds as {@link io.github.iixtapout.rebuildrome.skill.Deeds} counts them; null = the senate does not care. */
    public static Worth worth(String deed) {
        return switch (deed) {
            case "camps" -> new Worth(2, 0, 2, 4);
            case "conquests" -> new Worth(5, -2, 3, 9);
            case "triumphs" -> new Worth(4, 1, 5, 6);
            case "monuments" -> new Worth(3, 6, 2, 0);
            case "trades" -> new Worth(0.15, 1, 0, 0);
            case "alliances" -> new Worth(3, 6, 0, -2);
            case "hunts" -> new Worth(1, 0, 4, 1);
            case "orders" -> new Worth(1.5, 0, 4, 0);
            case "tombs" -> new Worth(1, 3, 0, 0);
            case "arena" -> new Worth(0.5, -1, 3, 1);
            default -> null;
        };
    }

    /** Going to war without asking. */
    public static final Worth UNASKED_WAR = new Worth(-6, -8, -2, 3);
    /** A promise that was not kept, by the party it was made to. */
    public static final int BROKEN_STANDING = 6, BROKEN_FAVOUR = 18;

    public static final int MAX_FAVOUR = 50;

    public static double standing(double s) { return Math.clamp(s, 0, 100); }

    public static int favour(int f) { return Math.clamp(f, -MAX_FAVOUR, MAX_FAVOUR); }

    // ------------------------------------------------------------------ votes

    /** Share of a party that votes yes: its favour, the standing of the man, what it thinks of the matter, and what was done to win it over. */
    public static double share(int favour, double standing, double attitude, double won) {
        return Math.clamp(0.5 + favour / 110.0 + (standing - 50) / 260.0 + attitude + won, 0.03, 0.97);
    }

    /** Votes for it, {@code luck} from −1 to 1. */
    public static int votes(double[] shares, double luck) {
        double n = 0;
        for (Party p : Party.values()) n += p.seats * Math.clamp(shares[p.ordinal()] + 0.04 * luck, 0, 1);
        return (int) Math.round(n);
    }

    public static boolean carried(int votes) { return votes > SEATS / 2; }

    /** How the parties see an office: the higher, the harder, and the old families do not like new men. */
    public static double attitude(Office o, Party p) {
        double hard = 0.03 * o.ordinal();
        return switch (p) { case OPTIMATES -> -hard - 0.06; case POPULARES -> -hard + 0.04; case MILITARES -> -hard + 0.02; };
    }

    // ------------------------------------------------------------------ motions

    /** What a man of rank can bring before the senate: from which office on, the three attitudes, days until the next one. */
    public enum Motion {
        SUBSIDY(Office.QUAESTOR, -0.06, 0.08, -0.02, 4), GAMES(Office.AEDILE, -0.05, 0.2, 0.0, 5), LEGION(Office.PRAETOR, -0.1, -0.05, 0.2, 7),
        WAR(Office.CONSUL, -0.14, -0.04, 0.28, 5), PEACE(Office.CONSUL, 0.16, 0.1, -0.2, 4), ALLIANCE(Office.CONSUL, 0.12, 0.02, -0.06, 5),
        /** The peaceful end: father of the fatherland, with the rights of an emperor. */
        FATHER(Office.CONSUL, -0.3, -0.12, -0.15, 6);

        public final Office from;
        private final double[] attitudes;
        public final int pause;

        Motion(Office from, double o, double p, double m, int pause) { this.from = from; attitudes = new double[]{o, p, m}; this.pause = pause; }

        public double attitude(Party p) { return attitudes[p.ordinal()]; }

        public boolean aimed() { return this == WAR || this == PEACE || this == ALLIANCE; }
    }

    /** What winning a party over adds to its share, and how often it can be done before one vote. */
    public static final double GIFT = 0.07, PROMISE = 0.10;
    public static final int GIFTS = 2;

    public static int giftPrice(int office) { return 20 + 15 * office; }

    /** Campaigns before an election cost more. */
    public static int campaignPrice(int office) { return 30 + 25 * office; }

    /** Days one has for a promise. */
    public static final int PROMISE_DAYS = 8;

    public static int subsidy(int office) { return 60 + 45 * office; }

    /** Men the senate lends. */
    public static int legion(int office) { return 6 + 3 * office; }

    public static final int LOAN_DAYS = 6;

    /** Standing lost for lent men who do not come home. */
    public static double losses(int dead, int of) { return of == 0 ? 0 : Math.min(8, 0.4 * dead + (dead * 2 > of ? 2 : 0)); }

    // ------------------------------------------------------------------ tasks

    /** Kinds of tasks: counted by the deed of the same meaning, or handed over (goods), or looked at (city, colony). */
    public enum Task {
        FOUND("", 0, 10, 60), GOODS("", 0, 4, 25), CAMPS("camps", 0, 5, 35), HUNTS("hunts", 0, 4, 30), ORDERS("orders", 0, 4, 25), TRADES("trades", 0, 3, 20), TOMBS("tombs", 1, 4, 30),
        MONUMENTS("monuments", 1, 6, 45), ALLIANCES("alliances", 1, 6, 40), CONQUESTS("conquests", 2, 8, 80), TRIUMPHS("triumphs", 2, 6, 60), GROW("", 0, 8, 70);

        public final String deed;
        /** From this stage of the player's city on. */
        public final int from;
        public final int standing, pay;

        Task(String deed, int from, int standing, int pay) { this.deed = deed; this.from = from; this.standing = standing; this.pay = pay; }
    }

    /** How often the deed has to be done. */
    public static int goal(Task t, int tier) {
        return switch (t) { case TRADES -> 8 + 4 * tier; case ORDERS -> tier < 2 ? 1 : 2; case CAMPS -> tier < 3 ? 1 : 2; case HUNTS -> tier < 4 ? 1 : 2; default -> 1; };
    }

    /** Goods Rome asks for: item, amount at the first stage. */
    public record Goods(String item, int count) {}

    public static final List<Goods> GOODS = List.of(new Goods("minecraft:wheat", 48), new Goods("minecraft:bread", 24), new Goods("minecraft:oak_log", 64), new Goods("minecraft:iron_ingot", 16),
            new Goods("minecraft:leather", 16), new Goods("minecraft:white_wool", 24), new Goods("minecraft:bricks", 48), new Goods("minecraft:stone_bricks", 64), new Goods("minecraft:cooked_beef", 24));

    public static int amount(Goods g, int tier) { return (int) Math.round(g.count * (1 + 0.4 * tier)); }

    /** Denarii for a task. */
    public static int pay(Task t, int tier) { return (int) Math.round(t.pay * (1 + 0.35 * tier)); }

    /** Days a task may take, and how many can be under way at once. */
    public static final int TASK_DAYS = 12, OPEN = 2, OFFERS = 3, NEW_OFFERS = 3;
    /** A task taken and not done. */
    public static final double FAILED = 2;
}
