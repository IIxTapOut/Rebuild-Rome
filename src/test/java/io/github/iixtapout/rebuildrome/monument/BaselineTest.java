package io.github.iixtapout.rebuildrome.monument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BaselineTest {
    @Test
    void redrawnBlueprintDoesNotDestroyTheBuilding() {
        Baseline old = new Baseline(1, 0.95);
        Baseline now = Baseline.check(old, 2, 0.3);                    // new drawing: the old house fits only a third
        assertEquals(new Baseline(2, 0.3), now);
        assertSame(now, Baseline.check(now, 2, 0.28));                 // and still counts the next day
    }

    @Test
    void destructionIsNoticed() {
        assertNull(Baseline.check(new Baseline(1, 0.95), 1, 0.5));
        assertNull(Baseline.check(new Baseline(2, 0.3), 2, 0.1));
        assertNull(Baseline.check(null, 1, 0.05), "nothing there at all");
    }

    @Test
    void smallChangesAndRepairs() {
        Baseline b = new Baseline(1, 0.9);
        assertSame(b, Baseline.check(b, 1, 0.8));
        assertEquals(0.97, Baseline.check(b, 1, 0.97).share());
    }
}
