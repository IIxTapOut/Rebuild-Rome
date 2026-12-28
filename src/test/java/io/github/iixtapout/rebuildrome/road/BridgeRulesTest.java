package io.github.iixtapout.rebuildrome.road;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BridgeRulesTest {
    /** A river of that breadth running north to south, slightly aslant. */
    private static RoadRules.Terrain river(int wide) {
        return new RoadRules.Terrain() {
            @Override public int ground(int x, int z) { return 65; }
            @Override public int water(int x, int z) { return Math.abs(x - z * 0.2) < wide / 2.0 ? 62 : Integer.MIN_VALUE; }
        };
    }

    private static List<double[]> line(int x0, int z0, int x1, int z1) { return RoadRules.resample(List.of(new double[]{x0, z0}, new double[]{x1, z1}), 1.0); }

    @Test
    void bridgesStandSquarelyToTheRiver() {
        for (int wide : new int[]{10, 24, 60, 100}) {
            var t = river(wide);
            var way = BridgeRules.straighten(t, line(-160, -70, 160, 90));
            var spans = BridgeRules.spans(t, way);
            assertEquals(1, spans.size(), "one bridge over " + wide);
            var s = spans.getFirst();
            assertTrue(s.length() <= wide * 1.1 + 4, wide + " wide, bridge of " + s.length());
            double z = way.get(s.k0())[1];
            for (int k = s.k0() - 2; k <= s.k1() + 2; k++) assertEquals(z, way.get(k)[1], 0.01, "it runs dead straight");
            for (int k = 1; k < way.size(); k++) assertTrue(Math.hypot(way.get(k)[0] - way.get(k - 1)[0], way.get(k)[1] - way.get(k - 1)[1]) < 1.5, "no gap in the road");
            assertEquals(-160, way.getFirst()[0], 0.01);
            assertEquals(160, way.getLast()[0], 0.5);
        }
    }

    @Test
    void theDeckRisesGentlyToTheMiddle() {
        var s = new BridgeRules.Span(100, 199, 62, true);
        int first = BridgeRules.deck(s, 100), top = BridgeRules.deck(s, 150);
        assertTrue(top > first && top - first <= 10, first + " to " + top);
        for (int k = 101; k < 200; k++) assertTrue(Math.abs(BridgeRules.deck(s, k) - BridgeRules.deck(s, k - 1)) <= 1);
        assertEquals(BridgeRules.deck(s, 100), BridgeRules.deck(s, 199), 1);
    }

    @Test
    void archesAreEvenlySpaced() {
        List<Integer> piers = new ArrayList<>();
        for (int k = 0; k < 104; k++) if (BridgeRules.bay(k, 104, 11.5).pier() < 0.6) piers.add(k);
        assertTrue(piers.size() >= 8, piers.toString());
    }
}
