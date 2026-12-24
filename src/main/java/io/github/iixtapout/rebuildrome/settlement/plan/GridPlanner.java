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
 * Hippodamian grid town (Greeks, Romans): central plaza (agora/forum), two main streets crossing at the plaza,
 * parallel side streets, plots lined up along the streets. Round town outline (radius).
 * Pure logic – unit-tested in GridPlannerTest.
 */
public final class GridPlanner {

    public record Params(int radius, int plazaSize, int blockSize, int mainRoadWidth, int sideRoadWidth,
                         int maxSiteSpan, int plotMargin) {
        public static final Params DEFAULT = new Params(60, 25, 38, 3, 2, 7, 1);
    }

    /** So many buildings next to the plaza are of kinds without a minimum tier: the core of the village. */
    private static final int FIRST = 3;
    /** So many kinds with a minimum tier get a site before the homes fill the rest. */
    private static final int LATER = 2;

    private GridPlanner() {}

    public static SettlementPlan plan(HeightGrid grid, int cx, int cz, List<PlotSpec> landmarks, List<PlotSpec> buildings,
                                      Params p, long seed) {
        return plan(grid, cx, cz, landmarks, buildings, List.of(), p, seed);
    }

    /**
     * @param fillers small decorations (gardens, wells, trees) used to fill leftover gaps; they need no street access
     */
    public static SettlementPlan plan(HeightGrid grid, int cx, int cz, List<PlotSpec> landmarks, List<PlotSpec> buildings,
                                      List<PlotSpec> fillers, Params p, long seed) {
        return plan(grid, cx, cz, landmarks, buildings, fillers, p, seed, null);
    }

    /** @param unusable optional mask of cells that must stay free (water, cliffs); may be null */
    public static SettlementPlan plan(HeightGrid grid, int cx, int cz, List<PlotSpec> landmarks, List<PlotSpec> buildings,
                                      List<PlotSpec> fillers, Params p, long seed, boolean[] unusable) {
        int w = grid.width(), d = grid.depth();
        boolean[] road = new boolean[w * d];
        boolean[] blocked = unusable != null ? unusable.clone() : new boolean[w * d]; // road, plaza, plot (incl. margin), water
        Random rnd = new Random(seed);

        int half = p.plazaSize() / 2;
        Rect plaza = new Rect(cx - half, cz - half, cx + half, cz + half);
        mark(blocked, w, d, plaza);

        // Streets
        for (int z = 0; z < d; z++) {
            for (int x = 0; x < w; x++) {
                if (plaza.contains(x, z) || dist(x, z, cx, cz) > p.radius()) continue;
                if (unusable != null && unusable[z * w + x]) continue;
                int dx = x - cx, dz = z - cz;
                boolean main = Math.abs(dx) <= p.mainRoadWidth() / 2 || Math.abs(dz) <= p.mainRoadWidth() / 2;
                boolean side = onSideRoad(dx, half, p) || onSideRoad(dz, half, p);
                if (main || side) {
                    road[z * w + x] = true;
                    blocked[z * w + x] = true;
                }
            }
        }

        MainStreets.extend(road, blocked, grid, w, d, cx, cz, p.radius(), p.mainRoadWidth() / 2, unusable);   // out to the overland roads

        List<SettlementPlan.Plot> plots = new ArrayList<>();

        // Landmarks: as close to the plaza as possible.
        List<int[]> nearPlaza = candidates(w, d, road, plaza, cx, cz, p, true);
        for (PlotSpec spec : landmarks) {
            SettlementPlan.Plot plot = tryPlace(grid, blocked, w, d, cx, cz, road, plaza, spec, nearPlaza, p, plots.size(), true, false, rnd);
            if (plot == null && spec.role().equals("townhall")) plot = leastSteep(grid, blocked, w, d, cx, cz, road, plaza, spec, p, plots.size(), rnd);
            if (plot != null) {
                plots.add(plot);
                mark(blocked, w, d, plot.footprint().expand(p.plotMargin()));
            }
        }

        // Normal buildings: along streets, from the centre outwards. As in the scattered villages every type but the commonest home keeps
        // to its share (otherwise the smallest type fills the town); the first ones are of the kinds a town has from the start.
        List<int[]> cands = candidates(w, d, road, plaza, cx, cz, p, false);
        List<PlotSpec> early = buildings.stream().filter(b -> b.minTier() <= 1).toList();
        PlotSpec home = buildings.stream().filter(b -> b.role().equals("residential")).max(Comparator.comparingInt(PlotSpec::weight)).orElse(null);
        int total = buildings.stream().mapToInt(b -> Math.max(1, b.weight())).sum(), built = 0, failures = 0;
        Map<PlotSpec, Integer> counts = new HashMap<>();
        boolean reserved = false;
        for (int[] c : cands) {
            if (built >= FIRST && !reserved) {                            // sites for what comes later (school, barracks …), before the homes take them
                reserved = true;
                int sites = 0;
                for (PlotSpec spec : weightedOrder(buildings.stream().filter(b -> b.minTier() > 1).toList(), rnd)) {
                    SettlementPlan.Plot plot = sites == LATER ? null : tryPlace(grid, blocked, w, d, cx, cz, road, plaza, spec, cands, p, plots.size(), false, true, rnd);
                    if (plot == null) continue;
                    plots.add(plot);
                    counts.merge(spec, 1, Integer::sum);
                    built++;
                    sites++;
                    mark(blocked, w, d, plot.footprint().expand(p.plotMargin()));
                }
            }
            if (blocked[c[1] * w + c[0]]) continue;
            SettlementPlan.Plot plot = null;
            // try every building type, in weighted random order, until one fits this spot; what the town has enough of only as a second
            // choice, and never more than twice its share
            List<PlotSpec> order = weightedOrder(built < FIRST ? early : buildings, rnd);
            for (int round = 1; round <= 2 && plot == null; round++)
                for (PlotSpec spec : order) {
                    int has = spec == home || home == null ? 0 : counts.getOrDefault(spec, 0), share = OrganicPlanner.share(spec, total, built);
                    if (round == 1 ? has >= share : has < share || has >= 2 * share) continue;
                    plot = tryPlace(grid, blocked, w, d, cx, cz, road, plaza, spec, List.<int[]>of(c), p, plots.size(), false, true, rnd);
                    if (plot != null) break;
                }
            if (plot != null) {
                plots.add(plot);
                counts.merge(plot.spec(), 1, Integer::sum);
                built++;
                mark(blocked, w, d, plot.footprint().expand(p.plotMargin()));
            } else if (++failures > 20000) {
                break;
            }
        }

        // Fillers: gardens, wells, trees in the remaining gaps (largest first).
        if (!fillers.isEmpty()) {
            List<PlotSpec> bySize = new ArrayList<>(fillers);
            List<int[]> free = new ArrayList<>();
            for (int z = 0; z < d; z += 2)
                for (int x = 0; x < w; x += 2)
                    if (!blocked[z * w + x] && dist(x, z, cx, cz) < p.radius() - 2) free.add(new int[]{x, z});
            free.sort(Comparator.comparingDouble(c -> dist(c[0], c[1], cx, cz)));
            for (int[] c : free) {
                if (blocked[c[1] * w + c[0]]) continue;
                java.util.Collections.shuffle(bySize, rnd);                                 // of several of the same size a different one each time
                bySize.sort(Comparator.comparingInt((PlotSpec s) -> s.sizeX() * s.sizeZ()).reversed());
                for (PlotSpec spec : bySize) {
                    SettlementPlan.Plot plot = tryPlaceFiller(grid, blocked, w, d, cx, cz, spec, c, p, plots.size(), rnd);
                    if (plot != null) {
                        plots.add(plot);
                        mark(blocked, w, d, plot.footprint().expand(p.plotMargin()));
                        break;
                    }
                }
            }
        }
        return new SettlementPlan(w, d, cx, cz, plaza, road, List.copyOf(plots));
    }

    private static SettlementPlan.Plot tryPlaceFiller(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz,
                                                      PlotSpec spec, int[] a, Params p, int index, Random rnd) {
        for (int rot = 0; rot < 2; rot++) {
            int sx = rot == 1 ? spec.sizeZ() : spec.sizeX();
            int sz = rot == 1 ? spec.sizeX() : spec.sizeZ();
            Rect rect = Rect.ofSize(a[0], a[1], sx, sz);
            Rect m = rect.expand(p.plotMargin());
            if (m.minX() < 0 || m.minZ() < 0 || m.maxX() >= w || m.maxZ() >= d) continue;
            if (dist(rect.maxX(), rect.maxZ(), cx, cz) > p.radius() - 2 || dist(rect.minX(), rect.maxZ(), cx, cz) > p.radius() - 2
                    || dist(rect.maxX(), rect.minZ(), cx, cz) > p.radius() - 2) continue;
            boolean ok = true;
            for (int z = m.minZ(); z <= m.maxZ() && ok; z++)
                for (int x = m.minX(); x <= m.maxX() && ok; x++)
                    if (blocked[z * w + x]) ok = false;
            if (!ok) continue;
            if (TerrainFitter.heightSpan(grid, new Footprint(rect.minX(), rect.minZ(), rect.maxX(), rect.maxZ())) > p.maxSiteSpan()) continue;
            return new SettlementPlan.Plot(index, rect, spec, rot + (rnd.nextBoolean() ? 2 : 0), false);
        }
        return null;
    }

    /** Side streets run parallel to the main streets, every blockSize blocks counted from the plaza edge. */
    private static boolean onSideRoad(int offset, int plazaHalf, Params p) {
        int a = Math.abs(offset) - plazaHalf;
        if (a <= 0) return false;
        return Math.floorMod(a, p.blockSize()) < p.sideRoadWidth() && a >= p.blockSize();
    }

    /** Free cells right next to a street (or the plaza), sorted by distance to the centre. */
    private static List<int[]> candidates(int w, int d, boolean[] road, Rect plaza, int cx, int cz, Params p, boolean plazaOnly) {
        List<int[]> out = new ArrayList<>();
        int gap = p.plotMargin() + 1;
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                if (road[z * w + x] || plaza.contains(x, z)) continue;
                boolean front = plazaOnly ? near(plaza, x, z, gap) : nearRoad(road, w, d, x, z, gap);
                if (front) out.add(new int[]{x, z});
            }
        out.sort(Comparator.comparingDouble(c -> dist(c[0], c[1], cx, cz)));
        return out;
    }

    /** For the town hall, where nothing at the plaza is even enough for it: the least steep place at any street, or null. */
    private static SettlementPlan.Plot leastSteep(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, boolean[] road, Rect plaza, PlotSpec hall, Params p, int index, Random rnd) {
        Params steep = new Params(p.radius(), p.plazaSize(), p.blockSize(), p.mainRoadWidth(), p.sideRoadWidth(), OrganicPlanner.HALL_SPAN - 3, p.plotMargin());
        SettlementPlan.Plot best = null;
        double least = Double.MAX_VALUE;
        for (int[] c : candidates(w, d, road, plaza, cx, cz, p, false)) {
            SettlementPlan.Plot plot = tryPlace(grid, blocked, w, d, cx, cz, road, plaza, hall, List.<int[]>of(c), steep, index, true, true, rnd);
            if (plot == null) continue;
            double cost = OrganicPlanner.span(grid, plot.footprint()) + dist(plot.footprint().centerX(), plot.footprint().centerZ(), cx, cz) / 12;
            if (cost < least) { least = cost; best = plot; }
        }
        return best;
    }

    private static SettlementPlan.Plot tryPlace(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz,
                                                boolean[] road, Rect plaza, PlotSpec spec, List<int[]> anchors, Params p,
                                                int index, boolean landmark, boolean requireDoorFacing, Random rnd) {
        int firstRot = rnd.nextInt(2);
        SettlementPlan.Plot fallback = null; // first spot that fits but whose door faces away from every street
        for (int[] a : anchors) {
            for (int r = 0; r < 2; r++) {
                int rot = (firstRot + r) % 2;
                int sx = rot == 1 ? spec.sizeZ() : spec.sizeX();
                int sz = rot == 1 ? spec.sizeX() : spec.sizeZ();
                // anchor cell may be any of the four corners → rectangle grows away from the street
                int[][] corners = {{a[0], a[1]}, {a[0] - sx + 1, a[1]}, {a[0], a[1] - sz + 1}, {a[0] - sx + 1, a[1] - sz + 1}};
                for (int[] c : corners) {
                    Rect rect = Rect.ofSize(c[0], c[1], sx, sz);
                    if (fits(grid, blocked, w, d, cx, cz, road, plaza, rect, p, landmark)) {
                        int turns = chooseTurns(spec, rot, rect, road, plaza, w, d, p, rnd);
                        SettlementPlan.Plot plot = new SettlementPlan.Plot(index, rect, spec, turns, landmark);
                        if (spec.entranceSide() < 0 || facesAccess(rect, (spec.entranceSide() + turns) % 4, road, plaza, w, d, p)) {
                            return plot;
                        }
                        if (fallback == null) fallback = plot; // fits, but the door would face away from the street
                    }
                }
            }
        }
        return requireDoorFacing ? null : fallback;
    }

    /**
     * Picks rot or rot+2 (both keep the footprint) so the building's entrance faces a street or the plaza.
     * Without a known entrance a random half turn adds variety.
     */
    static int chooseTurns(PlotSpec spec, int rot, Rect rect, boolean[] road, Rect plaza, int w, int d, Params p, Random rnd) {
        if (spec.entranceSide() < 0) return rot + (rnd.nextBoolean() ? 2 : 0);
        int a = rot, b = rot + 2;
        boolean fa = facesAccess(rect, (spec.entranceSide() + a) % 4, road, plaza, w, d, p);
        boolean fb = facesAccess(rect, (spec.entranceSide() + b) % 4, road, plaza, w, d, p);
        if (fa && !fb) return a;
        if (fb && !fa) return b;
        return rnd.nextBoolean() ? a : b;
    }

    /** True if there is a street or plaza cell in the band just outside the given side of the rectangle. */
    public static boolean facesAccess(Rect r, int side, boolean[] road, Rect plaza, int w, int d, Params p) {
        int gap = p.plotMargin() + 2;
        int x0, x1, z0, z1;
        switch (side) {
            case 0 -> { x0 = r.minX(); x1 = r.maxX(); z0 = r.minZ() - gap; z1 = r.minZ() - 1; }
            case 1 -> { x0 = r.maxX() + 1; x1 = r.maxX() + gap; z0 = r.minZ(); z1 = r.maxZ(); }
            case 2 -> { x0 = r.minX(); x1 = r.maxX(); z0 = r.maxZ() + 1; z1 = r.maxZ() + gap; }
            default -> { x0 = r.minX() - gap; x1 = r.minX() - 1; z0 = r.minZ(); z1 = r.maxZ(); }
        }
        for (int z = z0; z <= z1; z++)
            for (int x = x0; x <= x1; x++) {
                if (plaza.contains(x, z)) return true;
                if (x >= 0 && z >= 0 && x < w && z < d && road[z * w + x]) return true;
            }
        return false;
    }

    private static boolean fits(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz, boolean[] road,
                                Rect plaza, Rect rect, Params p, boolean landmark) {
        Rect withMargin = rect.expand(p.plotMargin());
        if (withMargin.minX() < 0 || withMargin.minZ() < 0 || withMargin.maxX() >= w || withMargin.maxZ() >= d) return false;
        int lim = p.radius() - 2;
        if (dist(rect.minX(), rect.minZ(), cx, cz) > lim || dist(rect.maxX(), rect.minZ(), cx, cz) > lim
                || dist(rect.minX(), rect.maxZ(), cx, cz) > lim || dist(rect.maxX(), rect.maxZ(), cx, cz) > lim) return false;
        for (int z = withMargin.minZ(); z <= withMargin.maxZ(); z++)
            for (int x = withMargin.minX(); x <= withMargin.maxX(); x++)
                if (blocked[z * w + x]) return false;
        // must face a street or the plaza
        Rect front = rect.expand(p.plotMargin() + 1);
        boolean facing = false;
        for (int z = front.minZ(); z <= front.maxZ() && !facing; z++)
            for (int x = front.minX(); x <= front.maxX() && !facing; x++)
                if ((x >= 0 && z >= 0 && x < w && z < d && road[z * w + x]) || plaza.contains(x, z)) facing = true;
        if (!facing) return false;
        int span = TerrainFitter.heightSpan(grid, new Footprint(rect.minX(), rect.minZ(), rect.maxX(), rect.maxZ()));
        return span <= p.maxSiteSpan() + (landmark ? 3 : 0);
    }

    private static boolean nearRoad(boolean[] road, int w, int d, int x, int z, int gap) {
        for (int dz = -gap; dz <= gap; dz++)
            for (int dx = -gap; dx <= gap; dx++) {
                int nx = x + dx, nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < w && nz < d && road[nz * w + nx]) return true;
            }
        return false;
    }

    private static boolean near(Rect r, int x, int z, int gap) {
        return r.expand(gap).contains(x, z) && !r.contains(x, z);
    }

    /** Weighted shuffle: heavier specs tend to come first, every spec appears once. */
    private static List<PlotSpec> weightedOrder(List<PlotSpec> specs, Random rnd) {
        List<PlotSpec> pool = new ArrayList<>(specs), out = new ArrayList<>(specs.size());
        while (!pool.isEmpty()) {
            int total = pool.stream().mapToInt(s -> Math.max(1, s.weight())).sum();
            int roll = rnd.nextInt(total);
            for (int i = 0; i < pool.size(); i++) {
                roll -= Math.max(1, pool.get(i).weight());
                if (roll < 0) { out.add(pool.remove(i)); break; }
            }
        }
        return out;
    }

    private static void mark(boolean[] grid, int w, int d, Rect r) {
        for (int z = Math.max(0, r.minZ()); z <= Math.min(d - 1, r.maxZ()); z++)
            for (int x = Math.max(0, r.minX()); x <= Math.min(w - 1, r.maxX()); x++)
                grid[z * w + x] = true;
    }

    static double dist(int x, int z, int cx, int cz) {
        return Math.sqrt((double) (x - cx) * (x - cx) + (double) (z - cz) * (z - cz));
    }
}
