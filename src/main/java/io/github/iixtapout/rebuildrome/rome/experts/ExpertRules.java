package io.github.iixtapout.rebuildrome.rome.experts;

/** Men who know their trade: what they cost and what they bring (docs/systeme/fachleute.md). Pure (unit-tested). */
public final class ExpertRules {
    private ExpertRules() {}

    public enum Craft {
        CENTURIO("minecraft:iron_sword"), MEDICUS("minecraft:honey_bottle"), ARCHITECT("minecraft:compass"), STEWARD("rebuildrome:denarius"), SPY("minecraft:spyglass");
        public final String icon;
        Craft(String icon) { this.icon = icon; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Craft of(String s) { for (Craft c : values()) if (c.id().equals(s)) return c; return null; }
    }

    /** What he is like. */
    public enum Trait {
        /** Asks for less. */ THRIFTY(0.7, 1), /** Knows his worth. */ PROUD(1.4, 1.5), /** Learns quickly. */ KEEN(1, 2), /** Cheap, and learns nothing. */ IDLE(0.6, 0.4), /** Stays when there is no money. */ LOYAL(1, 1), /** As one would expect. */ PLAIN(1, 1);
        public final double wage, learns;
        Trait(double wage, double learns) { this.wage = wage; this.learns = learns; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Trait of(String s) { for (Trait t : values()) if (t.id().equals(s)) return t; return PLAIN; }
    }

    public static final int BEST = 3, OFFERS = 3, OFFER_DAYS = 3;
    private static final int[] WAGE = {0, 2, 4, 7}, LEARN = {0, 10, 20, Integer.MAX_VALUE};
    /** Days of wages he wants in advance, and days without pay until he leaves. */
    public static final int ADVANCE = 5, PATIENCE = 2, LOYALTY = 6;

    public static int wage(int level, Trait t, double prices) { return Math.max(1, (int) Math.round(WAGE[clamp(level)] * t.wage * prices)); }

    /** Places for experts: one, and one more with every office; without a senate the stage of the city counts. */
    public static int places(int office) { return Math.clamp(1 + office, 1, Craft.values().length); }

    /** Days of work until he knows more. */
    public static int learn(int level) { return LEARN[clamp(level)]; }

    static int clamp(int level) { return Math.clamp(level, 0, BEST); }

    private static double of(int level, double... v) { return v[clamp(level)]; }

    // ---- what the city has of him; level 0 = there is none

    /** Experience a soldier gains by drill every day, up to how much, and what a recruit already brings. */
    public static double drill(int level) { return of(level, 0, 4, 7, 11); }
    public static double drillMost(int level) { return of(level, 0, 60, 90, 118); }
    public static double recruit(int level) { return of(level, 0, 8, 20, 40); }

    /** How much faster wounds heal, and how much of the time a wounded bodyguard still needs. */
    public static double heal(int level) { return of(level, 1, 1.4, 1.8, 2.4); }
    public static double wound(int level) { return of(level, 1, 0.8, 0.65, 0.5); }

    /** What the builders learn every day, and what of the goods the workshop still needs. */
    public static double teach(int level) { return of(level, 0, 40, 80, 140); }
    public static double goods(int level) { return of(level, 1, 0.92, 0.84, 0.75); }

    /** What the works yield more, and what of the pay of the soldiers is left. */
    public static double yield(int level) { return of(level, 1, 1.08, 1.16, 1.25); }
    public static double pay(int level) { return of(level, 1, 0.95, 0.9, 0.85); }

    // ---- the spy

    public enum Mission {
        /** Looks and comes home. */ WATCH(1, 0, 3), /** Sets fire to the stores. */ BURN(2, 1, 10), /** Sets two peoples against each other. */ DISCORD(2, 1, 14);
        public final int days, risk, price;
        Mission(int days, int risk, int price) { this.days = days; this.risk = risk; this.price = price; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Mission of(String s) { for (Mission m : values()) if (m.id().equals(s)) return m; return null; }
    }

    public static double success(Mission m, int level) { return m.risk == 0 ? 1 : of(level, 0, 0.6, 0.75, 0.9); }

    /** Of those that fail, he is caught in so many cases; then everybody knows who sent him. */
    public static double caught(int level) { return of(level, 1, 0.7, 0.55, 0.4); }

    /** Reputation lost when he is caught, prosperity burnt, reputation two peoples lose with each other; days he has to hide. */
    public static final int SCANDAL = 15, DISCORD = 30, HIDES = 3;
    public static final double BURNT = 0.35;
}
