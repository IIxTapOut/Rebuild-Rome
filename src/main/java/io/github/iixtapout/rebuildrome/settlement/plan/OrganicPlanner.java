package io.github.iixtapout.rebuildrome.settlement.plan;

import io.github.iixtapout.rebuildrome.terrain.Footprint;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainFitter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Masterplan for barbarian villages (Gauls, Germanic tribes): a small village green in the middle, four straight main
 * paths (N/E/S/W, so gates and guards work like in grid towns), and houses scattered in rings around the green, each
 * turned so its door faces the centre and linked to it by a footpath. Pure logic, unit-tested.
 */
public final class OrganicPlanner {

    /** @param margin free space around every plot (scattered Germanic farmsteads use more) */
    public record Params(int radius, int greenRadius, int margin, int maxSiteSpan) {
        public static final Params GALLIC = new Params(56, 7, 2, 7);
        public static final Params GERMANIC = new Params(58, 6, 3, 8);
    }

    /** Homes placed before anything else, so a village of large compounds is still a village. */
    private static final int FIRST_HOMES = 5;

    private OrganicPlanner() {}

    public static SettlementPlan plan(HeightGrid grid, int cx, int cz, List<PlotSpec> landmarks, List<PlotSpec> buildings,
                                      List<PlotSpec> fillers, Params p, long seed, boolean[] unusable) {
        int w = grid.width(), d = grid.depth();
        boolean[] road = new boolean[w * d];
        boolean[] blocked = unusable != null ? unusable.clone() : new boolean[w * d];
        Random rnd = new Random(seed);
        Rect green = new Rect(cx - p.greenRadius(), cz - p.greenRadius(), cx + p.greenRadius(), cz + p.greenRadius());
        mark(blocked, w, d, green, 0);
        // four main paths (3 wide) from the green to the edge
        for (int i = p.greenRadius(); i <= p.radius(); i++) {
            for (int k = -1; k <= 1; k++) {
                setRoad(road, blocked, w, d, cx + k, cz - i, unusable);
                setRoad(road, blocked, w, d, cx + k, cz + i, unusable);
                setRoad(road, blocked, w, d, cx - i, cz + k, unusable);
                setRoad(road, blocked, w, d, cx + i, cz + k, unusable);
            }
        }
        MainStreets.extend(road, blocked, grid, w, d, cx, cz, p.radius(), 1, unusable);     // through the gates and out
        List<SettlementPlan.Plot> plots = new ArrayList<>();
        // landmarks as close to the green as possible
        for (PlotSpec spec : landmarks) {
            SettlementPlan.Plot plot = place(grid, blocked, w, d, cx, cz, spec, p, plots.size(), true, rnd,
                    p.greenRadius() + 2, (int) (p.radius() * 0.6));
            if (plot == null) plot = anywhere(grid, blocked, w, d, cx, cz, spec, p, plots.size());   // the great monuments
            if (plot == null && spec.role().equals("townhall")) plot = leastSteep(grid, blocked, w, d, cx, cz, spec, p, plots.size());
            if (plot != null) add(plots, plot, blocked, w, d, p);
        }
        // buildings: rings outwards, weighted random type per attempt. Every type but the commonest home keeps to its
        // share – otherwise the smallest type fills the village once the large plots no longer fit.
        List<PlotSpec> homes = buildings.stream().filter(x -> x.role().equals("residential")).toList();
        PlotSpec home = homes.stream().max(Comparator.comparingInt(PlotSpec::weight)).orElse(null);
        int total = buildings.stream().mapToInt(x -> Math.max(1, x.weight())).sum(), failures = 0, built = 0;
        Map<PlotSpec, Integer> counts = new HashMap<>();
        while (failures < 300 && !buildings.isEmpty()) {
            PlotSpec spec = weighted(!homes.isEmpty() && built < FIRST_HOMES && failures < 40 ? homes : buildings, rnd);
            boolean full = spec != home && counts.getOrDefault(spec, 0) >= share(spec, total, built);
            SettlementPlan.Plot plot = full ? null : place(grid, blocked, w, d, cx, cz, spec, p, plots.size(), false, rnd,
                    p.greenRadius() + 3, p.radius() - 2);
            if (plot == null) {
                failures++;
                continue;
            }
            add(plots, plot, blocked, w, d, p);
            counts.merge(spec, 1, Integer::sum);
            built++;
        }
        // the rings are coarse: look at every remaining spot once for further homes
        if (home != null) built += fillWithHomes(grid, blocked, w, d, cx, cz, home, p, plots);
        // footpaths (2 wide) from each door to the nearest main path or the green
        for (SettlementPlan.Plot plot : plots) footpath(road, blocked, plots, w, d, cx, cz, plot, p, unusable);
        // fillers in the gaps
        if (!fillers.isEmpty()) {
            int fails = 0, most = Math.max(2, built / 4);
            while (fails < 200) {
                PlotSpec spec = fillers.get(rnd.nextInt(fillers.size()));
                SettlementPlan.Plot plot = counts.getOrDefault(spec, 0) >= most ? null : place(grid, blocked, w, d, cx, cz, spec, p, plots.size(), false, rnd,
                        p.greenRadius() + 2, p.radius() - 2);
                if (plot == null) {
                    fails++;
                    continue;
                }
                add(plots, plot, blocked, w, d, p);
                counts.merge(spec, 1, Integer::sum);
            }
        }
        return new SettlementPlan(w, d, cx, cz, green, road, List.copyOf(plots));
    }

    /** How many plots of a type a village with {@code built} buildings may have: at least one, then a little above its weight. */
    static int share(PlotSpec spec, int totalWeight, int built) {
        return Math.max(1, (int) (1.4 * Math.max(1, spec.weight()) / totalWeight * (built + 4)));
    }

    /** Every spot of the village as offset from the centre, nearest first. */
    private static List<int[]> spots(Params p) {
        List<int[]> spots = new ArrayList<>();
        for (int z = -p.radius(); z <= p.radius(); z++)
            for (int x = -p.radius(); x <= p.radius(); x++)
                if (x * x + z * z <= p.radius() * p.radius()) spots.add(new int[]{x, z});
        spots.sort(Comparator.comparingInt(s -> s[0] * s[0] + s[1] * s[1]));
        return spots;
    }

    private static SettlementPlan.Plot anywhere(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, PlotSpec landmark, Params p,
                                                int index) {
        for (int[] s : spots(p)) {
            SettlementPlan.Plot plot = at(grid, blocked, w, d, cx, cz, landmark, p, index, true, cx + s[0], cz + s[1], 0);
            if (plot != null) return plot;
        }
        return null;
    }

    /** Steepest ground the hall of the chief is put on, on a podium: a village without him has no head, and no visitor finds him. */
    static final int HALL_SPAN = 14;

    /** For the hall, where nothing is even enough for it: the least steep place there is, or null. */
    private static SettlementPlan.Plot leastSteep(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, PlotSpec hall, Params p, int index) {
        Params steep = new Params(p.radius(), p.greenRadius(), p.margin(), HALL_SPAN - 3);
        SettlementPlan.Plot best = null;
        double least = Double.MAX_VALUE;
        for (int[] s : spots(p)) {
            if ((s[0] & 1) != 0 || (s[1] & 1) != 0) continue;
            SettlementPlan.Plot plot = at(grid, blocked, w, d, cx, cz, hall, steep, index, true, cx + s[0], cz + s[1], 0);
            if (plot == null) continue;
            double cost = span(grid, plot.footprint()) + Math.hypot(s[0], s[1]) / 12;
            if (cost < least) { least = cost; best = plot; }
        }
        return best;
    }

    static int span(HeightGrid grid, Rect r) { return TerrainFitter.heightSpan(grid, new Footprint(r.minX(), r.minZ(), r.maxX(), r.maxZ())); }

    private static int fillWithHomes(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, PlotSpec home, Params p,
                                     List<SettlementPlan.Plot> plots) {
        int n = 0;
        for (int[] s : spots(p)) {
            SettlementPlan.Plot plot = at(grid, blocked, w, d, cx, cz, home, p, plots.size(), false, cx + s[0], cz + s[1], 0);
            if (plot == null) continue;
            add(plots, plot, blocked, w, d, p);
            n++;
        }
        return n;
    }

    private static void add(List<SettlementPlan.Plot> plots, SettlementPlan.Plot plot, boolean[] blocked, int w, int d, Params p) {
        plots.add(plot);
        mark(blocked, w, d, plot.footprint(), margin(plot.footprint(), p));
    }

    /** Side of a rectangle that faces the point (0 north, 1 east, 2 south, 3 west). */
    static int sideTowards(Rect r, int x, int z) {
        int dx = x - r.centerX(), dz = z - r.centerZ();
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? 1 : 3;
        return dz > 0 ? 2 : 0;
    }

    static SettlementPlan.Plot place(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, PlotSpec spec,
                                     Params p, int index, boolean landmark, Random rnd, int rMin, int rMax) {
        for (int r = rMin; r <= rMax; r += 2) {
            int tries = 10 + r / 2;
            double a0 = rnd.nextDouble() * Math.PI * 2;
            for (int t = 0; t < tries; t++) {
                double a = a0 + t * (Math.PI * 2 / tries);
                int px = cx + (int) Math.round(Math.cos(a) * r), pz = cz + (int) Math.round(Math.sin(a) * r);
                SettlementPlan.Plot plot = at(grid, blocked, w, d, cx, cz, spec, p, index, landmark, px, pz,
                        spec.entranceSide() < 0 ? rnd.nextInt(4) : 0);
                if (plot != null) return plot;
            }
        }
        return null;
    }

    /** The plot centred on (px, pz) with its door towards the centre, or null if it does not fit there. */
    private static SettlementPlan.Plot at(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, PlotSpec spec, Params p,
                                          int index, boolean landmark, int px, int pz, int turnsIfUnknown) {
        int wantSide = Math.abs(cx - px) > Math.abs(cz - pz) ? (cx > px ? 1 : 3) : (cz > pz ? 2 : 0);
        int turns = spec.entranceSide() < 0 ? turnsIfUnknown : Math.floorMod(wantSide - spec.entranceSide(), 4);
        int sx = turns % 2 == 1 ? spec.sizeZ() : spec.sizeX(), sz = turns % 2 == 1 ? spec.sizeX() : spec.sizeZ();
        Rect rect = Rect.ofSize(px - sx / 2, pz - sz / 2, sx, sz);
        return fits(grid, blocked, w, d, cx, cz, rect, p, landmark) ? new SettlementPlan.Plot(index, rect, spec, turns, landmark) : null;
    }

    /** Large compounds bring their own yard, so scattered villages do not need the wide gap around them. */
    private static int margin(Rect plot, Params p) {
        return plot.sizeX() * plot.sizeZ() >= 280 ? Math.min(2, p.margin()) : p.margin();
    }

    private static boolean fits(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, Rect rect, Params p, boolean landmark) {
        Rect m = rect.expand(margin(rect, p));
        if (m.minX() < 0 || m.minZ() < 0 || m.maxX() >= w || m.maxZ() >= d) return false;
        int lim = p.radius();
        for (int[] c : new int[][]{{rect.minX(), rect.minZ()}, {rect.maxX(), rect.minZ()}, {rect.minX(), rect.maxZ()}, {rect.maxX(), rect.maxZ()}})
            if (Math.hypot(c[0] - cx, c[1] - cz) > lim) return false;
        for (int z = m.minZ(); z <= m.maxZ(); z++)
            for (int x = m.minX(); x <= m.maxX(); x++)
                if (blocked[z * w + x]) return false;
        return span(grid, rect) <= p.maxSiteSpan() + (landmark ? 3 : 0);
    }

    private static void footpath(boolean[] road, boolean[] blocked, List<SettlementPlan.Plot> plots, int w, int d, int cx, int cz,
                                 SettlementPlan.Plot plot, Params p, boolean[] unusable) {
        if (plot.spec().role().equals("decor")) return;
        Rect r = plot.footprint();
        int side = plot.spec().entranceSide() < 0 ? sideTowards(r, cx, cz) : Math.floorMod(plot.spec().entranceSide() + plot.rotationQuarterTurns(), 4);
        int sx = r.centerX(), sz = r.centerZ();
        switch (side) {
            case 0 -> sz = r.minZ() - 1;
            case 1 -> sx = r.maxX() + 1;
            case 2 -> sz = r.maxZ() + 1;
            default -> sx = r.minX() - 1;
        }
        // walk towards the centre until a path or the green is reached
        double x = sx, z = sz;
        double len = Math.hypot(cx - sx, cz - sz);
        if (len < 1) return;
        double dx = (cx - sx) / len, dz = (cz - sz) / len;
        for (int i = 0; i < len + 2; i++) {
            int ix = (int) Math.round(x), iz = (int) Math.round(z);
            if (ix < 0 || iz < 0 || ix >= w || iz >= d) return;
            if (road[iz * w + ix] && i > 0) return;
            if (Math.hypot(ix - cx, iz - cz) <= p.greenRadius()) return;
            if (inAnyPlot(plots, ix, iz)) return;
            for (int[] o : new int[][]{{0, 0}, {1, 0}, {0, 1}}) {
                int ox = ix + o[0], oz = iz + o[1];
                if (ox < w && oz < d && !inAnyPlot(plots, ox, oz) && (unusable == null || !unusable[oz * w + ox])) road[oz * w + ox] = true;
            }
            x += dx;
            z += dz;
        }
    }

    private static boolean inAnyPlot(List<SettlementPlan.Plot> plots, int x, int z) {
        for (SettlementPlan.Plot p : plots) if (p.footprint().contains(x, z)) return true;
        return false;
    }

    private static void setRoad(boolean[] road, boolean[] blocked, int w, int d, int x, int z, boolean[] unusable) {
        if (x < 0 || z < 0 || x >= w || z >= d) return;
        if (unusable != null && unusable[z * w + x]) return;
        road[z * w + x] = true;
        blocked[z * w + x] = true;
    }

    private static void mark(boolean[] blocked, int w, int d, Rect r, int margin) {
        Rect m = r.expand(margin);
        for (int z = Math.max(0, m.minZ()); z <= Math.min(d - 1, m.maxZ()); z++)
            for (int x = Math.max(0, m.minX()); x <= Math.min(w - 1, m.maxX()); x++) blocked[z * w + x] = true;
    }

    private static PlotSpec weighted(List<PlotSpec> specs, Random rnd) {
        int total = specs.stream().mapToInt(s -> Math.max(1, s.weight())).sum();
        int r = rnd.nextInt(total);
        for (PlotSpec s : specs) {
            r -= Math.max(1, s.weight());
            if (r < 0) return s;
        }
        return specs.get(0);
    }
}
