package io.github.iixtapout.rebuildrome.terrain;

/**
 * Plans earthworks so a building sits naturally in the landscape (docs/systeme/terrain.md).
 * Pure function: HeightGrid + Footprint + Params → TerrainPlan. No world access, fully unit-tested.
 *
 * Steps:
 * 1. choose floor height with minimal weighted earthwork (cuts are weighted higher – they are more visible),
 * 2. level the footprint (fill → FOUNDATION / PODIUM, cut → CUT),
 * 3. blend the surroundings back to the original terrain with a smoothstep slope whose width is chosen
 *    so the slope stays walkable (≤ maxSlope blocks per horizontal step).
 */
public final class TerrainFitter {

    public record Params(int maxFill, int minBlend, int maxBlend, int maxSlope, double cutWeight) {
        public static final Params DEFAULT = new Params(3, 2, 12, 1, 1.5);
    }

    private TerrainFitter() {}

    public static TerrainPlan fit(HeightGrid grid, Footprint fp, Params p) {
        return fit(grid, fp, p, chooseFloor(grid, fp, p.cutWeight()), true);
    }

    /**
     * Variant for buildings that already exist (player city, MineColonies builder): the floor height is given and
     * the footprint itself is left untouched – only the surroundings are blended to the building's ground level.
     */
    /** Like {@link #fit} but with a given floor height (e.g. to align a temple with the plaza). */
    public static TerrainPlan fitWithFloor(HeightGrid grid, Footprint fp, int floorY, Params p) {
        return fit(grid, fp, p, floorY, true);
    }

    public static TerrainPlan fitAroundExisting(HeightGrid grid, Footprint fp, int floorY, Params p) {
        return fit(grid, fp, p, floorY, false);
    }

    private static TerrainPlan fit(HeightGrid grid, Footprint fp, Params p, int floorY, boolean shapeFootprint) {

        // Largest height difference at the footprint border decides how wide the slope must be.
        int maxEdgeDiff = 0;
        for (int z = fp.minZ(); z <= fp.maxZ(); z++) {
            for (int x = fp.minX(); x <= fp.maxX(); x++) {
                if (x == fp.minX() || x == fp.maxX() || z == fp.minZ() || z == fp.maxZ()) {
                    maxEdgeDiff = Math.max(maxEdgeDiff, Math.abs(grid.get(x, z) - floorY));
                }
            }
        }
        if (!shapeFootprint) {
            // Existing building: the footprint holds the building itself, so measure the ring just outside instead.
            maxEdgeDiff = 0;
            for (int z = fp.minZ() - 1; z <= fp.maxZ() + 1; z++)
                for (int x = fp.minX() - 1; x <= fp.maxX() + 1; x++)
                    if (!fp.contains(x, z) && grid.contains(x, z))
                        maxEdgeDiff = Math.max(maxEdgeDiff, Math.abs(grid.get(x, z) - floorY));
        }
        // Smoothstep has a max derivative of 1.5/w, so w ≥ 1.5·diff/maxSlope keeps the slope walkable.
        int idealBlend = (int) Math.ceil(1.5 * maxEdgeDiff / Math.max(1, p.maxSlope())) + 1;
        int blend = clamp(idealBlend, p.minBlend(), p.maxBlend());
        boolean clamped = idealBlend > p.maxBlend();

        int w = grid.width();
        int[] target = new int[w * grid.depth()];
        TerrainPlan.Kind[] kinds = new TerrainPlan.Kind[w * grid.depth()];

        for (int z = 0; z < grid.depth(); z++) {
            for (int x = 0; x < w; x++) {
                int i = z * w + x;
                int orig = grid.get(x, z);
                if (fp.contains(x, z) && !shapeFootprint) {
                    target[i] = orig;
                    kinds[i] = TerrainPlan.Kind.UNCHANGED;
                    continue;
                }
                if (fp.contains(x, z)) {
                    target[i] = floorY;
                    int fill = floorY - orig;
                    kinds[i] = fill > p.maxFill() ? TerrainPlan.Kind.PODIUM
                            : fill > 0 ? TerrainPlan.Kind.FOUNDATION
                            : fill < 0 ? TerrainPlan.Kind.CUT
                            : TerrainPlan.Kind.LEVEL;
                    continue;
                }
                double d = fp.distanceTo(x, z);
                if (d > blend) {
                    target[i] = orig;
                    kinds[i] = TerrainPlan.Kind.UNCHANGED;
                    continue;
                }
                double s = smoothstep(d / blend);
                int t = (int) Math.round(floorY * (1.0 - s) + orig * s);
                target[i] = t;
                kinds[i] = t == orig ? TerrainPlan.Kind.UNCHANGED : TerrainPlan.Kind.BLEND;
            }
        }
        return new TerrainPlan(grid, target, kinds, floorY, blend, clamped);
    }

    /** Floor height with the minimal cost Σfill + cutWeight·Σcut over the footprint. */
    static int chooseFloor(HeightGrid grid, Footprint fp, double cutWeight) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int z = fp.minZ(); z <= fp.maxZ(); z++)
            for (int x = fp.minX(); x <= fp.maxX(); x++) {
                min = Math.min(min, grid.get(x, z));
                max = Math.max(max, grid.get(x, z));
            }
        int best = min;
        double bestCost = Double.MAX_VALUE;
        for (int y = min; y <= max; y++) {
            double cost = 0;
            for (int z = fp.minZ(); z <= fp.maxZ(); z++)
                for (int x = fp.minX(); x <= fp.maxX(); x++) {
                    int diff = y - grid.get(x, z);
                    cost += diff >= 0 ? diff : -diff * cutWeight;
                }
            if (cost < bestCost) {
                bestCost = cost;
                best = y;
            }
        }
        return best;
    }

    /** Height span inside the footprint; used by the site scorer to reject unsuitable building sites. */
    public static int heightSpan(HeightGrid grid, Footprint fp) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int z = fp.minZ(); z <= fp.maxZ(); z++)
            for (int x = fp.minX(); x <= fp.maxX(); x++) {
                min = Math.min(min, grid.get(x, z));
                max = Math.max(max, grid.get(x, z));
            }
        return max - min;
    }

    private static double smoothstep(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
