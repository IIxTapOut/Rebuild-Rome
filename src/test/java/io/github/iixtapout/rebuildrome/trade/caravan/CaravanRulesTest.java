package io.github.iixtapout.rebuildrome.trade.caravan;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CaravanRulesTest {
    @Test
    void durationAndProgress() {
        assertEquals(8000, CaravanRules.duration(800));
        assertEquals(600, CaravanRules.duration(10));
        assertEquals(0.5, CaravanRules.progress(0, 100, 50), 1e-9);
        assertEquals(1.0, CaravanRules.progress(0, 100, 500), 1e-9);
        assertEquals(0.0, CaravanRules.progress(100, 200, 0), 1e-9);
    }

    @Test
    void friendsTradeEnemiesDoNot() {
        assertTrue(CaravanRules.dailyChance("TRADE", 500) > CaravanRules.dailyChance("NEUTRAL", 500));
        assertEquals(0, CaravanRules.dailyChance("WAR", 500));
        assertEquals(0, CaravanRules.dailyChance("TRADE", 50));
    }

    @Test
    void distanceToRoute() {
        assertEquals(10, CaravanRules.distanceToRoute(0, 0, 100, 0, 50, 10), 1e-9);
        assertEquals(Math.hypot(10, 10), CaravanRules.distanceToRoute(0, 0, 100, 0, 110, 10), 1e-9);
    }
}
