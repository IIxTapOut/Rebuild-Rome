package io.github.iixtapout.rebuildrome.military.recruit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuxiliaRulesTest {
    @Test
    void provincesSendMoreAndCheaperMenThanAllies() {
        for (int tier = 1; tier <= 5; tier++) assertTrue(AuxiliaRules.contingent(tier, true) > AuxiliaRules.contingent(tier, false));
        for (String role : new String[]{"skirmisher", "infantry", "archer", "cavalry", "heavy_infantry", "horse_archer"})
            assertTrue(AuxiliaRules.price(role, 2, false, true) < AuxiliaRules.price(role, 2, false, false), role);
    }

    /** Affordable from the start, and no way around the legion: elites cost about as much as praetorians. */
    @Test
    void pricesFitTheLegion() {
        assertTrue(AuxiliaRules.price("infantry", 1, false, true) <= 8);
        assertTrue(AuxiliaRules.price("infantry", 4, true, false) >= 30);
        assertEquals(2, AuxiliaRules.limit(4));
        assertEquals(25, AuxiliaRules.limit(50));
    }

    @Test
    void elitesComeFromGreatTownsOnly() {
        assertFalse(AuxiliaRules.offers(3, true, 3));
        assertTrue(AuxiliaRules.offers(3, true, 4));
        assertFalse(AuxiliaRules.offers(2, false, 1));
    }

    @Test
    void everybodyIsBackAfterThreeDays() {
        assertEquals(6, AuxiliaRules.refill(6, 6, 0), 1e-9);
        assertTrue(AuxiliaRules.refill(6, 6, 1) < 4.1);
        assertEquals(0, AuxiliaRules.refill(6, 6, 3), 1e-9);
    }
}
