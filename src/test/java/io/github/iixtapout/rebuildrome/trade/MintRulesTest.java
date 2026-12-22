package io.github.iixtapout.rebuildrome.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MintRulesTest {
    @Test
    void capacityGrowsWithTheCity() {
        assertEquals(0, MintRules.capacity(0, 5), "no mint, no coins");
        assertEquals(4, MintRules.capacity(4, 0));
        assertEquals(14, MintRules.capacity(4, 5));
    }

    @Test
    void theReserveStays() {
        assertEquals(0, MintRules.gold(10, 5));
        assertEquals(2, MintRules.gold(10, MintRules.RESERVE + 2));
        assertEquals(10, MintRules.gold(10, 500));
    }
}
