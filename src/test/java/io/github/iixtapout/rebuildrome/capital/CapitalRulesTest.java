package io.github.iixtapout.rebuildrome.capital;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CapitalRulesTest {
    @Test
    void everyLostTownWeakensTheKingButNeverBelowSixTenths() {
        assertEquals(1, CapitalRules.strength(0), 1e-9);
        assertEquals(0.9, CapitalRules.strength(1), 1e-9);
        assertEquals(0.6, CapitalRules.strength(4), 1e-9);
        assertEquals(0.6, CapitalRules.strength(20), 1e-9);
        assertEquals(CapitalRules.FOOT, CapitalRules.foot(0));
        assertTrue(CapitalRules.foot(3) < CapitalRules.foot(1));
        assertEquals(Math.round(CapitalRules.RIDERS * 0.6), CapitalRules.riders(9));
    }

    @Test
    void helpComesFromLoyalTownsUpToALimit() {
        assertEquals(0, CapitalRules.help(0));
        assertEquals(6, CapitalRules.help(2));
        assertEquals(15, CapitalRules.help(12));
        assertEquals(0, CapitalRules.help(-1));
    }

    @Test
    void evenLandByAWaterIsBest() {
        double plain = CapitalRules.score(0.9, 8, 0.02, true, true);
        assertTrue(plain > CapitalRules.score(0.9, 8, 0.02, false, true), "a river is worth something");
        assertTrue(plain > CapitalRules.score(0.9, 30, 0.02, true, true), "hills are worse than a plain");
        assertTrue(plain > CapitalRules.score(0.4, 8, 0.02, true, true), "land of the wrong kind");
        assertTrue(CapitalRules.score(0.9, 8, 0.5, true, true) < CapitalRules.score(0.9, 30, 0.02, false, true), "half in the sea");
        assertTrue(CapitalRules.score(0.4, 90, 0.2, false, true) < CapitalRules.WORST, "a gorge is no place for a city");
    }
}
