package io.github.iixtapout.rebuildrome.empire;

import java.util.Map;

/**
 * What the city tier rules look at, taken from the player's colony (pure data, no MineColonies types).
 *
 * @param buildingLevels highest level per building type id (e.g. "barracks" → 2, "townhall" → 3)
 */
public record ColonyStats(int citizens, int townHallLevel, int buildingCount, Map<String, Integer> buildingLevels) {
    public int level(String buildingType) {
        return buildingLevels.getOrDefault(buildingType, 0);
    }
}
