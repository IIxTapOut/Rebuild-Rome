package io.github.iixtapout.rebuildrome.diplomacy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WarRulesTest {
    @Test
    void friendsAndFarAwaySettlementsDoNotFight() {
        assertEquals(0, WarRules.declareChance(1, 1, 10, false, 100));
        assertEquals(0, WarRules.declareChance(1, 1, -80, false, 2000));
    }

    @Test
    void hatredAndDifferentCulturesMakeWarLikelier() {
        double neutral = WarRules.declareChance(0.6, 0.6, 0, false, 400);
        double hated = WarRules.declareChance(0.6, 0.6, -60, false, 400);
        double kin = WarRules.declareChance(0.6, 0.6, -60, true, 400);
        assertTrue(hated > neutral && kin < hated);
        assertTrue(hated <= 0.25);
    }

    @Test
    void strongerSideUsuallyWins() {
        assertEquals(1, WarRules.battle(WarRules.strength(4, 10), WarRules.strength(1, 4), 0.1, 0.9));
        assertEquals(-1, WarRules.battle(10, 12, 0.5, 0.5));
    }

    @Test
    void warsTire() {
        assertTrue(WarRules.peaceChance(10) > WarRules.peaceChance(1));
        assertTrue(WarRules.peaceChance(100) <= 0.9);
    }

    @Test
    void onlyBeatenSettlementsFallAndNeverToSmallerRealms() {
        assertFalse(WarRules.conquers(false, 3, 1, 0.0), "the first defeat never costs the town");
        assertFalse(WarRules.conquers(true, 1, 2, 0.0), "smaller realm cannot take it");
        assertTrue(WarRules.conquers(true, 2, 2, 0.3));
        assertFalse(WarRules.conquers(true, 2, 2, 0.4));
        assertTrue(WarRules.conquers(true, 4, 1, 0.6));
        assertTrue(WarRules.ravaged(10, 10 + WarRules.RAVAGED_DAYS));
        assertFalse(WarRules.ravaged(10, 11 + WarRules.RAVAGED_DAYS), "healed");
        assertFalse(WarRules.ravaged(-1, 3), "never beaten");
    }
}
