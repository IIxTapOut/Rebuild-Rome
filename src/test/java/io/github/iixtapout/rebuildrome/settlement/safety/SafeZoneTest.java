package io.github.iixtapout.rebuildrome.settlement.safety;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SafeZoneTest {
    private static SafeZone city() {
        List<double[]> p = new ArrayList<>();
        for (Rect r : List.of(new Rect(0, 0, 9, 9), new Rect(50, 0, 59, 9), new Rect(0, 50, 9, 59), new Rect(50, 50, 59, 59), new Rect(20, 20, 30, 30))) p.addAll(SafeZone.corners(r));
        return SafeZone.of(p, List.of(new Rect(100, 20, 110, 30), new Rect(20, 20, 30, 30)), 50);
    }

    @Test
    void insideTheWallsAndUpToTheMargin() {
        SafeZone z = city();
        assertTrue(z.contains(30, 64, 40, 5), "in the middle, between the houses");
        assertTrue(z.contains(64.5, 64, 30, 5), "just before the wall");
        assertFalse(z.contains(66, 64, 30, 5), "six blocks before the wall monsters may spawn again");
        assertFalse(z.contains(30, 30, 40, 5), "in the caves below");
    }

    @Test
    void aFarmOutsideHasItsOwnZone() {
        SafeZone z = city();
        assertEquals(1, z.outside().size(), "buildings inside need no zone of their own");
        assertTrue(z.contains(105, 64, 25, 5));
        assertFalse(z.contains(80, 64, 25, 5), "the field between city and farm");
    }

    @Test
    void nothingBuiltNothingProtected() {
        SafeZone z = SafeZone.of(List.of(), List.of(), 0);
        assertFalse(z.contains(0, 64, 0, 5));
    }
}
