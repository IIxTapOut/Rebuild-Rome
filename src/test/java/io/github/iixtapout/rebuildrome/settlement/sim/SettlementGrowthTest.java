package io.github.iixtapout.rebuildrome.settlement.sim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettlementGrowthTest {
    @Test
    void villageGrowsAfterFourDays() {
        assertEquals(1, SettlementGrowth.advance(1, 0, 3.9, 1).tier());
        assertEquals(2, SettlementGrowth.advance(1, 0, 4.0, 1).tier());
    }

    @Test
    void leftoverProsperityCarriesOver() {
        var r = SettlementGrowth.advance(1, 0, 5, 1);
        assertEquals(2, r.tier());
        assertEquals(1.0, r.prosperity(), 1e-9);
    }

    @Test
    void longAbsenceClimbsSeveralTiersButStopsAtFive() {
        assertEquals(4, SettlementGrowth.advance(1, 0, 28, 1).tier());
        assertEquals(4, SettlementGrowth.advance(1, 0, 59, 1).tier());
        assertEquals(5, SettlementGrowth.advance(1, 0, 60, 1).tier());
        var top = SettlementGrowth.advance(1, 0, 1000, 1);
        assertEquals(5, top.tier());
        assertEquals(0, top.prosperity());
    }

    @Test
    void speedScalesAndZeroStops() {
        assertEquals(2, SettlementGrowth.advance(1, 0, 2, 2.0).tier());
        assertEquals(1, SettlementGrowth.advance(1, 0, 100, 0).tier());
    }

    @Test
    void fallenSoldiersAreReplacedInFourDays() {
        assertEquals(0, MusterRules.recruits(16, 0, 0.9), "one roll call a day");
        assertEquals(4, MusterRules.recruits(16, 0, 1));
        assertEquals(8, MusterRules.recruits(16, 0, 2));
        assertEquals(16, MusterRules.recruits(16, 0, 30));
        assertEquals(1, MusterRules.recruits(16, 15, 5));
        assertEquals(0, MusterRules.recruits(16, 16, 5));
    }
}
