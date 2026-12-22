package io.github.iixtapout.rebuildrome.monument;

import java.util.Collection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Roman town houses (domus, insula) in five levels: which level a city may build, and what they are worth. Unit-tested. */
public final class HouseRules {
    public static final int MAX_LEVEL = 5;
    /** So many houses count for the prestige of a city. */
    public static final int COUNTED = 10;
    private static final Pattern HOUSE = Pattern.compile("(civil/(?:domus|insula))([1-5])");

    private HouseRules() {}

    /** Blueprint path without level, e.g. "civil/domus", and the level; null if it is no house. */
    public record House(String kind, int level) {
        public String path() { return kind + level; }
        public String name() { return kind.substring(kind.indexOf('/') + 1); }
    }

    public static House parse(String path) {
        Matcher m = HOUSE.matcher(MonumentRules.normalise(path));
        return m.matches() ? new House(m.group(1), Integer.parseInt(m.group(2))) : null;
    }

    /** Highest house level of a city tier: vicus 1, oppidum 2 … urbs and caput imperii 5. */
    public static int allowed(int tierOrder) {
        return Math.max(1, Math.min(MAX_LEVEL, tierOrder + 1));
    }

    /** Prestige of a city's houses: stately ones (level 3 and 4) count 1, the finest (5) count 2; the best {@link #COUNTED} count. */
    public static int prestige(Collection<Integer> levels) {
        return levels.stream().mapToInt(l -> l >= 5 ? 2 : l >= 3 ? 1 : 0).boxed().sorted(java.util.Comparator.reverseOrder())
                .limit(COUNTED).mapToInt(Integer::intValue).sum();
    }
}
