package io.github.iixtapout.rebuildrome.industry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IndustryRulesTest {
    @Test void biggerCitiesProduceMore() {
        assertEquals(768, IndustryRules.perDay(768, 1, 0, 1), 1e-9);
        assertEquals(768 * 2 * 2.5, IndustryRules.perDay(768, 2, 5, 1), 1e-9);
        assertEquals(0, IndustryRules.perDay(768, 0, 5, 1), 1e-9);
    }

    @Test void aSleptNightCountsButNotAWholeWeek() {
        assertEquals(384, IndustryRules.produced(768, 0, 12000), 1e-9);
        assertEquals(768, IndustryRules.produced(768, 0, 24000 * 7), 1e-9);
        assertEquals(0, IndustryRules.produced(768, 5000, 1000), 1e-9, "the clock was set back");
    }

    @Test void theWarehouseIsKeptFilledButNeverClogged() {
        assertEquals(256, IndustryRules.refill(1, 0, 5000));
        assertEquals(56, IndustryRules.refill(1, 200, 5000));
        assertEquals(0, IndustryRules.refill(1, 900, 5000));
        assertEquals(10, IndustryRules.refill(5, 0, 10.7));
        assertEquals(0, IndustryRules.refill(0, 0, 5000), "no warehouse");
        // twenty-six kinds at level 1 must leave room in the smallest warehouse (12 racks with 27 slots)
        assertTrue(26 * IndustryRules.keep(1) / 64 <= 12 * 27 / 3 + 1);
    }

    /** Finn, 22.12.: relaxed play. The stone of the biggest building within a few days in a big city, of a temple within one or two. */
    @Test void greatBuildingsAreAMatterOfDays() {
        double amphitheatre = 4600 / IndustryRules.perDay(768, 1, 4, 1), temple = 1500 / IndustryRules.perDay(768, 1, 2, 1);
        assertTrue(amphitheatre < 3, "days for the amphitheatre: " + amphitheatre);
        assertTrue(temple < 1.5, "days for a temple: " + temple);
    }
}
