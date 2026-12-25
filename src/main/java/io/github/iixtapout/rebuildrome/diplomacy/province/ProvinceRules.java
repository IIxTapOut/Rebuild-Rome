package io.github.iixtapout.rebuildrome.diplomacy.province;

import io.github.iixtapout.rebuildrome.rome.figures.Figure;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Governing conquered towns (docs/systeme/provinzen.md). Every town has a level its unrest tends to: taxes and neglect drive it up, soldiers, a good
 * governor, Roman buildings and years of peace bring it down. Pure (unit-tested).
 */
public final class ProvinceRules {
    private ProvinceRules() {}

    public enum Tax {
        MILD(0.5, -12), USUAL(1, 6), HARD(1.7, 42);
        public final double income, unrest;
        Tax(double income, double unrest) { this.income = income; this.unrest = unrest; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Tax of(String s) { for (Tax t : values()) if (t.id().equals(s)) return t; return USUAL; }
    }

    /** Roman soldiers in the town besides its own guards: what they cost a day, what they do to the unrest, how many more men stand there. */
    public enum Watch {
        NONE(0, 0, 1), COHORT(4, -14, 1.3), LEGION(9, -27, 1.7);
        public final int pay;
        public final double unrest, men;
        Watch(int pay, double unrest, double men) { this.pay = pay; this.unrest = unrest; this.men = men; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Watch of(String s) { for (Watch t : values()) if (t.id().equals(s)) return t; return NONE; }
    }

    /** What a governor changes: unrest, income, loyalty a day. */
    public record Style(double unrest, double income, double loyalty, double pay) {}

    private static final Map<Figure, Style> STYLES = Map.of(
            Figure.VARRO, new Style(-16, 0.9, 0, 0.5),
            Figure.RULLUS, new Style(-8, 1, 0.4, 1),
            Figure.GALLUS, new Style(-15, 0.85, 0.3, 1),
            Figure.CORVUS, new Style(7, 1.4, -0.2, 1),
            Figure.MESSALLA, new Style(-11, 1, 0.5, 1),
            Figure.NASO, new Style(-4, 1.1, 0.8, 1));

    /** Nobody governs: the tax farmers do as they like. */
    private static final Style NOBODY = new Style(9, 1, 0, 1);

    public static Style style(Figure f) { return f == null ? NOBODY : STYLES.getOrDefault(f, NOBODY); }

    /** Only senators are sent out. */
    public static boolean governs(Figure f) { return STYLES.containsKey(f); }

    public enum Work {
        ROAD(80, Map.of("minecraft:cobblestone", 192), 2, -4, 0.1, 0.1),
        TEMPLE(120, Map.of("rebuildrome:marble", 96, "minecraft:stone_bricks", 64), 3, -8, 0, 0.5),
        MARKET(110, Map.of("minecraft:oak_log", 96, "minecraft:bricks", 64), 3, 0, 0.25, 0.2),
        BATHS(150, Map.of("rebuildrome:marble", 128, "minecraft:stone_bricks", 128), 4, -11, 0, 0.6),
        FORT(140, Map.of("minecraft:stone_bricks", 256), 3, -8, 0, 0);

        public final int price, days;
        public final Map<String, Integer> goods;
        public final double unrest, income, loyalty;

        Work(int price, Map<String, Integer> goods, int days, double unrest, double income, double loyalty) {
            this.price = price; this.goods = goods; this.days = days; this.unrest = unrest; this.income = income; this.loyalty = loyalty;
        }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Work of(String s) { for (Work w : values()) if (w.id().equals(s)) return w; return null; }
        /** Its blueprint of the package Roma; null for the road. */
        public String blueprint() { return switch (this) { case ROAD -> null; case TEMPLE -> "religion/temple"; case MARKET -> "civic/mercatus"; case BATHS -> "civic/thermae"; case FORT -> "military/castellum"; }; }
    }

    public static final int PER_RANK = 10, START = 45, WARNING = 70, REVOLT = 85, CIVITAS = 100, TERM = 12;
    /** A town that has become Roman: income, unrest, votes in the senate for up to so many of them. */
    public static final double CITIZENS_INCOME = 1.25;
    public static final int CITIZENS_CALM = 25, CITIZENS_VOTES = 6, CITIZENS_MOST = 3;

    /** Where the unrest is heading. {@code far} = blocks to the nearest city of the player's or to Rome, {@code wars} he is in, {@code factor} from the settings. */
    public static double heading(Tax tax, Watch watch, Figure governor, Set<Work> works, double loyalty, double far, int wars, double factor) {
        double v = 30 + tax.unrest + watch.unrest + style(governor).unrest + Math.min(12, far / 200) + Math.min(9, wars * 3) - loyalty * 0.2 - (loyalty >= CIVITAS ? CITIZENS_CALM : 0);
        for (Work w : works) v += w.unrest;
        return Math.clamp(v * factor, 0, 100);
    }

    /** A sixth of the way every day, and a little luck. */
    public static double next(double unrest, double heading, double luck) { return Math.clamp(unrest + (heading - unrest) / 6 + luck * 2.5, 0, 100); }

    /** Peace makes Romans of them; anger undoes it, slowly. A town that has become Roman stays it. */
    public static double loyal(double loyalty, double unrest, Figure governor, Set<Work> works) {
        if (loyalty >= CIVITAS) return CIVITAS;
        double by = unrest >= WARNING ? -1.5 : unrest >= 55 ? 0 : (55 - unrest) / 30 + style(governor).loyalty;
        if (by > 0) for (Work w : works) by += w.loyalty;
        return Math.clamp(loyalty + by, 0, CIVITAS);
    }

    /** Denarii a day before the soldiers are paid. */
    public static int income(int rank, Tax tax, Figure governor, Set<Work> works, double loyalty) {
        double f = tax.income * style(governor).income * (1 + loyalty / 400) * (loyalty >= CIVITAS ? CITIZENS_INCOME : 1), more = 1;
        for (Work w : works) more += w.income;
        return (int) Math.round(PER_RANK * rank * f * more);
    }

    public static int pay(Watch watch, Figure governor, Set<Work> works) { return (int) Math.round(watch.pay * style(governor).pay * (works.contains(Work.FORT) ? 0.6 : 1)); }

    /** Chance a day that they rise in arms. Soldiers may keep them down. */
    public static double revolt(double unrest) { return unrest < REVOLT ? 0 : 0.25 + (unrest - REVOLT) / 40; }

    public static double held(Watch watch, Set<Work> works) { return watch.ordinal() * 0.3 + (works.contains(Work.FORT) ? 0.2 : 0); }

    public static Set<Work> none() { return EnumSet.noneOf(Work.class); }
}
