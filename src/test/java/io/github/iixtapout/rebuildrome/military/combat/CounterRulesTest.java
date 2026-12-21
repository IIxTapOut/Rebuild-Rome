package io.github.iixtapout.rebuildrome.military.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CounterRulesTest {
    static final String[] TYPES = {"infantry", "heavy_infantry", "pikeman", "skirmisher", "archer", "cavalry", null};

    @Test
    void neverOverpowered() {
        for (String a : TYPES) for (String t : TYPES) for (boolean s : new boolean[]{false, true}) for (boolean h : new boolean[]{false, true}) {
            double m = CounterRules.multiplier(a, t, s, h);
            assertTrue(m <= 1.25 + 1e-9 && m >= 0.85 - 1e-9, a + " vs " + t + ": " + m);
        }
    }

    @Test
    void classicMatchUps() {
        assertEquals(1.25, CounterRules.multiplier("pikeman", "cavalry", true, true), 1e-9);
        assertEquals(1.25, CounterRules.multiplier("cavalry", "archer", false, false), 1e-9);
        assertEquals(0.85, CounterRules.multiplier("cavalry", "pikeman", false, false), 1e-9);
        assertEquals(1.2, CounterRules.multiplier("infantry", "pikeman", false, false), 1e-9);
        assertEquals(1.0, CounterRules.multiplier(null, null, false, false), 1e-9);
        assertEquals(1.25, CounterRules.multiplier(null, null, true, true), 1e-9);   // a player with a spear vs a rider
        assertEquals(0.75, CounterRules.shieldwall(20), 1e-9);
        assertEquals(1.0, CounterRules.shieldwall(150), 1e-9);
    }
}
