package io.github.iixtapout.rebuildrome.monument;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Pure rules for prestige buildings: which definition a blueprint belongs to, bonus totals, and the build check. */
public final class MonumentRules {
    private MonumentRules() {}

    /** Normalises a Structurize/MineColonies blueprint path: "/walls/porta.blueprint" → "walls/porta". */
    public static String normalise(String path) {
        String p = path.replace('\\', '/');
        int roma = p.indexOf("roma/");
        if (roma >= 0) p = p.substring(roma + 5);
        while (p.startsWith("/")) p = p.substring(1);
        if (p.endsWith(".blueprint")) p = p.substring(0, p.length() - ".blueprint".length());
        return p;
    }

    public static Optional<MonumentDefinition> definitionFor(String path, Collection<MonumentDefinition> defs) {
        String p = normalise(path);
        return defs.stream().filter(d -> d.blueprints().contains(p)).findFirst();
    }

    /** Sum of bonuses for the given number of finished buildings per definition id (respecting max and caps). */
    public static Map<Bonus, Integer> total(Map<String, Integer> builtPerDefinition, Collection<MonumentDefinition> defs) {
        Map<Bonus, Integer> sum = new EnumMap<>(Bonus.class);
        for (MonumentDefinition d : defs) {
            int n = Math.min(d.max(), builtPerDefinition.getOrDefault(d.id(), 0));
            if (n <= 0) continue;
            d.bonuses().forEach((b, v) -> sum.merge(b, v * n, Integer::sum));
        }
        sum.replaceAll((b, v) -> Math.min(v, b.cap()));
        return sum;
    }

    /** Adds bonuses given by key (office bonuses from the city tiers) and applies the caps again. */
    public static Map<Bonus, Integer> withExtra(Map<Bonus, Integer> base, Map<String, Integer> extra) {
        Map<Bonus, Integer> sum = new EnumMap<>(Bonus.class);
        sum.putAll(base);
        extra.forEach((k, v) -> {
            Bonus b = Bonus.byKey(k);
            if (b != null) sum.merge(b, v, Integer::sum);
        });
        sum.replaceAll((b, v) -> Math.min(v, b.cap()));
        return sum;
    }

    /**
     * Build check independent of rotation: compares how many blocks of each kind the blueprint has with how many are
     * standing in its area. Each kind counts at most as often as the blueprint needs it.
     *
     * @return share of the blueprint's blocks present (0..1)
     */
    public static double completeness(Map<String, Integer> expected, Map<String, Integer> actual) {
        long need = 0, have = 0;
        for (var e : expected.entrySet()) {
            need += e.getValue();
            have += Math.min(e.getValue(), actual.getOrDefault(e.getKey(), 0));
        }
        return need == 0 ? 0 : (double) have / need;
    }

    /** A building counts as finished from this share of its blocks on (leaves room for small changes by the player). */
    public static final double FINISHED = 0.8;

    /** Applies a percent saving to an amount, never below 1 if the amount was positive. */
    public static int reduce(int amount, int percent) {
        if (amount <= 0 || percent <= 0) return amount;
        return Math.max(1, (int) Math.round(amount * (100 - Math.min(percent, 100)) / 100.0));
    }
}
