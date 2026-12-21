package io.github.iixtapout.rebuildrome.military.field;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CastraRulesTest {
    @Test
    void romanNumerals() {
        assertEquals("I", CastraRules.roman(1));
        assertEquals("IV", CastraRules.roman(4));
        assertEquals("XIV", CastraRules.roman(14));
        assertEquals("XLII", CastraRules.roman(42));
    }

    @Test
    void triumphReputation() {
        assertEquals(7, CastraRules.triumphReputation(1, false));
        assertEquals(14, CastraRules.triumphReputation(1, true));
        assertEquals(15, CastraRules.triumphReputation(9, false));
    }
}
