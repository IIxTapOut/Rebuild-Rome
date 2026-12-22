package io.github.iixtapout.rebuildrome.military.veteran;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VeteranRulesTest {
    @Test void ranksByExperience() {
        assertEquals(0, VeteranRules.rank(0));
        assertEquals(0, VeteranRules.rank(39.9));
        assertEquals(1, VeteranRules.rank(40));
        assertEquals(2, VeteranRules.rank(120));
        assertEquals(3, VeteranRules.rank(1e6));
        assertEquals(0.5, VeteranRules.progress(80), 1e-9);
        assertEquals(1, VeteranRules.progress(300), 1e-9);
    }

    @Test void veteransAreBetterButNoHeroes() {
        for (int r = 1; r <= VeteranRules.HIGHEST; r++) {
            assertTrue(VeteranRules.dealt(r) > VeteranRules.dealt(r - 1));
            assertTrue(VeteranRules.taken(r) < VeteranRules.taken(r - 1));
        }
        assertTrue(VeteranRules.dealt(3) <= 1.2 && VeteranRules.taken(3) >= 0.85, "the balance of the units must stay recognisable");
    }

    /** From Hastatus to a Triarius of the highest rank within about a dozen battles. */
    @Test void aCareerTakesBattlesNotMonths() {
        double battle = 35, way = 2 * (VeteranRules.needed(2)) - VeteranRules.needed(1) + VeteranRules.needed(3) - VeteranRules.needed(1);
        assertTrue(way / battle >= 8 && way / battle <= 14, "battles: " + way / battle);
    }
}
