package io.github.iixtapout.rebuildrome.city;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrowthRulesTest {
    private static final String BUILDER = "minecolonies:blockhutbuilder", HALL = "minecolonies:blockhuttownhall", FARM = "minecolonies:blockhutfarmer";

    @Test
    void everyTierAllowsTheTownHallOfTheNext() {
        int[] wanted = {2, 3, 4, 5, 5};                                  // min_town_hall of oppidum … caput imperii
        for (int tier = 0; tier < wanted.length; tier++) assertTrue(GrowthRules.allowed(tier) >= wanted[tier], "tier " + tier);
        assertEquals(2, GrowthRules.allowed(-1));
    }

    @Test
    void newBuildingsComeFirst() {
        assertEquals(0, GrowthRules.atOnce(1, false));
        assertEquals(1, GrowthRules.atOnce(1, true));
        assertEquals(2, GrowthRules.atOnce(4, false));
        assertEquals(4, GrowthRules.atOnce(4, true));
    }

    @Test
    void theBuilderLeadsByOneLevelAndTheLowestFollow() {
        assertTrue(GrowthRules.rank(BUILDER, 1, 5) < GrowthRules.rank(FARM, 1, 10));
        assertTrue(GrowthRules.rank(FARM, 1, 400) < GrowthRules.rank(HALL, 2, 0));
        assertTrue(GrowthRules.rank(HALL, 1, 50) < GrowthRules.rank(FARM, 1, 0));
        assertTrue(GrowthRules.rank(FARM, 1, 300) < GrowthRules.rank(BUILDER, 3, 0));
        assertTrue(GrowthRules.rank(FARM, 1, 9999) < GrowthRules.rank(FARM, 2, 0));
    }
}
