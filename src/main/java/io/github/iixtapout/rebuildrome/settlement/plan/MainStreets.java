package io.github.iixtapout.rebuildrome.settlement.plan;

import java.util.ArrayList;
import java.util.List;

/**
 * The (up to four) main streets of a settlement: from the plaza straight north, east, south and west, through the gate
 * in the ring wall and on to the edge of the plan, where the overland roads join. Pure (unit-tested).
 */
public final class MainStreets {
    private MainStreets() {}

    /** Distance of gates (and of a ring wall) from the centre. */
    public static final int GATE_RADIUS = 58;

    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    /** A point on the axis of a main street; {@code dx, dz} points outwards. */
    public record Exit(int x, int z, int dx, int dz) {}

    /** Steepest natural slope (blocks per block, measured over 6) a gate or street end is built on. */
    static final double STEEP = 0.85;
    /** Where a main street ends inside the ring if the land outside is too steep for a gate. */
    private static final int DEAD_END = GATE_RADIUS - 8;

    /**
     * Prolongs the main streets from {@code radius} through the ring to the edge of the grid. A street ends where it
     * meets water or a steep slope. Directions with a cliff right at the ring get no gate at all (the street stops
     * inside) – but at least two gates are kept, the ones on the gentlest ground.
     */
    static void extend(boolean[] road, boolean[] blocked, io.github.iixtapout.rebuildrome.terrain.HeightGrid grid, int w, int d,
                       int cx, int cz, int radius, int halfWidth, boolean[] unusable) {
        List<int[]> open = new ArrayList<>();
        for (int[] dir : DIRS) {
            boolean reaches = true;                                    // water inside the settlement: no street to prolong
            for (int i = DEAD_END; i <= radius && reaches; i++) reaches = road[(cz + dir[1] * i) * w + cx + dir[0] * i];
            if (reaches) open.add(dir);
        }
        open.sort(java.util.Comparator.comparingDouble(dir -> steepness(grid, cx, cz, dir, GATE_RADIUS - 5, GATE_RADIUS + 4)));
        for (int n = 0; n < open.size(); n++) {
            int[] dir = open.get(n);
            boolean cliff = steepness(grid, cx, cz, dir, GATE_RADIUS - 5, GATE_RADIUS + 4) > STEEP;
            if (cliff && n >= 2) {
                for (int i = DEAD_END + 1; i <= radius; i++) lane(road, blocked, w, d, cx + dir[0] * i, cz + dir[1] * i, dir, halfWidth, false);
                continue;
            }
            for (int i = radius + 1; ; i++) {
                int x = cx + dir[0] * i, z = cz + dir[1] * i;
                if (x < 0 || z < 0 || x >= w || z >= d) break;
                boolean wet = false;
                for (int k = -halfWidth; k <= halfWidth; k++) {
                    int px = x + dir[1] * k, pz = z + dir[0] * k;
                    if (px < 0 || pz < 0 || px >= w || pz >= d || unusable != null && unusable[pz * w + px]) wet = true;
                }
                if (wet || i > GATE_RADIUS + 4 && steepness(grid, cx, cz, dir, i, i) > STEEP) break;
                lane(road, blocked, w, d, x, z, dir, halfWidth, true);
            }
        }
    }

    private static void lane(boolean[] road, boolean[] blocked, int w, int d, int x, int z, int[] dir, int halfWidth, boolean on) {
        for (int k = -halfWidth; k <= halfWidth; k++) {
            int c = (z + dir[0] * k) * w + x + dir[1] * k;
            road[c] = on;
            blocked[c] = on;
        }
    }

    /** Steepest slope along a main street between two distances from the centre. */
    private static double steepness(io.github.iixtapout.rebuildrome.terrain.HeightGrid g, int cx, int cz, int[] dir, int from, int to) {
        double worst = 0;
        for (int i = from; i <= to; i++) {
            int ax = cx + dir[0] * (i - 3), az = cz + dir[1] * (i - 3), bx = cx + dir[0] * (i + 3), bz = cz + dir[1] * (i + 3);
            if (!g.contains(ax, az) || !g.contains(bx, bz)) continue;
            worst = Math.max(worst, Math.abs(g.get(bx, bz) - g.get(ax, az)) / 6.0);
        }
        return worst;
    }

    /** Where each main street reaches {@code maxRadius} (or ends before it), if it is at least {@code minRadius} long. */
    public static List<Exit> exits(boolean[] road, int w, int d, int cx, int cz, int minRadius, int maxRadius) {
        List<Exit> out = new ArrayList<>();
        for (int[] dir : DIRS) {
            int last = -1;
            boolean started = false;
            for (int i = 0; i <= maxRadius; i++) {
                int x = cx + dir[0] * i, z = cz + dir[1] * i;
                if (x < 0 || z < 0 || x >= w || z >= d) break;
                if (road[z * w + x]) { last = i; started = true; }
                else if (started) break;
            }
            if (last >= minRadius) out.add(new Exit(cx + dir[0] * last, cz + dir[1] * last, dir[0], dir[1]));
        }
        return out;
    }

    /** Gates: places where a main street crosses the ring of {@link #GATE_RADIUS}. */
    public static List<Exit> gates(SettlementPlan p) {
        return exits(p.roads(), p.width(), p.depth(), p.centerX(), p.centerZ(), GATE_RADIUS, GATE_RADIUS);
    }
}
