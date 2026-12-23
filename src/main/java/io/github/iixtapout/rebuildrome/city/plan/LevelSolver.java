package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the heights of all streets and building sites together: as little earth as possible is moved, cuts and fills
 * balance, every entrance lies at street level and no street rises more than one block per step. A least-squares
 * problem (solved by relaxation), then rounded to whole blocks without breaking the rules.
 */
final class LevelSolver {
    /** Weight of a site against a street column, of smooth streets, of the link between an entrance and its street. */
    private static final double SITE = 0.3, SMOOTH_MAIN = 60, SMOOTH_SIDE = 32, NEIGHBOUR = 1.2;

    /** y of the top ground block of every cross-section and lot. */
    final int[] street, site;

    private final CityMap map;
    private final StreetNet net;
    private final List<Lot> lots;
    /** Links lot → cross-section: {lot, section, weight}. */
    private final List<double[]> doors = new ArrayList<>();
    private final List<double[]> sides = new ArrayList<>();

    LevelSolver(CityMap map, StreetNet net, List<Lot> lots, int market) {
        this.map = map;
        this.net = net;
        this.lots = lots;
        int n = net.count, m = lots.size();
        for (int i = 0; i < m; i++) {
            Lot l = lots.get(i);
            double area = l.rect().sizeX() * l.rect().sizeZ();
            if (i == market) {                                       // the market square meets all streets around it
                Rect r = l.rect().expand(BlockPacker.SETBACK + 1);
                java.util.Set<Integer> seen = new java.util.HashSet<>();
                CityPlan.each(r, map.w, map.d, c -> { if (net.at[c] >= 0) seen.add(net.at[c]); });
                for (int s : seen) doors.add(new double[]{i, s, area * SITE / Math.max(1, seen.size()) * 2});
            } else {
                int s = section(l);
                if (s >= 0) doors.add(new double[]{i, s, area * SITE * 0.9 + 30});
            }
            for (int j = 0; j < i; j++) {
                Rect a = l.rect().expand(2), b = lots.get(j).rect();
                if (a.intersects(b)) sides.add(new double[]{i, j, NEIGHBOUR * Math.min(l.rect().sizeX() + l.rect().sizeZ(), b.sizeX() + b.sizeZ()) / 2});
            }
        }
        double[] want = new double[n], weight = new double[n], y = new double[n], lw = new double[m], lm = new double[m], h = new double[m];
        for (int s = 0; s < n; s++) {
            boolean quay = false;                                    // the lane may touch the water: it stands on an embankment there
            for (int c : net.cells.get(s)) {
                want[s] += map.water[c] ? map.waterTop[c] + 1 : map.ground.get(c % map.w, c / map.w);
                quay |= map.water[c];
            }
            want[s] /= Math.max(1, net.cells.get(s).size());
            weight[s] = net.cells.get(s).size() * (quay ? 12 : 1);
            y[s] = want[s];
        }
        for (int i = 0; i < m; i++) {
            Rect r = lots.get(i).rect();
            lm[i] = map.mean(r);
            lw[i] = r.sizeX() * r.sizeZ() * SITE;
            h[i] = lm[i];
        }
        relax(want, weight, y, lm, lw, h, false, 400);
        limit(y, true);
        // whole blocks: sites first, then the streets follow their entrances
        site = new int[m];
        for (int i = 0; i < m; i++) site[i] = (int) Math.round(h[i]);
        for (int round = 0; round < 4; round++) {
            double[] fixed = new double[m];
            for (int i = 0; i < m; i++) fixed[i] = site[i];
            relax(want, weight, y, lm, lw, fixed, true, 200);
            limit(y, false);
            boolean changed = false;
            for (double[] l : doors) {
                int i = (int) l[0];
                if (i == market) continue;
                int t = (int) Math.floor(y[(int) l[1]] + 0.5);
                if (t != site[i]) { site[i] = round < 2 ? (int) Math.round((t + site[i]) / 2.0) : t; changed = true; }
            }
            if (!changed) break;
        }
        street = new int[n];
        for (int s = 0; s < n; s++) street[s] = (int) Math.floor(y[s] + 0.5);
        dry();
        for (double[] l : doors) if ((int) l[0] != market) site[(int) l[0]] = street[(int) l[1]];
        if (market >= 0) {                                           // the square lies as most of its streets do
            java.util.List<Integer> t = new ArrayList<>();
            for (double[] l : doors) if ((int) l[0] == market) t.add(street[(int) l[1]]);
            java.util.Collections.sort(t);
            if (!t.isEmpty()) site[market] = t.get(t.size() / 2);
        }
    }

    /** An embankment keeps every street above the water it crosses; the streets next to it rise with it, a block per step. */
    private void dry() {
        java.util.ArrayDeque<Integer> up = new java.util.ArrayDeque<>();
        for (int s = 0; s < street.length; s++) {
            int top = Integer.MIN_VALUE;
            for (int c : net.cells.get(s)) if (map.water[c]) top = Math.max(top, map.waterTop[c] + 1);
            if (street[s] < top) { street[s] = top; up.add(s); }
        }
        if (up.isEmpty()) return;
        List<Integer>[] nb = neighbours();
        while (!up.isEmpty()) {
            int s = up.poll();
            for (int o : nb[s]) if (street[o] < street[s] - 1) { street[o] = street[s] - 1; up.add(o); }
        }
    }

    @SuppressWarnings("unchecked")
    private List<Integer>[] neighbours() {
        List<Integer>[] nb = new List[street.length];
        for (int i = 0; i < nb.length; i++) nb[i] = new ArrayList<>(4);
        for (int[] l : net.links) { nb[l[0]].add(l[1]); nb[l[1]].add(l[0]); }
        return nb;
    }

    /** The cross-section in front of the entrance. */
    private int section(Lot l) { return section(map, net, l); }

    static int section(CityMap map, StreetNet net, Lot l) {
        for (int k = 1; k <= BlockPacker.SETBACK + 2; k++) {
            int x = l.doorX() + Lot.DX[l.side()] * k, z = l.doorZ() + Lot.DZ[l.side()] * k;
            if (map.in(x, z) && net.at[z * map.w + x] >= 0) return net.at[z * map.w + x];
        }
        return -1;
    }

    private void relax(double[] want, double[] weight, double[] y, double[] lm, double[] lw, double[] h, boolean sitesFixed, int rounds) {
        int n = y.length, m = h.length;
        double[] num = new double[n], den = new double[n];
        double[][] w = new double[net.links.length][];
        for (int i = 0; i < w.length; i++) {
            int[] l = net.links[i];
            boolean main = net.kind.get(l[0]) == Street.Kind.MAIN && net.kind.get(l[1]) == Street.Kind.MAIN;
            w[i] = new double[]{(main ? SMOOTH_MAIN : SMOOTH_SIDE) * Math.min(3, l[2])};
        }
        // Gauss–Seidel over the graph, alternating direction
        List<double[]>[] nb = lists(n);
        for (int i = 0; i < w.length; i++) { int[] l = net.links[i]; nb[l[0]].add(new double[]{l[1], w[i][0]}); nb[l[1]].add(new double[]{l[0], w[i][0]}); }
        List<double[]>[] ds = lists(n), dl = lists(m), ll = lists(m);
        for (double[] e : doors) { double k = sitesFixed ? e[2] * 40 : e[2]; ds[(int) e[1]].add(new double[]{e[0], k}); dl[(int) e[0]].add(new double[]{e[1], k}); }
        for (double[] e : sides) { ll[(int) e[0]].add(new double[]{e[1], e[2]}); ll[(int) e[1]].add(new double[]{e[0], e[2]}); }
        for (int r = 0; r < rounds; r++) {
            double moved = 0;
            for (int k = 0; k < n; k++) {
                int s = r % 2 == 0 ? k : n - 1 - k;
                double a = want[s] * weight[s], b = weight[s];
                for (double[] e : nb[s]) { a += y[(int) e[0]] * e[1]; b += e[1]; }
                for (double[] e : ds[s]) { a += h[(int) e[0]] * e[1]; b += e[1]; }
                double v = y[s] + 1.5 * (a / b - y[s]);
                moved = Math.max(moved, Math.abs(v - y[s]));
                y[s] = v;
            }
            if (!sitesFixed) for (int i = 0; i < m; i++) {
                double a = lm[i] * lw[i], b = lw[i];
                for (double[] e : dl[i]) { a += y[(int) e[0]] * e[1]; b += e[1]; }
                for (double[] e : ll[i]) { a += h[(int) e[0]] * e[1]; b += e[1]; }
                h[i] = a / b;
            }
            if (moved < 0.003) break;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<double[]>[] lists(int n) {
        List<double[]>[] l = new List[n];
        for (int i = 0; i < n; i++) l[i] = new ArrayList<>(4);
        return l;
    }

    /**
     * Limits the slope: half way between the highest profile below and the lowest one above. Gentle first (a step every
     * second block); where the hillside is steeper than that the street may climb a block per block.
     */
    private void limit(double[] y, boolean gentle) {
        int e = net.links.length;
        double[] max = new double[e];
        for (int i = 0; i < e; i++) max[i] = gentle ? Math.max(0.5, Math.min(1, Math.abs(y[net.links[i][0]] - y[net.links[i][1]]))) : 1;
        double[] lo = y.clone(), hi = y.clone();
        for (int r = 0; r < 400; r++) {
            boolean changed = false;
            for (int k = 0; k < e; k++) {
                int i = r % 2 == 0 ? k : e - 1 - k, a = net.links[i][0], b = net.links[i][1];
                if (lo[a] > lo[b] + max[i]) { lo[a] = lo[b] + max[i]; changed = true; }
                if (lo[b] > lo[a] + max[i]) { lo[b] = lo[a] + max[i]; changed = true; }
                if (hi[a] < hi[b] - max[i]) { hi[a] = hi[b] - max[i]; changed = true; }
                if (hi[b] < hi[a] - max[i]) { hi[b] = hi[a] - max[i]; changed = true; }
            }
            if (!changed) break;
        }
        for (int i = 0; i < y.length; i++) y[i] = (lo[i] + hi[i]) / 2;
    }
}
