package io.github.iixtapout.rebuildrome.road;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Pure road geometry (unit-tested, no Minecraft classes): route finding on a coarse grid, smoothing, the height
 * profile with a maximum grade, bridges over water and the cross-section of cells to build.
 *
 * Coordinates are block x/z. Heights are the y of the topmost solid block (the road surface replaces it).
 */
public final class RoadRules {
    private RoadRules() {}

    /** Coarse grid of the route search. */
    public static final int STEP = 16;
    /** Longest road the network plans (straight-line distance between the ends). */
    public static final int MAX_LENGTH = 1100;
    /** Longest bridge (blocks of water in a row). Longer crossings → no road. */
    public static final int MAX_BRIDGE = 124;
    /** Maximum grade of the finished road (blocks up per block along). */
    public static final double MAX_GRADE = 0.4;
    /** Deck of a bridge lies this high above the water surface. */
    public static final int BRIDGE_CLEARANCE = 3;

    /** Terrain as seen by the planner. */
    public interface Terrain {
        /** y of the topmost solid block (ignores trees and water). */
        int ground(int x, int z);
        /** y of the water surface, or {@link Integer#MIN_VALUE} when the column is dry. */
        int water(int x, int z);
        /** Quick estimate of {@link #ground} for the route search (default: the same). */
        default int roughGround(int x, int z) { return ground(x, z); }
        /** Water surface for the route search (default: {@link #water}). */
        default int roughWater(int x, int z) { return water(x, z); }
        /** Areas the road must not cross (settlements, camps); the ends themselves are always allowed. */
        default boolean blocked(int x, int z) { return false; }
    }

    // ------------------------------------------------------------------ route

    private record Node(int i, int j, double g, double f, Node parent) {}

    /**
     * A* on a {@link #STEP} grid from (x0,z0) to (x1,z1). Costs: distance, slope (steep is expensive, very steep
     * nearly forbidden), water (bridges are expensive). Returns the coarse way points (start and goal exact),
     * or an empty list when no route exists within the node budget.
     */
    public static List<int[]> findPath(Terrain t, int x0, int z0, int x1, int z1, int maxNodes) {
        return findPath(t, x0, z0, x1, z1, maxNodes, STEEPEST);
    }

    /** Steepest step the route search allows: steeper hillsides are climbed in serpentines (Finn 21.12.). */
    public static final double STEEPEST = 0.45;
    /** Moves: 8 neighbours plus the 8 "knight" moves, so the route can follow contour lines closely. */
    private static final int[][] MOVES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1},
            {2, 1}, {2, -1}, {-2, 1}, {-2, -1}, {1, 2}, {1, -2}, {-1, 2}, {-1, -2}};

    /** As above with an explicit slope limit (a gentler fallback is tried when nothing is found). */
    public static List<int[]> findPath(Terrain t, int x0, int z0, int x1, int z1, int maxNodes, double steepest) {
        int si = Math.round(x0 / (float) STEP), sj = Math.round(z0 / (float) STEP);
        int gi = Math.round(x1 / (float) STEP), gj = Math.round(z1 / (float) STEP);
        // search window: box around both ends plus a margin
        int margin = Math.max(14, (Math.abs(si - gi) + Math.abs(sj - gj)) / 6);
        int minI = Math.min(si, gi) - margin, maxI = Math.max(si, gi) + margin;
        int minJ = Math.min(sj, gj) - margin, maxJ = Math.max(sj, gj) + margin;
        Map<Long, int[]> cache = new HashMap<>();
        Map<Long, Double> best = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
        open.add(new Node(si, sj, 0, heuristic(si, sj, gi, gj), null));
        best.put(key(si, sj), 0.0);
        int expanded = 0;
        while (!open.isEmpty() && expanded < maxNodes) {
            Node n = open.poll();
            if (n.g > best.getOrDefault(key(n.i, n.j), Double.MAX_VALUE) + 1e-9) continue;
            if (n.i == gi && n.j == gj) return unwind(n, x0, z0, x1, z1);
            expanded++;
            int[] here = sample(t, cache, n.i, n.j);
            for (int[] mv : MOVES) {
                {
                    int di = mv[0], dj = mv[1];
                    int ni = n.i + di, nj = n.j + dj;
                    if (ni < minI || ni > maxI || nj < minJ || nj > maxJ) continue;
                    boolean end = (ni == gi && nj == gj);
                    if (!end && t.blocked(ni * STEP, nj * STEP)) continue;
                    int[] there = sample(t, cache, ni, nj);
                    if (!end && there[1] != Integer.MIN_VALUE && open(t, cache, ni, nj)) continue;
                    double len = STEP * Math.sqrt(di * di + dj * dj);
                    // near the ends (settlement terraces, colony ground) a steeper ramp is fine
                    boolean nearEnd = Math.abs(n.i - si) + Math.abs(n.j - sj) <= 2 || Math.abs(ni - gi) + Math.abs(nj - gj) <= 2;
                    double c = stepCost(here, there, len, nearEnd ? Math.max(steepest, 1.6) : steepest);
                    if (Double.isInfinite(c)) continue;
                    double g = n.g + c;
                    long k = key(ni, nj);
                    if (g < best.getOrDefault(k, Double.MAX_VALUE)) {
                        best.put(k, g);
                        open.add(new Node(ni, nj, g, g + heuristic(ni, nj, gi, gj), n));
                    }
                }
            }
        }
        return List.of();
    }

    /** Out on a lake or a sea, farther from every shore than a bridge can reach: the way leads round it. */
    private static boolean open(Terrain t, Map<Long, int[]> cache, int i, int j) {
        for (int[] d : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) if (sample(t, cache, i + d[0], j + d[1])[1] == Integer.MIN_VALUE) return false;
        return true;
    }

    /** {ground, waterSurfaceOrMin} of a grid node. */
    private static int[] sample(Terrain t, Map<Long, int[]> cache, int i, int j) {
        return cache.computeIfAbsent(key(i, j), k -> new int[]{t.roughGround(i * STEP, j * STEP), t.roughWater(i * STEP, j * STEP)});
    }

    /** Cost of one grid step; infinite = impassable. Public for tests. */
    public static double stepCost(int[] a, int[] b, double len) {
        return stepCost(a, b, len, STEEPEST);
    }

    /**
     * Gentle slopes cost little, from a grade of 0.2 on the price rises steeply, beyond {@code steepest} the step is
     * impossible – so a road climbs a steep hillside along it, in serpentines, instead of straight up.
     */
    public static double stepCost(int[] a, int[] b, double len, double steepest) {
        boolean wa = a[1] != Integer.MIN_VALUE, wb = b[1] != Integer.MIN_VALUE;
        double ha = wa ? a[1] + BRIDGE_CLEARANCE : a[0], hb = wb ? b[1] + BRIDGE_CLEARANCE : b[0];
        double slope = Math.abs(hb - ha) / len;
        if (slope > steepest) return Double.POSITIVE_INFINITY;
        double c = len * (1 + 2 * slope + (slope > 0.2 ? 40 * (slope - 0.2) : 0));
        if (wb) {
            int depth = b[1] - b[0];
            c += len * (4 + 0.5 * Math.min(depth, 30));   // bridges are long and expensive
        }
        return c;
    }

    /** Slightly greedy (weighted A*): far fewer terrain samples, routes only a little longer. */
    private static double heuristic(int i, int j, int gi, int gj) {
        return 1.4 * STEP * Math.hypot(i - gi, j - gj);
    }

    private static List<int[]> unwind(Node n, int x0, int z0, int x1, int z1) {
        List<int[]> rev = new ArrayList<>();
        for (Node c = n; c != null; c = c.parent) rev.add(new int[]{c.i * STEP, c.j * STEP});
        List<int[]> out = new ArrayList<>();
        for (int k = rev.size() - 1; k >= 0; k--) out.add(rev.get(k));
        out.set(0, new int[]{x0, z0});
        out.set(out.size() - 1, new int[]{x1, z1});
        return out;
    }

    private static long key(int i, int j) {
        return ((long) i << 32) ^ (j & 0xFFFFFFFFL);
    }

    // ------------------------------------------------------------------ line

    /** Chaikin corner cutting (keeps the ends), {@code rounds} times. */
    public static List<double[]> smooth(List<int[]> pts, int rounds) {
        List<double[]> p = new ArrayList<>();
        for (int[] q : pts) p.add(new double[]{q[0], q[1]});
        for (int r = 0; r < rounds && p.size() > 2; r++) {
            List<double[]> n = new ArrayList<>();
            n.add(p.get(0));
            for (int k = 0; k < p.size() - 1; k++) {
                double[] a = p.get(k), b = p.get(k + 1);
                if (k > 0) n.add(new double[]{0.75 * a[0] + 0.25 * b[0], 0.75 * a[1] + 0.25 * b[1]});
                if (k < p.size() - 2) n.add(new double[]{0.25 * a[0] + 0.75 * b[0], 0.25 * a[1] + 0.75 * b[1]});
            }
            n.add(p.get(p.size() - 1));
            p = n;
        }
        return p;
    }

    /** Points every {@code spacing} blocks along the polyline (first and last included). */
    public static List<double[]> resample(List<double[]> line, double spacing) {
        List<double[]> out = new ArrayList<>();
        if (line.isEmpty()) return out;
        out.add(line.get(0));
        double carry = 0;
        for (int k = 0; k < line.size() - 1; k++) {
            double[] a = line.get(k), b = line.get(k + 1);
            double seg = Math.hypot(b[0] - a[0], b[1] - a[1]);
            double d = spacing - carry;
            while (d <= seg) {
                double f = d / seg;
                out.add(new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f});
                d += spacing;
            }
            carry = seg - (d - spacing);
        }
        double[] last = line.get(line.size() - 1), tail = out.get(out.size() - 1);
        if (Math.hypot(last[0] - tail[0], last[1] - tail[1]) > spacing * 0.3) out.add(last);
        else out.set(out.size() - 1, last);
        return out;
    }

    public static double length(List<double[]> line) {
        double s = 0;
        for (int k = 0; k < line.size() - 1; k++) s += Math.hypot(line.get(k + 1)[0] - line.get(k)[0], line.get(k + 1)[1] - line.get(k)[1]);
        return s;
    }

    /** Point at share {@code f} (0..1) of the polyline's length. */
    public static double[] pointAt(List<double[]> line, double f) {
        if (line.size() == 1) return line.get(0);
        double target = Math.max(0, Math.min(1, f)) * length(line), s = 0;
        for (int k = 0; k < line.size() - 1; k++) {
            double[] a = line.get(k), b = line.get(k + 1);
            double seg = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (s + seg >= target && seg > 0) {
                double t = (target - s) / seg;
                return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
            }
            s += seg;
        }
        return line.get(line.size() - 1);
    }

    // ------------------------------------------------------------------ height profile

    /**
     * Road surface heights (in half blocks) for the 1-block-spaced points. Ground is averaged over a window, water
     * points get a bridge deck, then the grade is limited in both directions. The ends keep their ground height so
     * the road meets the settlement streets.
     *
     * @return {heightsHalf, bridgeFlags(0/1)}
     */
    public static int[][] profile(Terrain t, List<double[]> pts) {
        return profile(t, pts, null, true, true);
    }

    /**
     * Profile of a stretch of road. {@code preset} (half blocks, {@link Integer#MIN_VALUE} = free) holds heights
     * already laid by neighbouring stretches; they are kept. {@code startIsEnd}/{@code endIsEnd}: the first/last
     * point is a real end of the road and keeps its ground height.
     */
    public static int[][] profile(Terrain t, List<double[]> pts, int[] preset, boolean startIsEnd, boolean endIsEnd) {
        return profile(t, pts, preset, startIsEnd, endIsEnd, null);
    }

    /** @param deck height of a bridge whose place is known already, in half blocks; {@link Integer#MIN_VALUE} where there is none */
    public static int[][] profile(Terrain t, List<double[]> pts, int[] preset, boolean startIsEnd, boolean endIsEnd, int[] deck) {
        int n = pts.size();
        double[] raw = new double[n];
        int[] bridge = new int[n];
        for (int k = 0; k < n; k++) {
            int x = (int) Math.floor(pts.get(k)[0]), z = (int) Math.floor(pts.get(k)[1]);
            int w = t.water(x, z);
            if (deck != null && deck[k] != Integer.MIN_VALUE) { raw[k] = deck[k] / 2.0; bridge[k] = 1; }
            else if (w != Integer.MIN_VALUE) { raw[k] = w + BRIDGE_CLEARANCE; bridge[k] = 1; }
            else raw[k] = t.ground(x, z);
        }
        // widen bridges by 2 points on each side (abutments)
        int[] wide = bridge.clone();
        for (int k = 0; k < n; k++) if (bridge[k] == 1) for (int d = -2; d <= 2; d++) if (k + d >= 0 && k + d < n) wide[k + d] = 1;
        double[] h = new double[n];
        int win = 4;
        for (int k = 0; k < n; k++) {
            if (deck != null && bridge[k] == 1 && deck[k] != Integer.MIN_VALUE) { h[k] = raw[k]; continue; }
            if (deck != null && wide[k] == 1) {                                 // the abutments are as high as the bridge begins
                int q = -1;
                for (int d = -2; d <= 2; d++) if (k + d >= 0 && k + d < n && deck[k + d] != Integer.MIN_VALUE && (q < 0 || Math.abs(d) < Math.abs(q - k))) q = k + d;
                if (q >= 0) { h[k] = raw[q]; continue; }
            }
            if (wide[k] == 1) { h[k] = bridgeDeck(raw, bridge, k); continue; }
            double s = 0; int c = 0;
            for (int d = -win; d <= win; d++) {
                int q = k + d;
                if (q < 0 || q >= n || bridge[q] == 1) continue;
                s += raw[q]; c++;
            }
            h[k] = c == 0 ? raw[k] : s / c;
        }
        boolean[] fixed = new boolean[n];
        for (int k = 0; k < n; k++) fixed[k] = wide[k] == 1;
        if (startIsEnd) { h[0] = raw[0]; fixed[0] = true; }
        if (endIsEnd) { h[n - 1] = raw[n - 1]; fixed[n - 1] = true; }
        if (preset != null)
            for (int k = 0; k < n; k++)
                if (preset[k] != Integer.MIN_VALUE) { h[k] = preset[k] / 2.0; fixed[k] = true; }
        // grade limit: fixed points stay; everything else is pulled into the cone around them
        double[] lo = new double[n], hi = new double[n];
        java.util.Arrays.fill(lo, Double.NEGATIVE_INFINITY);
        java.util.Arrays.fill(hi, Double.POSITIVE_INFINITY);
        for (int j = 0; j < n; j++) {
            if (!fixed[j]) continue;
            for (int k = 0; k < n; k++) {
                lo[k] = Math.max(lo[k], h[j] - MAX_GRADE * Math.abs(k - j));
                hi[k] = Math.min(hi[k], h[j] + MAX_GRADE * Math.abs(k - j));
            }
        }
        for (int k = 1; k < n; k++) if (!fixed[k]) h[k] = clamp(h[k], h[k - 1], false);
        for (int k = n - 2; k >= 0; k--) if (!fixed[k]) h[k] = clamp(h[k], h[k + 1], false);
        for (int k = 0; k < n; k++) if (!fixed[k] && lo[k] <= hi[k]) h[k] = Math.max(lo[k], Math.min(hi[k], h[k]));
        int[] half = new int[n];
        for (int k = 0; k < n; k++) half[k] = (int) Math.round(h[k] * 2);
        return new int[][]{half, bridge};
    }

    private static double bridgeDeck(double[] raw, int[] bridge, int k) {
        // the whole bridge is level: highest deck of the connected water run nearby
        double m = Double.NEGATIVE_INFINITY;
        for (int d = -MAX_BRIDGE; d <= MAX_BRIDGE; d++) {
            int q = k + d;
            if (q < 0 || q >= raw.length) continue;
            if (bridge[q] == 1 && Math.abs(d) <= MAX_BRIDGE) m = Math.max(m, raw[q]);
        }
        return m == Double.NEGATIVE_INFINITY ? raw[k] : m;
    }

    private static double clamp(double v, double prev, boolean fixed) {
        if (fixed) return v;
        return Math.max(prev - MAX_GRADE, Math.min(prev + MAX_GRADE, v));
    }

    /** Longest run of water points. */
    public static int longestBridge(int[] bridge) {
        int best = 0, run = 0;
        for (int b : bridge) { run = b == 1 ? run + 1 : 0; best = Math.max(best, run); }
        return best;
    }

    // ------------------------------------------------------------------ cross-section

    /** Parts of the cross-section. */
    public static final int PAVE = 0, CURB = 1, SHOULDER = 2, BANK = 3, PARAPET = 4, MILESTONE = 5, LANTERN = 6, SIGN = 7, OUTSIDE = 8;

    /**
     * Cells of the finished road: for each block column the nearest road point decides the part (by lateral
     * distance) and the height. Banks (embankment/cutting slopes) are added outside the shoulder where the road
     * lies above or below the ground. Each cell: {x, z, heightHalf, part, pointIndex, bridge(0/1)}; those of a bridge go on with: point along the
     * bridge, its length, distance from the middle line in half blocks (signed), and the direction towards the positive side times 100.
     */
    public static List<int[]> cells(Terrain t, List<double[]> pts, int[] half, int[] bridge, double pave, double curb, double shoulder) {
        int[][] span = new int[pts.size()][];
        for (int k = 0; k < span.length; k++) {
            if (bridge[k] == 0) continue;
            int a = k, b = k;
            while (a > 0 && bridge[a - 1] == 1) a--;
            while (b < span.length - 1 && bridge[b + 1] == 1) b++;
            for (int q = a; q <= b; q++) span[q] = new int[]{q - a, b - a + 1};
            k = b;
        }
        return cells(t, pts, half, bridge, pave, curb, shoulder, span);
    }

    /** From this length on every bridge is as broad as a Roman road. */
    private static final int BROAD = 14;

    /** @param span for every point of a bridge: how far along it, its length, and twice the place of its wide opening; else null */
    public static List<int[]> cells(Terrain t, List<double[]> pts, int[] half, int[] bridge, double pave, double curb, double shoulder, int[][] span) {
        Map<Long, int[]> map = new HashMap<>();
        Map<Long, Double> dist = new HashMap<>();
        int n = pts.size();
        for (int k = 0; k < n; k++) {
            double[] p = pts.get(k);
            double[] a = pts.get(Math.max(0, k - 2)), b = pts.get(Math.min(n - 1, k + 2));
            double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
            if (len == 0) continue;
            double nx = -dz / len, nz = dx / len;
            double y = half[k] / 2.0;
            int extra = 0;
            if (bridge[k] == 0) {
                int g = t.ground((int) Math.floor(p[0]), (int) Math.floor(p[1]));
                extra = Math.min(6, (int) Math.abs(Math.floor(y) - g));
            }
            boolean broad = bridge[k] == 1 && span[k] != null && span[k][1] >= BROAD;
            double pv = broad ? Math.max(1.5, pave) : pave, cb = broad ? Math.max(2.5, curb) : curb;
            double reach = (bridge[k] == 1 ? cb + 2 : shoulder) + extra;
            for (double o = -reach; o <= reach + 1e-6; o += 0.5) {
                double x = p[0] + nx * o, z = p[1] + nz * o;
                int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
                long key = ((long) bx << 32) ^ (bz & 0xFFFFFFFFL);
                double cx = bx + 0.5 - p[0], cz = bz + 0.5 - p[1];
                double lat = Math.abs(cx * nx + cz * nz);
                double along = Math.abs(cx * (dx / len) + cz * (dz / len));
                double score = lat + along * 0.5;
                if (score >= dist.getOrDefault(key, Double.MAX_VALUE)) continue;
                int part;
                if (bridge[k] == 1) part = lat <= cb ? (lat <= pv ? PAVE : CURB) : lat <= cb + 1 ? PARAPET : OUTSIDE;
                else if (lat <= pave) part = PAVE;
                else if (lat <= curb) part = CURB;
                else if (lat <= shoulder) part = SHOULDER;
                else part = BANK;
                int h = half[k];
                if (part == BANK) {
                    // slope down/up by one block per block outside the shoulder, towards the natural ground
                    int out = (int) Math.ceil(lat - shoulder);
                    int g = t.ground(bx, bz);
                    double roadY = Math.floor(y);
                    if (g < roadY) h = (int) Math.round(Math.max(g, roadY - out) * 2);
                    else if (g > roadY) h = (int) Math.round(Math.min(g, roadY + out) * 2);
                    else continue;
                }
                dist.put(key, score);
                map.put(key, bridge[k] == 0 || span[k] == null ? new int[]{bx, bz, h, part, k, bridge[k]}
                        : new int[]{bx, bz, h, part, k, 1, span[k][0], span[k][1], (int) Math.round((cx * nx + cz * nz) * 2), (int) Math.round(nx * 100), (int) Math.round(nz * 100), span[k].length > 2 ? span[k][2] : span[k][1]});
            }
        }
        List<int[]> out = new ArrayList<>(map.values());
        out.sort((a, b) -> a[4] != b[4] ? Integer.compare(a[4], b[4]) : Integer.compare(a[3], b[3]));
        return out;
    }

    // ------------------------------------------------------------------ network

    /**
     * Neighbours to connect a new node {@code (x,z)} to: nearest first, at most {@code max}, each within
     * {@link #MAX_LENGTH}, and only if no third node is closer to both ends (relative neighbourhood graph →
     * a sparse network without parallel roads).
     *
     * @param others {x, z} of the existing nodes
     * @return indices into {@code others}
     */
    public static List<Integer> neighbours(int x, int z, List<int[]> others, int max) { return neighbours(x, z, others, max, MAX_LENGTH); }

    /** The nearest of them within {@code reach}, whatever lies between. */
    public static List<Integer> nearest(int x, int z, List<int[]> others, int max, int reach) {
        return java.util.stream.IntStream.range(0, others.size()).boxed().filter(k -> d(x, z, others.get(k)) <= reach)
                .sorted(java.util.Comparator.comparingDouble(k -> d(x, z, others.get(k)))).limit(max).toList();
    }

    public static List<Integer> neighbours(int x, int z, List<int[]> others, int max, int reach) {
        List<Integer> idx = new ArrayList<>();
        for (int k = 0; k < others.size(); k++) idx.add(k);
        idx.sort((a, b) -> Double.compare(d(x, z, others.get(a)), d(x, z, others.get(b))));
        List<Integer> out = new ArrayList<>();
        for (int k : idx) {
            if (out.size() >= max) break;
            double dab = d(x, z, others.get(k));
            if (dab > reach || dab < 1) continue;
            boolean free = true;
            for (int w = 0; w < others.size() && free; w++) {
                if (w == k) continue;
                if (Math.max(d(x, z, others.get(w)), d(others.get(k)[0], others.get(k)[1], others.get(w))) < dab) free = false;
            }
            if (free) out.add(k);
        }
        return out;
    }

    private static double d(int x, int z, int[] o) {
        return Math.hypot(o[0] - x, o[1] - z);
    }

    /** Blocks per in-game day that the road builders of a player road lay. */
    public static final int BUILD_PER_DAY = 480;

    /** Is point {@code k} of {@code n} already laid when {@code progress} points are done (from both ends)? */
    public static boolean ready(int k, int n, int progress) {
        if (progress >= n) return true;
        int half = (progress + 1) / 2;
        return k < half || k >= n - progress / 2;
    }
}
