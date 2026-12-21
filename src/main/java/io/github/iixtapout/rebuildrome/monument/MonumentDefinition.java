package io.github.iixtapout.rebuildrome.monument;

import java.util.List;
import java.util.Map;

/**
 * A kind of prestige building (pure data, no Minecraft classes).
 *
 * @param id         file name of the JSON definition, e.g. "porta"
 * @param blueprints Roma pack paths that count as this monument, e.g. "walls/porta"
 * @param max        how many of them give their bonus (more are fine, they just do not add up further)
 * @param bonuses    bonus per building
 */
public record MonumentDefinition(String id, List<String> blueprints, int max, Map<Bonus, Integer> bonuses) {
    public String translationKey() {
        return "rebuildrome.monument." + id;
    }
}
