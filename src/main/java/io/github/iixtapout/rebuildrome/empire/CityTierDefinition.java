package io.github.iixtapout.rebuildrome.empire;

import java.util.Map;

/**
 * One city tier from data/rebuildrome/rebuildrome/city_tiers/*.json: conditions to reach it and what it unlocks.
 *
 * @param order             0 = vicus … 5 = caput imperii; unit roles need order ≥ minTier − 1
 * @param requiredBuildings building type id → minimum level (e.g. barracks 1)
 * @param armyLimit         maximum number of recruited soldiers of this colony
 * @param minPrestige       prestige from finished Roma monuments (see monument/)
 * @param office            office/title of the owner at this tier (cursus honorum)
 * @param officeBonuses     bonuses of the office (bonus key → value); they add up over all reached tiers
 */
public record CityTierDefinition(String id, int order, int minCitizens, int minTownHall, int minBuildings,
                                 Map<String, Integer> requiredBuildings, int armyLimit, int minPrestige,
                                 String office, Map<String, Integer> officeBonuses) {
    public CityTierDefinition(String id, int order, int minCitizens, int minTownHall, int minBuildings,
                              Map<String, Integer> requiredBuildings, int armyLimit) {
        this(id, order, minCitizens, minTownHall, minBuildings, requiredBuildings, armyLimit, 0, "", Map.of());
    }

    public CityTierDefinition(String id, int order, int minCitizens, int minTownHall, int minBuildings,
                              Map<String, Integer> requiredBuildings, int armyLimit, int minPrestige) {
        this(id, order, minCitizens, minTownHall, minBuildings, requiredBuildings, armyLimit, minPrestige, "", Map.of());
    }

    /** Translation key of the office (title) this tier gives the colony's owner, e.g. "rebuildrome.office.praetor". */
    public String officeKey() {
        return "rebuildrome.office." + (office.isEmpty() ? id : office);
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
