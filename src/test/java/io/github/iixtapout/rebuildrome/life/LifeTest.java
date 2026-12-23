package io.github.iixtapout.rebuildrome.life;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class LifeTest {
    /** Two streets that cross, a square with a basin in the middle, and a terrace one can only reach over its stairs. */
    private static WalkMap town() {
        WalkMap m = new WalkMap(60, 60);
        for (int z = 0; z < 60; z++) for (int x = 0; x < 60; x++) {
            boolean street = Math.abs(x - 30) <= 3 || Math.abs(z - 30) <= 1, square = x >= 36 && x <= 50 && z >= 34 && z <= 48, way = x == 43 && z > 30 && z < 34;
            boolean basin = Math.hypot(x - 43, z - 41) < 4;
            if ((street || square || way) && !basin) m.feet[z * 60 + x] = 64;
        }
        for (int z = 5; z < 15; z++) for (int x = 34; x < 50; x++) m.feet[z * 60 + x] = 67;
        for (int k = 0; k < 6; k++) m.feet[(20 - k) * 60 + 40] = 64 + (k + 1) * 0.5f;
        for (int x = 34; x <= 40; x++) m.feet[21 * 60 + x] = 64;
        return m;
    }

    @Test
    void everybodyFindsTheWay() {
        WalkMap m = town();
        byte[] f = m.field(41 * 60 + 38);
        assertTrue(m.length(f, 2 * 60 + 30) > 40, "from the end of the street");
        assertTrue(m.length(f, 6 * 60 + 48) > 40, "from the terrace");
        assertEquals(-1, m.length(f, 0));
        // up to the terrace only over the stairs
        for (int at = 6 * 60 + 48, n = 0; f[at] != WalkMap.GOAL; n++) {
            int to = at + WalkMap.DZ[f[at]] * 60 + WalkMap.DX[f[at]];
            assertTrue(Math.abs(m.feet[to] - m.feet[at]) <= WalkMap.STEP && n < 500);
            at = to;
        }
    }

    @Test
    void walkingAlongTheFieldNeverLeavesTheStreet() {
        WalkMap m = town();
        byte[] f = m.field(47 * 60 + 49);
        double x = 28.2, z = 1.4;
        int n = 0;
        while (Math.hypot(x - 49.5, z - 47.5) > 0.2) {
            double[] to = m.ahead(f, x, z, 12);
            assertNotNull(to);
            double dx = to[0] - x, dz = to[1] - z, far = Math.hypot(dx, dz), s = Math.min(0.1, far);
            x += dx / Math.max(far, 1e-6) * s;
            z += dz / Math.max(far, 1e-6) * s;
            assertTrue(m.open((int) Math.floor(x), (int) Math.floor(z)), "off the street at " + x + " " + z);
            assertTrue(++n < 2000, "never arrives");
        }
        assertTrue(n < 900, "a long way round: " + n);
    }

    @Test
    void aBigTownIsQuickToWorkOut() {
        WalkMap m = new WalkMap(420, 420);
        for (int z = 0; z < 420; z++) for (int x = 0; x < 420; x++) if (x % 40 < 5 || z % 40 < 5) m.feet[z * 420 + x] = 70;
        for (int k = 0; k < 20; k++) m.field(210 * 420 + 1 + k * 40);      // warm up
        long t = System.nanoTime();
        for (int k = 0; k < 10; k++) m.field(210 * 420 + 1 + k * 40);
        double ms = (System.nanoTime() - t) / 1e7;
        assertTrue(ms < 30, ms + " ms per field");
    }

    @Test
    void theDayHasItsRhythm() {
        assertTrue(LifeRules.out(3000, false) > 0.9 && LifeRules.out(11000, false) > 0.9);
        assertTrue(LifeRules.out(18000, false) < 0.15);
        assertTrue(LifeRules.out(3000, true) <= 0.25);
        for (long t = 0; t < 24000; t += 100) assertTrue(Math.abs(LifeRules.out(t, false) - LifeRules.out(t + 100, false)) < 0.06, "jump at " + t);
        double[] night = LifeRules.weights(18000, false), morning = LifeRules.weights(1000, false);
        assertTrue(night[LifeRules.Role.CHILDREN.ordinal()] == 0 && night[LifeRules.Role.WATCH.ordinal()] > 0 && morning[LifeRules.Role.WATCH.ordinal()] == 0);
        assertEquals(LifeRules.Role.values().length, night.length);
        Random r = new Random(4);
        for (int k = 0; k < 500; k++) assertNotSame(LifeRules.Role.WATCH, LifeRules.choose(morning, r));
    }

    @Test
    void crowdsGrowWithTheTownButStayPayable() {
        int vicus = LifeRules.crowd(6, 0, 8, 1, 60), urbs = LifeRules.crowd(40, 5, 80, 1, 60);
        assertTrue(vicus >= 6 && vicus <= 12, "vicus " + vicus);
        assertTrue(urbs > 45 && urbs <= 60, "urbs " + urbs);
        assertEquals(0, LifeRules.crowd(40, 5, 80, 0, 60));
    }
}
