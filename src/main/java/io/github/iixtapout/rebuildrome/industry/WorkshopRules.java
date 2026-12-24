package io.github.iixtapout.rebuildrome.industry;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What the workshop of the storehouse needs to make a thing: recipes are followed back until only goods are left that the storehouse
 * keeps. Trifles (dye, string, straw) are not counted. Pure (unit-tested): things and goods are plain ids.
 */
public final class WorkshopRules {
    /** A way to make {@code count} pieces; each part may be any one of its choices. */
    public record Recipe(List<List<String>> parts, int count) {}

    private static final int DEEP = 6;

    private final Predicate<String> good, trifle;
    private final Function<String, List<Recipe>> recipes;
    private final Map<String, Map<String, Double>> known = new HashMap<>();
    private static final Map<String, Double> IMPOSSIBLE = Map.of("", Double.POSITIVE_INFINITY);

    public WorkshopRules(Predicate<String> good, Predicate<String> trifle, Function<String, List<Recipe>> recipes) {
        this.good = good;
        this.trifle = trifle;
        this.recipes = recipes;
    }

    /** Goods for one piece, null if the workshop cannot make it. A good itself costs one of itself, a trifle nothing. */
    public Map<String, Double> cost(String thing) {
        Map<String, Double> c = cost(thing, 0, new HashSet<>());
        return c == IMPOSSIBLE ? null : c;
    }

    private Map<String, Double> cost(String thing, int depth, Set<String> under) {
        if (good.test(thing)) return Map.of(thing, 1.0);
        if (trifle.test(thing)) return Map.of();
        Map<String, Double> k = known.get(thing);
        if (k != null) return k;
        if (depth >= DEEP || !under.add(thing)) return IMPOSSIBLE;
        Map<String, Double> best = IMPOSSIBLE;
        for (Recipe r : recipes.apply(thing)) {
            Map<String, Double> sum = new HashMap<>();
            for (List<String> part : r.parts) {
                Map<String, Double> least = IMPOSSIBLE;
                for (String choice : part) {
                    Map<String, Double> c = cost(choice, depth + 1, under);
                    if (pieces(c) < pieces(least)) least = c;
                }
                if (least == IMPOSSIBLE) { sum = null; break; }
                Map<String, Double> to = sum;
                least.forEach((g, n) -> to.merge(g, n / r.count, Double::sum));
            }
            if (sum != null && pieces(sum) < pieces(best)) best = Map.copyOf(sum);
        }
        under.remove(thing);
        if (best != IMPOSSIBLE || depth == 0) known.put(thing, best);          // deeper down a way may only have been barred by the way here
        return best;
    }

    private static double pieces(Map<String, Double> c) {
        double n = 0;
        for (double v : c.values()) n += v;
        return n;
    }

    /** How many of {@code wanted} pieces the goods in store are enough for. */
    public static int affordable(Map<String, Double> cost, Map<String, Double> store, int wanted) {
        double n = wanted;
        for (var e : cost.entrySet()) n = Math.min(n, store.getOrDefault(e.getKey(), 0.0) / e.getValue() + 1e-6);
        return (int) Math.max(0, Math.floor(n));
    }
}
