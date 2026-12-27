package io.github.iixtapout.rebuildrome.town;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TownRulesTest {
    @Test
    void aCottageTakesAMinuteOrTwoAndAnArenaLessThanTen() {
        assertTrue(TownRules.seconds(500, 1) > 60 && TownRules.seconds(500, 1) < 130, "cottage " + TownRules.seconds(500, 1));
        assertTrue(TownRules.seconds(5000, 1) < 6 * 60, "temple " + TownRules.seconds(5000, 1));
        assertTrue(TownRules.seconds(12000, 1) < 9 * 60, "arena " + TownRules.seconds(12000, 1));
        assertTrue(TownRules.seconds(5000, TownRules.speed(5)) < TownRules.seconds(5000, 1) * 0.6);
        assertEquals(5, TownRules.seconds(0, 50));
    }

    @Test
    void pricesAreRoundAndNeverNegative() {
        var c = new TownRules.Cost(487, 1212, 3, 0, 4, 1500).times(0.5, null);
        assertEquals(240, c.wood());
        assertEquals(600, c.stone());
        assertEquals(0, c.brick());
        assertEquals(2, c.coins());
        assertEquals(170, new TownRules.Cost(487, 0, 0, 0, 0, 1).times(0.5, new int[]{30, 0, 0, 0}).wood());
        assertEquals(0, TownRules.buy(Stuff.STONE, -5));
        assertEquals(1, TownRules.buy(Stuff.STONE, 1));
        assertEquals(5, TownRules.buy(Stuff.MARBLE, 64));
        assertTrue(new TownRules.Cost(487, 0, 0, 0, 0, 1).times(1, new int[]{500, 0, 0, 0}).wood() > 0, "nothing is free");
    }

    @Test
    void peopleComeWhereTheyLikeIt() {
        assertEquals(5, TownRules.room(10, 0));
        assertEquals(10, TownRules.room(10, 60));
        assertEquals(10, TownRules.room(10, 100));
        double n = 0;
        for (int s = 0; s < 600; s += 2) n = TownRules.move(n, 40, 2);
        assertEquals(40, n, 1e-9);
        assertTrue(TownRules.move(40, 20, 60) < 40 && TownRules.move(21, 20, 600) == 20);
    }

    @Test
    void aHappyTownPaysMore() {
        assertTrue(TownRules.tax(100, 90, 0, 1) > TownRules.tax(100, 45, 0, 1));
        assertEquals(TownRules.tax(100, 50, 100, 1), 2 * TownRules.tax(100, 50, 0, 1));
        assertEquals(0, TownRules.tax(0, 100, 50, 1));
        assertEquals(100, TownRules.mood(200, 15));
        assertEquals(2, TownRules.crews(0));
        assertEquals(6, TownRules.crews(20));
    }
}
