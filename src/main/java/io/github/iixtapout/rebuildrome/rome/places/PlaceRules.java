package io.github.iixtapout.rebuildrome.rome.places;

import io.github.iixtapout.rebuildrome.rome.figures.Figure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * What the places of Rome are good for (docs/systeme/orte.md): talk in the baths, sacrifices, scrolls and dice. Pure (unit-tested).
 *
 * <p>Effects have the names of the abilities ({@code SkillService.value}); {@code industry}, {@code recovery}, {@code votes} and {@code safe_roads}
 * exist only here and with the experts.
 */
public final class PlaceRules {
    private PlaceRules() {}

    // ------------------------------------------------------------------ the baths

    public enum Topic {
        SENATE, WAR, TRADE, GAMES, POETRY, FAMILY, GOSSIP, BUILDING;
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Topic of(String s) { for (Topic t : values()) if (t.id().equals(s)) return t; return null; }
    }

    /** What one fee costs, how many acquaintances are there on a day, and how many matters one can bring up with each. */
    public static final int FEE = 2, GUESTS = 3, OFFERED = 4;
    public static final int LOVED = 6, PLAIN = 1, HATED = -4, FRESH = 1;

    private static final Map<Figure, Topic[][]> TASTE = Map.ofEntries(
            Map.entry(Figure.VARRO, new Topic[][]{{Topic.WAR, Topic.GAMES}, {Topic.POETRY, Topic.GOSSIP}}),
            Map.entry(Figure.RULLUS, new Topic[][]{{Topic.FAMILY, Topic.SENATE}, {Topic.GAMES, Topic.TRADE}}),
            Map.entry(Figure.GALLUS, new Topic[][]{{Topic.SENATE, Topic.GAMES}, {Topic.FAMILY, Topic.TRADE}}),
            Map.entry(Figure.CORVUS, new Topic[][]{{Topic.TRADE, Topic.GOSSIP}, {Topic.WAR, Topic.POETRY}}),
            Map.entry(Figure.MESSALLA, new Topic[][]{{Topic.WAR, Topic.POETRY}, {Topic.TRADE, Topic.GOSSIP}}),
            Map.entry(Figure.NASO, new Topic[][]{{Topic.POETRY, Topic.GOSSIP}, {Topic.WAR, Topic.BUILDING}}),
            Map.entry(Figure.LIVILLA, new Topic[][]{{Topic.GOSSIP, Topic.FAMILY}, {Topic.WAR, Topic.TRADE}}),
            Map.entry(Figure.AURELIA, new Topic[][]{{Topic.TRADE, Topic.BUILDING}, {Topic.SENATE, Topic.POETRY}}),
            Map.entry(Figure.SCAEVA, new Topic[][]{{Topic.WAR, Topic.GAMES}, {Topic.POETRY, Topic.TRADE}}),
            Map.entry(Figure.DENTATUS, new Topic[][]{{Topic.WAR, Topic.BUILDING}, {Topic.SENATE, Topic.POETRY}}),
            Map.entry(Figure.BROCCHUS, new Topic[][]{{Topic.GAMES, Topic.WAR}, {Topic.POETRY, Topic.SENATE}}),
            Map.entry(Figure.APOLLONIOS, new Topic[][]{{Topic.BUILDING, Topic.POETRY}, {Topic.GAMES, Topic.SENATE}}));

    /** 1 = he loves to talk about it, −1 = he does not want to hear of it. */
    public static int taste(Figure f, Topic t) {
        Topic[][] own = TASTE.get(f);
        if (own == null) return 0;
        for (Topic x : own[0]) if (x == t) return 1;
        for (Topic x : own[1]) if (x == t) return -1;
        return 0;
    }

    public static int pleased(Figure f, Topic t, boolean fresh) {
        int k = taste(f, t);
        return k > 0 ? LOVED + (fresh ? FRESH : 0) : k < 0 ? HATED : PLAIN + (fresh ? FRESH : 0);
    }

    /** Who bathes today: always somebody else, and the same all day long. */
    public static List<Figure> bathers(long seed, long day) {
        List<Figure> all = new ArrayList<>(List.of(Figure.values()));
        all.removeIf(f -> !TASTE.containsKey(f));
        java.util.Collections.shuffle(all, new Random(seed * 31 + day * 7919));
        return all.subList(0, GUESTS);
    }

    /** What one could speak about with him today: something he loves, something he hates, and two other matters. */
    public static List<Topic> topics(Figure f, long seed, long day) {
        Random r = new Random(seed * 17 + day * 104729 + f.ordinal() * 31L);
        List<Topic> rest = new ArrayList<>(List.of(Topic.values())), out = new ArrayList<>();
        for (int side = 0; side < 2; side++) out.add(TASTE.get(f)[side][r.nextInt(2)]);
        rest.removeIf(t -> taste(f, t) != 0);
        java.util.Collections.shuffle(rest, r);
        while (out.size() < OFFERED) out.add(rest.remove(0));
        java.util.Collections.shuffle(out, r);
        return out;
    }

    // ------------------------------------------------------------------ the gods

    public enum God {
        JUPITER("minecraft:lightning_rod", Map.of("votes", 14.0, "reputation_gain", 0.2)),
        MARS("minecraft:iron_sword", Map.of("troop_damage", 0.08, "melee_damage", 0.08)),
        MINERVA("minecraft:shield", Map.of("troop_guard", 0.08, "glory", 0.15)),
        MERCURIUS("rebuildrome:denarius", Map.of("trade_price", 0.06, "safe_roads", 0.6)),
        CERES("minecraft:wheat", Map.of("industry", 0.3, "hunger", 0.3)),
        FORTUNA("minecraft:rabbit_foot", Map.of("quest_reward", 0.25, "dodge", 0.05));

        public final String icon;
        public final Map<String, Double> effects;

        God(String icon, Map<String, Double> effects) { this.icon = icon; this.effects = effects; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static God of(String s) { for (God g : values()) if (g.id().equals(s)) return g; return null; }
    }

    public enum Offering {
        FRUITS(0.6), ANIMAL(0.8), GOLD(0.92);
        public final double chance;
        Offering(double chance) { this.chance = chance; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Offering of(String s) { for (Offering o : values()) if (o.id().equals(s)) return o; return null; }
    }

    /** Days a god is with him after a favourable sacrifice. */
    public static final int BLESSED = 3;
    public static final int WHEAT = 16, HONEY = 1, INGOTS = 4;

    /** @param shrine level of the shrine in his house; {@code vestal}: the eldest of the Vestals is his friend */
    public static double favourable(Offering o, int shrine, boolean vestal) { return Math.min(0.98, o.chance + 0.05 * shrine + (vestal ? 0.05 : 0)); }

    /** 2 = favourable, 1 = doubtful (half as long), 0 = the gods are silent. */
    public static int omen(double roll, double favourable) { return roll < favourable ? 2 : roll < favourable + (1 - favourable) * 0.6 ? 1 : 0; }

    // ------------------------------------------------------------------ the scrolls

    public enum Scroll {
        HOMER(2, 20, Map.of("glory", 0.08)),
        LIVIUS(2, 24, Map.of("reputation_gain", 0.1)),
        XENOPHON(2, 28, Map.of("horse_speed", 0.06, "mounted_damage", 0.05)),
        CELSUS(2, 30, Map.of("recovery", 0.25)),
        COLUMELLA(3, 35, Map.of("industry", 0.1)),
        VITRUV(3, 35, Map.of("train_builders", 40.0)),
        CATO(3, 40, Map.of("trade_price", 0.04)),
        FRONTIN(3, 45, Map.of("troop_guard", 0.04)),
        CAESAR(3, 45, Map.of("troop_damage", 0.04)),
        POLYBIOS(4, 50, Map.of("army_limit", 2.0)),
        CICERO(4, 50, Map.of("votes", 8.0));

        public final int days, price;
        public final Map<String, Double> effects;

        Scroll(int days, int price, Map<String, Double> effects) { this.days = days; this.price = price; this.effects = effects; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Scroll of(String s) { for (Scroll x : values()) if (x.id().equals(s)) return x; return null; }
    }

    /** Copyists at work for him at the same time: one, and one more for his own library. */
    public static int copies(int library) { return 1 + (library > 0 ? 1 : 0); }

    /** Everything his reading and a god bring, added up. */
    public static Map<String, Double> boons(Set<Scroll> read, God god) {
        Map<String, Double> out = new java.util.HashMap<>();
        for (Scroll s : read) s.effects.forEach((k, v) -> out.merge(k, v, Double::sum));
        if (god != null) god.effects.forEach((k, v) -> out.merge(k, v, Double::sum));
        return out;
    }

    // ------------------------------------------------------------------ dice

    public static final int GAMES = 5;
    public static final int[] STAKES = {5, 10, 20};

    /** Three alike beat a pair, a pair beats all else; among equals the higher eyes win. */
    public static int worth(int[] d) {
        int[] s = d.clone();
        java.util.Arrays.sort(s);
        if (s[0] == s[2]) return 1000 + s[0];
        if (s[0] == s[1]) return 500 + s[0] * 10 + s[2];
        if (s[1] == s[2]) return 500 + s[1] * 10 + s[0];
        return s[0] + s[1] + s[2];
    }

    /** Which dice the other one throws again when he has to beat {@code goal}: none if he wins already, else all that are not part of a pair and below five. */
    public static boolean[] again(int[] d, int goal) {
        boolean[] out = new boolean[3];
        if (worth(d) > goal) return out;
        for (int k = 0; k < 3; k++) {
            boolean twin = d[k] == d[(k + 1) % 3] || d[k] == d[(k + 2) % 3];
            out[k] = !twin && (goal >= 500 || d[k] < 5);
        }
        if (!out[0] && !out[1] && !out[2]) for (int k = 0; k < 3; k++) out[k] = true;                       // a pair that does not suffice
        else if (goal >= 500 && worth(d) < 500) {                                                          // keeps the highest die, hopes for its twins
            int best = 0;
            for (int k = 1; k < 3; k++) if (d[k] > d[best]) best = k;
            for (int k = 0; k < 3; k++) out[k] = k != best;
        }
        return out;
    }
}
