package io.github.iixtapout.rebuildrome.empire;

import java.util.Map;

/**
 * One city tier from data/rebuildrome/rebuildrome/city_tiers/*.json: conditions to reach it and what it unlocks.
 *
 * @param order             0 = vicus … 5 = caput imperii; unit roles need order ≥ minTier − 1
 * @param requiredBuildings building type id → minimum level (e.g. barracks 1)
 * @param armyLimit         maximum number of recruited soldiers of this colony
 * @param minPrestige       prestige from finished Roma monuments (see monument/)
 */
public record CityTierDefinition(String id, int order, int minCitizens, int minTownHall, int minBuildings,
                                 Map<String, Integer> requiredBuildings, int armyLimit, int minPrestige) {
    public CityTierDefinition(String id, int order, int minCitizens, int minTownHall, int minBuildings,
                              Map<String, Integer> requiredBuildings, int armyLimit) {
        this(id, order, minCitizens, minTownHall, minBuildings, requiredBuildings, armyLimit, 0);
    }

    public boolean isMetBy(ColonyStats s) {
        if (s.citizens() < minCitizens || s.townHallLevel() < minTownHall || s.buildingCount() < minBuildings) return false;
        if (s.prestige() < minPrestige) return false;
        for (var e : requiredBuildings.entrySet()) if (s.level(e.getKey()) < e.getValue()) return false;
        return true;
    }

    public String translationKey() {
        return "rebuildrome.city_tier." + id;
    }
}
