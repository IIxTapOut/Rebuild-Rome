package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * What stands before the walls: farms, circus, quarries, harbour. Every building gets a winding path to the nearest gate
 * that keeps to gentle ground; the place is chosen by the way there, the lie of the land and what the building needs.
 */
final class Outskirts {
    private final CityMap map;
    private final boolean[] taken;
    private final float[] way;
    private final int[] from;
    /** Columns ways may start from: the roads outside the gates and the paths laid so far. */
    private final List<Integer> start = new ArrayList<>();
    final List<Lot> lots = new ArrayList<>();
    /** The roads out of the gates and the ground where they go on: nothing is built there. */
    private final List<Rect> clear = new ArrayList<>();
    /** So many blocks beyond the end of a main street stay free for the overland road. */
    private static final int ONWARD = 26;
    /** Paths from the entrance to the road they join. */
    final List<List<int[]>> paths = new ArrayList<>();

    /** @param taken columns nothing may touch (city, wall, streets); {@code roads} = the ends of the main streets outside the gates */
    Outskirts(CityMap map, boolean[] taken, List<Rect> roads, int cx, int cz) {
        this.map = map;
        this.taken = taken;
        this.way = new float[map.w * map.d];
        this.from = new int[map.w * map.d];
        Arrays.fill(way, Float.MAX_VALUE);
        for (Rect r : roads) {
            CityPlan.each(r, map.w, map.d, start::add);
            int dx = r.centerX() < cx - 3 ? -1 : r.centerX() > cx + 3 ? 1 : 0, dz = r.centerZ() < cz - 3 ? -1 : r.centerZ() > cz + 3 ? 1 : 0;
            clear.add(new Rect(Math.min(r.minX(), r.minX() + dx * ONWARD) - 2, Math.min(r.minZ(), r.minZ() + dz * ONWARD) - 2,
                    Math.max(r.maxX(), r.maxX() + dx * ONWARD) + 2, Math.max(r.maxZ(), r.maxZ() + dz * ONWARD) + 2));
        }
        spread(start);
    }

    /** Walking effort from the gates to every column. */
    private void spread(List<Integer> start) {
        PriorityQueue<long[]> q = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (int i : start) { way[i] = 0; from[i] = -1; q.add(new long[]{0, i}); }
        int w = map.w;
        while (!q.isEmpty()) {
            long[] e = q.poll();
            int i = (int) e[1], x = i % w, z = i / w;
            if (e[0] > (long) (way[i] * 1000) + 1) continue;
            for (int k = 0; k < 4; k++) {
                int nx = x + Lot.DX[k], nz = z + Lot.DZ[k];
                if (nx < 3 || nz < 3 || nx >= w - 3 || nz >= map.d - 3) continue;
                int j = nz * w + nx;
                if (taken[j] || map.water[j] || map.fixed[j]) continue;
                float up = Math.abs(map.smooth[j] - map.smooth[i]);
                if (up > 0.95f) continue;
                float c = way[i] + 1 + 7 * up + (near(nx, nz) ? 3 : 0);
                if (c < way[j] - 1e-3f) { way[j] = c; from[j] = i; q.add(new long[]{(long) (c * 1000), j}); }
            }
        }
    }

    /** Keep a few columns off walls and houses: paths are three wide. */
    private boolean near(int x, int z) {
        for (int k = 0; k < 4; k++) {
            int nx = x + Lot.DX[k] * 2, nz = z + Lot.DZ[k] * 2;
            if (map.in(nx, nz) && (taken[nz * map.w + nx] || map.water[nz * map.w + nx])) return true;
        }
        return false;
    }

    /** Places the building where it suits best; false if there is no place for it. */
    boolean place(CityWish wish) {
        List<double[]> best = new ArrayList<>();                        // {cost, x, z, side}, cheapest first
        for (int side = 0; side < 4; side++) {
            int turns = wish.turns(side);
            Rect size = wish.footprint(0, 0, turns);
            int[] door = wish.doorCell(turns);
            for (int z = 6; z + size.maxZ() < map.d - 6; z += 4)
                for (int x = 6; x + size.maxX() < map.w - 6; x += 4) {
                    int fx = x + door[0] + Lot.DX[side] * 3, fz = z + door[1] + Lot.DZ[side] * 3;
                    if (!map.in(fx, fz)) continue;
                    double cost = cost(wish, wish.footprint(x, z, turns), side, fz * map.w + fx, best.size() < 12 ? Double.MAX_VALUE : best.getLast()[0]);
                    if (Double.isNaN(cost)) continue;
                    int at = 0;
                    while (at < best.size() && best.get(at)[0] <= cost) at++;
                    best.add(at, new double[]{cost, x, z, side});
                    if (best.size() > 12) best.removeLast();
                }
        }
        for (double[] b : best) if (take(wish, (int) b[1], (int) b[2], (int) b[3])) return true;
        return false;
    }

    /** What a place costs: earthworks, a way that is too long or too short, missing slope or water; NaN = impossible or dearer than {@code limit}. */
    private double cost(CityWish wish, Rect r, int side, int front, double limit) {
        float w = way[front];
        if (w > 500) return Double.NaN;
        double cost = Math.abs(w - wish.near()) * (w < wish.near() ? 0.05 : 0.22);
        if (cost >= limit || map.blocked(r.expand(2)) > 0 || busy(r.expand(3))) return Double.NaN;
        double h = map.mean(r);
        double[] e = map.earthwork(r, h);
        double worst = Math.max(e[1], e[2]), step = Math.abs(map.smooth[front] - h);
        if (worst > BlockPacker.MAX_EARTH + 1 || step > 5) return Double.NaN;
        cost += e[0] * 9 + Math.max(0, worst - 3) * 3 + step * 2;
        if (wish.site() == CityWish.Site.SLOPE) cost += Math.max(0, 6 - (map.mean(behind(r, side, 12)) - h)) * 4;
        if (wish.site() == CityWish.Site.SHORE) {
            double wet = wet(behind(r, side, 7));
            if (wet < 0.4) return Double.NaN;
            cost += (1 - wet) * 20;
        }
        return cost < limit ? cost : Double.NaN;
    }

    /** Claims the place if the path to its entrance does not have to run through the building itself. */
    private boolean take(CityWish wish, int x0, int z0, int side) {
        Lot lot = Lot.of(wish, wish.footprint(x0, z0, wish.turns(side)), side, wish.tier());
        List<Integer> claimed = new ArrayList<>();
        CityPlan.each(lot.rect().expand(2), map.w, map.d, i -> { if (!taken[i]) { taken[i] = true; claimed.add(i); } });
        int x = lot.doorX(), z = lot.doorZ();
        List<int[]> path = new ArrayList<>();
        for (int k = 1; k <= 3; k++) {                                   // three wide: its first row lies right before the door
            x += Lot.DX[side];
            z += Lot.DZ[side];
            if (k > 1) path.add(new int[]{x, z});
        }
        Arrays.fill(way, Float.MAX_VALUE);
        spread(start);
        if (way[z * map.w + x] > 520) {
            for (int i : claimed) taken[i] = false;
            Arrays.fill(way, Float.MAX_VALUE);
            spread(start);
            return false;
        }
        for (int i = from[z * map.w + x]; i >= 0; i = from[i]) path.add(new int[]{i % map.w, i / map.w});
        lots.add(lot);
        paths.add(path);
        for (int k = 1; k < path.size(); k++) start.add(path.get(k)[1] * map.w + path.get(k)[0]);      // the next one may join this path
        Arrays.fill(way, Float.MAX_VALUE);
        spread(start);
        return true;
    }

    private boolean busy(Rect r) {
        for (Rect c : clear) if (c.intersects(r)) return true;
        for (int z = r.minZ(); z <= r.maxZ(); z++)
            for (int x = r.minX(); x <= r.maxX(); x++) if (taken[z * map.w + x]) return true;
        for (var p : paths) for (int[] c : p) if (r.contains(c[0], c[1])) return true;
        return false;
    }

    /** The strip of land behind the building, away from its entrance. */
    private static Rect behind(Rect r, int side, int n) {
        return switch (side) {
            case 0 -> new Rect(r.minX(), r.maxZ() + 1, r.maxX(), r.maxZ() + n);
            case 1 -> new Rect(r.minX() - n, r.minZ(), r.minX() - 1, r.maxZ());
            case 2 -> new Rect(r.minX(), r.minZ() - n, r.maxX(), r.minZ() - 1);
            default -> new Rect(r.maxX() + 1, r.minZ(), r.maxX() + n, r.maxZ());
        };
    }

    private double wet(Rect r) {
        int n = 0;
        for (int z = Math.max(0, r.minZ()); z <= Math.min(map.d - 1, r.maxZ()); z++)
            for (int x = Math.max(0, r.minX()); x <= Math.min(map.w - 1, r.maxX()); x++) if (map.wet(x, z)) n++;
        return n / (double) (r.sizeX() * r.sizeZ());
    }
}
