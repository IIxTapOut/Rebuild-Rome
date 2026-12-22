package io.github.iixtapout.rebuildrome.retinue;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RetinueRulesTest {
    @Test void ranksTakeLongerAndLonger() {
        assertEquals(1, RetinueRules.level(0));
        assertEquals(1, RetinueRules.level(39));
        assertEquals(2, RetinueRules.level(40));
        assertEquals(3, RetinueRules.level(120));
        assertEquals(RetinueRules.MAX_LEVEL, RetinueRules.level(1e9));
        for (int l = 2; l < RetinueRules.MAX_LEVEL; l++)
            assertTrue(RetinueRules.experience(l + 1) - RetinueRules.experience(l) > RetinueRules.experience(l) - RetinueRules.experience(l - 1));
    }

    @Test void onePointPerRank() {
        assertEquals(1, RetinueRules.free(1, Map.of()));
        assertEquals(2, RetinueRules.free(5, Map.of("a", 2, "b", 1)));
        assertEquals(0, RetinueRules.free(1, Map.of("a", 3)));
        assertEquals(RetinueRules.Answer.OK, RetinueRules.check(3, 1, 0, 1, 1));
        assertEquals(RetinueRules.Answer.MAXED, RetinueRules.check(3, 1, 3, 12, 5));
        assertEquals(RetinueRules.Answer.LEVEL, RetinueRules.check(1, 6, 0, 5, 3));
        assertEquals(RetinueRules.Answer.NO_POINTS, RetinueRules.check(1, 1, 0, 5, 0));
    }

    @Test void recoveryInCampIsFaster() {
        long camp = RetinueRules.recovery(8, true, 0), road = RetinueRules.recovery(8, false, 0);
        assertEquals(9600, camp);
        assertEquals(2 * camp, road);
        assertEquals(camp / 2, RetinueRules.recovery(8, true, 0.5));
        assertTrue(RetinueRules.recovery(8, true, 5) > 0);
        assertEquals(0.1, RetinueRules.health(100, 1100, 100), 1e-9);
        assertEquals(0.55, RetinueRules.health(100, 1100, 600), 1e-9);
        assertEquals(1, RetinueRules.health(100, 1100, 1100), 1e-9);
    }
}
