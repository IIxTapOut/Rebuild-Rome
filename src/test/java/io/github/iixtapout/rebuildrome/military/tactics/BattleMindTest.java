package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.military.tactics.BattleMind.Act;
import io.github.iixtapout.rebuildrome.military.tactics.BattleMind.View;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BattleMindTest {
    private static View view(int men, int started, double health, int enemies, int near, int sides, double distance, boolean contact, boolean arrived) {
        return new View(men, started, health, enemies, near, sides, distance, 1, contact, arrived, true, false, false, sides >= 5 ? 60 : 0);
    }

    @Test
    void theWedgeGoesForTheEnemyBreaksThroughAndComesAgain() {
        View far = view(12, 12, 1, 0, 0, 0, 25, false, false), touch = view(12, 12, 1, 10, 6, 2, 2, true, false), past = view(12, 12, 0.9, 8, 1, 1, 8, false, true);
        assertEquals(Act.CLOSE, BattleMind.next(Act.SEEK, far, 10, false));
        assertEquals(Act.THROUGH, BattleMind.next(Act.CLOSE, touch, 40, false));
        assertEquals(Act.CLASH, BattleMind.next(Act.THROUGH, past, 60, false), "the line is broken: every man for himself");
        assertEquals(Act.REFORM, BattleMind.next(Act.CLASH, far, 60, false), "nobody left here");
        assertEquals(Act.SEEK, BattleMind.next(Act.REFORM, past, 20, false));
        View wall = new View(12, 12, 1, 10, 6, 2, 2, 1, true, false, false, false, false, 0);
        assertEquals(Act.CLASH, BattleMind.next(Act.CLOSE, wall, 40, false), "a shield wall does not run through anybody");
    }

    @Test
    void itCutsItsWayOutBeforeItIsDestroyed() {
        assertTrue(BattleMind.mustWithdraw(view(10, 12, 0.8, 9, 7, 6, 2, true, false)), "surrounded");
        assertFalse(BattleMind.mustWithdraw(new View(10, 12, 0.8, 9, 7, 6, 2, 1, true, false, true, false, false, 10)), "just passing through");
        assertFalse(BattleMind.mustWithdraw(new View(10, 12, 0.8, 9, 9, 7, 2, 1, true, false, true, false, true, 90)), "a melee is no ring");
        assertTrue(BattleMind.mustWithdraw(view(5, 12, 0.8, 6, 3, 2, 2, true, false)), "bled white");
        assertTrue(BattleMind.mustWithdraw(view(6, 6, 0.9, 16, 3, 3, 3, true, false)), "hopelessly outnumbered");
        assertFalse(BattleMind.mustWithdraw(view(10, 12, 0.9, 9, 4, 2, 2, true, false)), "an even fight");
        assertFalse(BattleMind.mustWithdraw(view(9, 20, 0.3, 3, 3, 5, 2, true, false)), "the enemy is nearly beaten");
        View ring = view(10, 12, 0.8, 9, 7, 6, 2, true, false);
        assertEquals(Act.RETREAT, BattleMind.next(Act.THROUGH, ring, 5, false));
        assertNotEquals(Act.RETREAT, BattleMind.next(Act.THROUGH, ring, 5, true), "not twice in a row");
        assertEquals(Act.REST, BattleMind.next(Act.RETREAT, view(8, 12, 0.5, 2, 0, 0, 20, false, true), 50, false));
        assertEquals(Act.REST, BattleMind.next(Act.REST, view(8, 12, 0.5, 0, 0, 0, 20, false, true), 100, true), "still out of breath");
        assertEquals(Act.SEEK, BattleMind.next(Act.REST, view(8, 12, 0.8, 0, 0, 0, 20, false, true), 100, true));
    }

    @Test
    void theWayOutLeadsThroughTheGap() {
        double[] ring = {2, 2, 2, 0, 0, 0, 2, 2};
        assertEquals(4, BattleMind.wayOut(ring, 0));
        assertEquals(5, BattleMind.wayOut(new double[8], 5), "nobody there: straight home");
        double[] wall = ring.clone();                                  // the gap in the ring leads against a wall: rather through the men
        wall[4] += BattleMind.obstacle(3, 15);
        assertNotEquals(4, BattleMind.wayOut(wall, 0));
        assertEquals(0, BattleMind.obstacle(15, 15), 1e-9);
        assertEquals(6, BattleMind.sector(-90));
        assertEquals(0, BattleMind.sector(359));
    }

    @Test
    void ridersPreferArchersToSpears() {
        double archer = BattleMind.worth(16, 1, true, false, false, true), spear = BattleMind.worth(6, 1, false, true, true, true), sword = BattleMind.worth(10, 1, false, false, false, true);
        assertTrue(archer > sword && sword > spear);
        assertTrue(BattleMind.goRound(10, 0, 20));
        assertFalse(BattleMind.goRound(100, 0, 20));
        assertFalse(BattleMind.goRound(10, 0, 5));
    }
}
