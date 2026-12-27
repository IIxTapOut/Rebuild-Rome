package io.github.iixtapout.rebuildrome.city;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrowthRulesTest {
    private static final String YARD = "yard", HALL = "townhall", FARM = "farm";

    @Test
    void everyTierAllowsTheTownHallOfTheNext() {
        int[] wanted = {2, 3, 4, 5, 5};                                  // min_town_hall of oppidum … caput imperii
        for (int tier = 0; tier < wanted.length; tier++) assertTrue(GrowthRules.allowed(tier) >= wanted[tier], "tier " + tier);
        assertEquals(2, GrowthRules.allowed(-1));
    }

    @Test
    void theTownHallLeadsAndTheLowestFollow() {
        assertTrue(GrowthRules.rank(HALL, 1, 50) < GrowthRules.rank(YARD, 1, 0));
        assertTrue(GrowthRules.rank(YARD, 1, 5) < GrowthRules.rank(FARM, 1, 10));
        assertTrue(GrowthRules.rank(FARM, 1, 9999) < GrowthRules.rank(FARM, 2, 0));
    }
}
