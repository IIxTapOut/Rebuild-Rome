package io.github.iixtapout.rebuildrome.settlement.plan;

import io.github.iixtapout.rebuildrome.terrain.HeightGrid;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the bare steps that earthworks leave around squares, streets and houses – where the ground is cut into the
 * slope the rock shows – so that they can be clad as terrace walls. Pure geometry; the blocks are up to the builder.
 */
public final class TerraceRules {
    /** From two blocks on a step is a wall; higher than this it is a cliff and stays one. */
    static final int MIN_STEP = 2, MAX_STEP = 14;
    /** How far from a square, street or house walls are built. */
    static final int REACH = 4;

    private TerraceRules() {}

    /** A column whose side is bare from {@code fromY} up to its top block {@code topY}; {@code keepTop} = a street runs on it. */
    public record Face(int x, int z, int fromY, int topY, boolean keepTop) {}

    /** @param plan streets, square and plots; {@code built} = the plots that really stand (others are still open country) */
    public static List<Face> faces(HeightGrid ground, SettlementPlan plan, List<SettlementPlan.Plot> built) {
        int w = ground.width(), d = ground.depth();
        boolean[] house = new boolean[w * d], near = new boolean[w * d];
        for (SettlementPlan.Plot p : built) {
            mark(house, w, d, p.footprint());
            mark(near, w, d, p.footprint().expand(REACH));
        }
        mark(near, w, d, plan.plaza().expand(REACH));
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++)
                if (plan.isRoad(x, z)) mark(near, w, d, new Rect(x - REACH, z - REACH, x + REACH, z + REACH));
        List<Face> out = new ArrayList<>();
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                if (!near[z * w + x] || house[z * w + x] || plan.plaza().contains(x, z)) continue;
                int top = ground.get(x, z), lowest = top;
                for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    if (ground.contains(x + n[0], z + n[1])) lowest = Math.min(lowest, ground.get(x + n[0], z + n[1]));
                if (top - lowest >= MIN_STEP && top - lowest <= MAX_STEP) out.add(new Face(x, z, lowest + 1, top, plan.isRoad(x, z)));
            }
        return out;
    }

    private static void mark(boolean[] mask, int w, int d, Rect r) {
        for (int z = Math.max(0, r.minZ()); z <= Math.min(d - 1, r.maxZ()); z++)
            for (int x = Math.max(0, r.minX()); x <= Math.min(w - 1, r.maxX()); x++) mask[z * w + x] = true;
    }
}
