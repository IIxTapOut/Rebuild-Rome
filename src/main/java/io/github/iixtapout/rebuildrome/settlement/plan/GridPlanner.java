package io.github.iixtapout.rebuildrome.settlement.plan;

import io.github.iixtapout.rebuildrome.terrain.Footprint;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainFitter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

        List<SettlementPlan.Plot> plots = new ArrayList<>();

        // Landmarks: as close to the plaza as possible.
        List<int[]> nearPlaza = candidates(w, d, road, plaza, cx, cz, p, true);
        for (PlotSpec spec : landmarks) {
            SettlementPlan.Plot plot = tryPlace(grid, blocked, w, d, cx, cz, road, plaza, spec, nearPlaza, p, plots.size(), true, rnd);
            if (plot != null) {
                plots.add(plot);
                mark(blocked, w, d, plot.footprint().expand(p.plotMargin()));
            }
        }

        // Normal buildings: along streets, from the centre outwards.
        List<int[]> cands = candidates(w, d, road, plaza, cx, cz, p, false);
        int failures = 0;
        for (int[] c : cands) {
            if (blocked[c[1] * w + c[0]]) continue;
            SettlementPlan.Plot plot = null;
            // try every building type, in weighted random order, until one fits this spot
            for (PlotSpec spec : weightedOrder(buildings, rnd)) {
                plot = tryPlace(grid, blocked, w, d, cx, cz, road, plaza, spec, List.<int[]>of(c), p, plots.size(), false, rnd);
                if (plot != null) break;
            }
            if (plot != null) {
                plots.add(plot);
                mark(blocked, w, d, plot.footprint().expand(p.plotMargin()));
            } else if (++failures > 20000) {
                break;
            }
        }

        // Fillers: gardens, wells, trees in the remaining gaps (largest first).
        if (!fillers.isEmpty()) {
            List<PlotSpec> bySize = new ArrayList<>(fillers);
            bySize.sort(Comparator.comparingInt((PlotSpec s) -> s.sizeX() * s.sizeZ()).reversed());
            List<int[]> free = new ArrayList<>();
            for (int z = 0; z < d; z += 2)
                for (int x = 0; x < w; x += 2)
                    if (!blocked[z * w + x] && dist(x, z, cx, cz) < p.radius() - 2) free.add(new int[]{x, z});
            free.sort(Comparator.comparingDouble(c -> dist(c[0], c[1], cx, cz)));
            for (int[] c : free) {
                if (blocked[c[1] * w + c[0]]) continue;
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

    private static SettlementPlan.Plot tryPlace(HeightGrid grid, boolean[] blocked, int w, int d, int cx, int cz,
                                                boolean[] road, Rect plaza, PlotSpec spec, List<int[]> anchors, Params p,
                                                int index, boolean landmark, Random rnd) {
        int firstRot = rnd.nextInt(2);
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
                        // random half turns add variety without changing the footprint
                        int turns = rot + (rnd.nextBoolean() ? 2 : 0);
                        return new SettlementPlan.Plot(index, rect, spec, turns, landmark);
                    }
                }
            }
        }
        return null;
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
