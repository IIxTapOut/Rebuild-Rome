package io.github.iixtapout.rebuildrome.military.raid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RaidRulesTest {
    @Test
    void warRaidsAreLikelyPeaceNever() {
        assertTrue(RaidRules.dailyChance(true, false, 0.8, 300) > 0.3);
        assertEquals(0, RaidRules.dailyChance(false, false, 1.0, 100));
        assertTrue(RaidRules.dailyChance(false, true, 0.8, 300) < 0.06);
        assertEquals(0, RaidRules.dailyChance(true, false, 1.0, RaidRules.MAX_DISTANCE + 1));
    }

    @Test
    void partyGrowsWithTierAndIsCapped() {
        assertEquals(5, RaidRules.partySize(1));
        assertEquals(9, RaidRules.partySize(3));
        assertEquals(12, RaidRules.partySize(9));
    }
}
