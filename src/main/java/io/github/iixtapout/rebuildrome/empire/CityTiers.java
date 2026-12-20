package io.github.iixtapout.rebuildrome.empire;

import java.util.Comparator;
import java.util.List;

/** Pure tier evaluation: a colony climbs the ladder as long as the next tier's conditions are met. */
public final class CityTiers {
    private CityTiers() {}

    /** @return the reached tier, or null if no tiers are defined */
    public static CityTierDefinition evaluate(List<CityTierDefinition> tiers, ColonyStats stats) {
        List<CityTierDefinition> sorted = tiers.stream().sorted(Comparator.comparingInt(CityTierDefinition::order)).toList();
        CityTierDefinition reached = null;
        for (CityTierDefinition t : sorted) {
            if (reached != null && !t.isMetBy(stats)) break; // the lowest tier is always reached
            reached = t;
        }
        return reached;
    }

    /** The tier after {@code current}, or null at the top. */
    public static CityTierDefinition next(List<CityTierDefinition> tiers, CityTierDefinition current) {
        return tiers.stream().filter(t -> t.order() > current.order())
                .min(Comparator.comparingInt(CityTierDefinition::order)).orElse(null);
    }
}
