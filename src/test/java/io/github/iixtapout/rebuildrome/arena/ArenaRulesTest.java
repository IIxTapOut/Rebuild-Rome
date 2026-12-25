package io.github.iixtapout.rebuildrome.arena;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArenaRulesTest {
    /** The book always keeps a little: betting is fun, not a mint. */
    @Test
    void bettingNeverPaysInTheLongRun() {
        for (double chance = 0.15; chance < 0.851; chance += 0.01) {
            double mean = chance * ArenaRules.odds(chance) / 10.0;
            assertTrue(mean < 0.96, chance + ": " + mean);
            assertTrue(mean > 0.84, chance + ": " + mean);
        }
    }

    @Test
    void theStrongerOnePaysLess() {
        assertTrue(ArenaRules.odds(0.7) < ArenaRules.odds(0.3));
        assertEquals(0.7, ArenaRules.chance(1.2, 1), 0.02);
    }

    @Test
    void favourDoublesThePurseAndFades() {
        assertEquals(20, ArenaRules.purse(10, 100, false));
        assertTrue(ArenaRules.purse(50, 0, true) < ArenaRules.purse(50, 0, false));
        assertEquals(0, ArenaRules.faded(20, 5), 1e-9);
        assertTrue(ArenaRules.cheer(1, 0.1) > ArenaRules.cheer(1, 0.9), "a narrow victory is loved more");
    }

    @Test
    void theChallengeGrows() {
        for (int n = 0; n < 20; n++) assertTrue(ArenaRules.challenge(n + 1) > ArenaRules.challenge(n) && ArenaRules.challengePurse(n + 1) >= ArenaRules.challengePurse(n));
    }
}
