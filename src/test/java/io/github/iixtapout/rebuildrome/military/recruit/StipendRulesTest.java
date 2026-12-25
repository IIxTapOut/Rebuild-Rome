package io.github.iixtapout.rebuildrome.military.recruit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StipendRulesTest {
    /** Whole legions by city tier (docs/systeme/balance.md): what they cost, and what a city of this size takes in a day. */
    @Test
    void aWholeLegionCostsASmallPartOfTheIncome() {
        int[] legion = {48, 156, 342, 513, 915}, income = {60, 100, 180, 270, 380};
        for (int i = 0; i < legion.length; i++) {
            int due = StipendRules.due(legion[i], 1);
            assertTrue(due >= 1 && due <= income[i] * 0.13, "legion " + i + " costs " + due + " of " + income[i]);
        }
        assertEquals(46, StipendRules.due(915, 1));
        assertEquals(23, StipendRules.due(915, 0.5));
    }

    @Test
    void nobodyCostsNothingAndAFewMenAtLeastOneDenarius() {
        assertEquals(0, StipendRules.due(0, 1));
        assertEquals(1, StipendRules.due(4, 1));
        assertEquals(1, StipendRules.due(6, 0.25));
    }

    @Test
    void theFirstDayWithoutPayIsForgiven() {
        assertFalse(StipendRules.grumbling(0));
        assertFalse(StipendRules.grumbling(1));
        assertTrue(StipendRules.grumbling(2));
    }
}
