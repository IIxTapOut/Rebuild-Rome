package io.github.iixtapout.rebuildrome.military.tactics;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class FieldPlanTest {
    @Test void everybodyHasABlock() {
        for (int n = FieldPlan.LINE; n <= 200; n++) {
            int line = n - FieldPlan.reserve(n);
            int[] b = FieldPlan.blocks(line, false);
            assertEquals(line, Arrays.stream(b).sum());
            assertTrue(b.length >= 2 && b.length <= 5);
            assertTrue(Arrays.stream(b).max().orElse(0) - Arrays.stream(b).min().orElse(0) <= 1);
        }
        assertEquals(1, FieldPlan.blocks(14, true).length, "a small phalanx stays together");
        assertEquals(0, FieldPlan.reserve(20), "a small army holds nobody back");
        assertEquals(10, FieldPlan.reserve(50));
    }

    @Test void blocksStandSideBySide() {
        double[] w = {6, 8, 6}, at = FieldPlan.stations(w);
        for (int i = 1; i < w.length; i++) assertEquals(FieldPlan.GAP, at[i] - w[i] / 2 - (at[i - 1] + w[i - 1] / 2), 1e-9);
        assertEquals(0, at[1], 1e-9);
        assertEquals(-at[0], at[2], 1e-9);
    }

    @Test void noSquadronIsTooSmallForAWedge() {
        for (int n = Tactic.WEDGE.minMen; n < 60; n++) assertTrue(n / FieldPlan.squadrons(n) >= Tactic.WEDGE.minMen, n + " riders");
        assertEquals(2, FieldPlan.squadrons(12));
    }

    @Test void theReserveGoesWhereItIsNeeded() {
        assertFalse(FieldPlan.commit(0.9, false, 200), "the line holds");
        assertTrue(FieldPlan.commit(0.5, false, 200), "a block is breaking");
        assertTrue(FieldPlan.commit(0.9, true, 200), "the enemy is round the wing");
        assertTrue(FieldPlan.commit(0.9, false, 500), "fresh men end a long fight");
    }

    @Test void coolHeadsLetTheirArchersWork() {
        assertTrue(FieldPlan.await(0.3, 10, 2, 50));
        assertFalse(FieldPlan.await(0.8, 10, 2, 50), "hotheads do not wait");
        assertFalse(FieldPlan.await(0.3, 4, 10, 50), "nobody waits under the enemy's arrows");
        assertFalse(FieldPlan.await(0.3, 10, 2, 400), "nobody waits for ever");
    }
}
