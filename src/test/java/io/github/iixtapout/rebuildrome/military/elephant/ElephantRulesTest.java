package io.github.iixtapout.rebuildrome.military.elephant;

import io.github.iixtapout.rebuildrome.military.combat.CounterRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ElephantRulesTest {
    @Test
    void theFasterTheHeavier() {
        assertEquals(0, ElephantRules.trample(0.05));
        assertTrue(ElephantRules.trample(ElephantRules.CHARGE) > ElephantRules.trample(ElephantRules.WALK));
        assertTrue(ElephantRules.trample(1) < 15, "nobody is crushed at a single step");
        assertEquals(ElephantRules.CHARGE, ElephantRules.pace(20));
        assertTrue(ElephantRules.pace(2) < ElephantRules.WALK);
    }

    @Test
    void heavyWoundsMakeItBoltOnce() {
        assertFalse(ElephantRules.bolts(0.6, false));
        assertTrue(ElephantRules.bolts(0.3, false));
        assertFalse(ElephantRules.bolts(0.3, true));
        assertFalse(ElephantRules.bolts(0, false));
    }

    @Test
    void spearsAndJavelinsAreTheAnswer() {
        assertEquals(1.25, CounterRules.multiplier("skirmisher", "elephant", false, true), 1e-9);
        assertEquals(1.25, CounterRules.multiplier("heavy_infantry", "elephant", true, true), 1e-9);
        assertTrue(CounterRules.multiplier("cavalry", "elephant", false, true) < 1);
        assertTrue(CounterRules.multiplier("elephant", "cavalry", false, true) > 1);
    }

    @Test
    void onlyGreatTownsKeepThem() {
        assertEquals(0, ElephantRules.garrison(3));
        assertEquals(1, ElephantRules.garrison(4));
        assertEquals(2, ElephantRules.garrison(6));
    }
}
