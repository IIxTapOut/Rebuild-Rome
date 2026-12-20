package io.github.iixtapout.rebuildrome.settlement.gen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettlementCellsTest {
    @Test
    void candidateStaysInsideItsCellAwayFromTheBorder() {
        int spacing = 800;
        for (int cx = -5; cx <= 5; cx++)
            for (int cz = -5; cz <= 5; cz++) {
                int[] c = SettlementCells.candidate(cx, cz, spacing, 12345L);
                assertEquals(cx, SettlementCells.cellOf(c[0], spacing));
                assertEquals(cz, SettlementCells.cellOf(c[1], spacing));
                assertTrue(Math.floorMod(c[0], spacing) >= 160 && Math.floorMod(c[0], spacing) < spacing - 160 + 1);
            }
    }

    @Test
    void deterministicPerSeedAndDifferentAcrossSeeds() {
        assertArrayEquals(SettlementCells.candidate(3, -2, 800, 1L), SettlementCells.candidate(3, -2, 800, 1L));
        assertFalse(java.util.Arrays.equals(SettlementCells.candidate(3, -2, 800, 1L), SettlementCells.candidate(3, -2, 800, 2L)));
    }

    @Test
    void neighbouringCandidatesKeepDistance() {
        int[] a = SettlementCells.candidate(0, 0, 800, 7L), b = SettlementCells.candidate(1, 0, 800, 7L);
        assertTrue(Math.abs(a[0] - b[0]) >= 320, "settlements in neighbouring cells too close");
    }

    @Test
    void negativeCoordinatesMapToCorrectCells() {
        assertEquals(-1, SettlementCells.cellOf(-1, 800));
        assertEquals(0, SettlementCells.cellOf(0, 800));
        assertEquals(-2, SettlementCells.cellOf(-801, 800));
    }

    @Test
    void keepsDistanceToPlayerColonies() {
        java.util.List<int[]> colonies = java.util.List.of(new int[]{1000, 1000});
        org.junit.jupiter.api.Assertions.assertTrue(SettlementCells.tooClose(colonies, 1200, 1000, 300));
        org.junit.jupiter.api.Assertions.assertFalse(SettlementCells.tooClose(colonies, 1301, 1000, 300));
        org.junit.jupiter.api.Assertions.assertFalse(SettlementCells.tooClose(java.util.List.of(), 0, 0, 300));
    }
}
