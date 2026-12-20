package io.github.iixtapout.rebuildrome.settlement.sim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettlementGrowthTest {
    @Test
    void villageGrowsAfterTwoDays() {
        assertEquals(1, SettlementGrowth.advance(1, 0, 1.9, 1).tier());
        assertEquals(2, SettlementGrowth.advance(1, 0, 2.0, 1).tier());
    }

    @Test
    void leftoverProsperityCarriesOver() {
        var r = SettlementGrowth.advance(1, 0, 3, 1);
        assertEquals(2, r.tier());
        assertEquals(1.0, r.prosperity(), 1e-9);
    }

    @Test
    void longAbsenceClimbsSeveralTiersButStopsAtFive() {
        assertEquals(4, SettlementGrowth.advance(1, 0, 13, 1).tier());
        var top = SettlementGrowth.advance(1, 0, 1000, 1);
        assertEquals(5, top.tier());
        assertEquals(0, top.prosperity());
    }

    @Test
    void speedScalesAndZeroStops() {
        assertEquals(2, SettlementGrowth.advance(1, 0, 1, 2.0).tier());
        assertEquals(1, SettlementGrowth.advance(1, 0, 100, 0).tier());
    }
}
