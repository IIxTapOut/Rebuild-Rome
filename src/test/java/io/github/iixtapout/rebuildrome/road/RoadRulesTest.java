package io.github.iixtapout.rebuildrome.road;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoadRulesTest {
    /** Flat land at y=64 with a hill (x 100..140) and a lake (x 200..230). */
    static final RoadRules.Terrain WORLD = new RoadRules.Terrain() {
        @Override public int ground(int x, int z) {
            if (x >= 100 && x <= 140 && z > -200 && z < 30) return 64 + 30;
            if (x >= 200 && x <= 230) return 55;
            return 64;
        }
        @Override public int water(int x, int z) { return x >= 200 && x <= 230 ? 62 : Integer.MIN_VALUE; }
    };

    @Test
    void routeAvoidsSteepHill() {
        List<int[]> path = RoadRules.findPath(WORLD, 0, 0, 180, 0, 20000);
        assertFalse(path.isEmpty());
        assertArrayEquals(new int[]{0, 0}, path.get(0));
        assertArrayEquals(new int[]{180, 0}, path.get(path.size() - 1));
        // the hill spans z -200..30; going around it to the south (z >= 30) is cheaper than over a 30-block wall
        assertTrue(path.stream().filter(p -> p[0] >= 100 && p[0] <= 140).allMatch(p -> p[1] >= 30), "must pass the hill");
    }

    /** A lake 300 blocks wide with a shore in the south: no way across it, one round it. */
    @Test
    void routeLeadsRoundALake() {
        RoadRules.Terrain lake = new RoadRules.Terrain() {
            @Override public int ground(int x, int z) { return x > 200 && x < 500 && z < 260 ? 50 : 65; }
            @Override public int water(int x, int z) { return ground(x, z) == 50 ? 63 : Integer.MIN_VALUE; }
        };
        List<int[]> path = RoadRules.findPath(lake, 0, 0, 700, 0, 60000);
        assertFalse(path.isEmpty(), "no way round the lake");
        assertTrue(path.stream().filter(p -> p[0] > 250 && p[0] < 450).allMatch(p -> p[1] > 200), "through the lake");
    }

    @Test
    void steepHillsideIsClimbedInSerpentines() {
        // a long hillside: 0.8 blocks up per block between z=40 and z=140
        RoadRules.Terrain hill = new RoadRules.Terrain() {
            @Override public int ground(int x, int z) { return 64 + (int) Math.round(0.8 * Math.max(0, Math.min(100, z - 40))); }
            @Override public int water(int x, int z) { return Integer.MIN_VALUE; }
        };
        List<int[]> path = RoadRules.findPath(hill, 0, 0, 0, 176, 60000);
        assertFalse(path.isEmpty(), "no route up the hill");
        double len = 0;
        for (int k = 1; k < path.size(); k++) {
            int[] a = path.get(k - 1), b = path.get(k);
            double d = Math.hypot(b[0] - a[0], b[1] - a[1]);
            len += d;
            if (k > 1 && k < path.size() - 1)
                assertTrue(Math.abs(hill.ground(b[0], b[1]) - hill.ground(a[0], a[1])) / d <= RoadRules.STEEPEST + 1e-9, "too steep at " + k);
        }
        assertTrue(len > 176 * 1.6, "should wind up the slope, length " + len);
    }

    @Test
    void profileRespectsGradeAndBuildsBridge() {
        List<double[]> line = RoadRules.resample(List.of(new double[]{150, 50}, new double[]{280, 50}), 1);
        int[][] prof = RoadRules.profile(WORLD, line);
        int[] half = prof[0], bridge = prof[1];
        for (int k = 1; k < half.length; k++)
            assertTrue(Math.abs(half[k] - half[k - 1]) <= 1 + 0.001, "grade at " + k);   // ≤ 0.5 block per block
        int mid = line.size() / 2 + 0;
        int k215 = 0;
        for (int k = 0; k < line.size(); k++) if ((int) line.get(k)[0] == 215) k215 = k;
        assertEquals(1, bridge[k215]);
        assertEquals((62 + RoadRules.BRIDGE_CLEARANCE) * 2, half[k215]);
        assertEquals(31, RoadRules.longestBridge(bridge));
        assertTrue(mid > 0);
    }

    @Test
    void cellsHavePaveCurbShoulder() {
        List<double[]> line = RoadRules.resample(List.of(new double[]{0, 0.5}, new double[]{40, 0.5}), 1);
        int[][] prof = RoadRules.profile(WORLD, line);
        var cells = RoadRules.cells(WORLD, line, prof[0], prof[1], 1.5, 2.5, 3.5);
        // column x=20: z -3..3 → shoulder, curb, pave ×3, curb, shoulder
        long pave = cells.stream().filter(c -> c[0] == 20 && c[3] == RoadRules.PAVE).count();
        long curb = cells.stream().filter(c -> c[0] == 20 && c[3] == RoadRules.CURB).count();
        long shoulder = cells.stream().filter(c -> c[0] == 20 && c[3] == RoadRules.SHOULDER).count();
        assertEquals(3, pave);
        assertEquals(2, curb);
        assertEquals(2, shoulder);
        assertTrue(cells.stream().allMatch(c -> c[2] == 128));
    }

    @Test
    void smoothKeepsEndsAndResampleSpacing() {
        var s = RoadRules.smooth(List.of(new int[]{0, 0}, new int[]{8, 8}, new int[]{16, 0}), 3);
        assertArrayEquals(new double[]{0, 0}, s.get(0), 1e-9);
        assertArrayEquals(new double[]{16, 0}, s.get(s.size() - 1), 1e-9);
        var r = RoadRules.resample(s, 1);
        for (int k = 1; k < r.size() - 1; k++)
            assertEquals(1, Math.hypot(r.get(k)[0] - r.get(k - 1)[0], r.get(k)[1] - r.get(k - 1)[1]), 0.02);
        double[] mid = RoadRules.pointAt(List.of(new double[]{0, 0}, new double[]{10, 0}), 0.5);
        assertEquals(5, mid[0], 1e-9);
    }

    @Test
    void neighboursFormSparseNetwork() {
        // a — b — c on a line: the new node at a connects only to b (c is shadowed by b)
        var others = List.of(new int[]{300, 0}, new int[]{600, 0}, new int[]{5000, 0});
        assertEquals(List.of(0), RoadRules.neighbours(0, 0, others, 3));
        // two nodes in different directions: both
        var star = List.of(new int[]{300, 0}, new int[]{0, 300});
        assertEquals(2, RoadRules.neighbours(0, 0, star, 3).size());
    }

    @Test
    void builtFromBothEnds() {
        assertTrue(RoadRules.ready(0, 100, 2));
        assertTrue(RoadRules.ready(99, 100, 2));
        assertFalse(RoadRules.ready(50, 100, 2));
        assertTrue(RoadRules.ready(50, 100, 100));
    }
}
