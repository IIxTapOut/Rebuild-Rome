package io.github.iixtapout.rebuildrome.settlement.plan;

import java.util.List;

/**
 * Masterplan of a settlement (ADR-0004), in grid coordinates of the sampled area.
 * Stored once at founding; growth only fills/upgrades the reserved plots.
 */
public record SettlementPlan(int width, int depth, int centerX, int centerZ, Rect plaza, boolean[] roads, List<Plot> plots) {

    /** @param rotationQuarterTurns clockwise quarter turns (0..3) applied to the blueprint */
    public record Plot(int index, Rect footprint, PlotSpec spec, int rotationQuarterTurns, boolean landmark) {}

    public boolean isRoad(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < depth && roads[z * width + x];
    }

    /** Cumulative share of the (non-landmark) plots, nearest to the centre first, built by tiers 1–5: growth goes outwards. */
    static final double[] SHARE = {0.35, 0.50, 0.65, 0.82, 1.0};

    /**
     * Ring tier per plot index: plots sorted by distance to the centre, the nearest 35 % from tier 1, the next 15 % from
     * tier 2 … so every tier adds a ring of new plots. Landmarks always tier 1.
     */
    public int[] ringTiers() {
        int[] ring = new int[plots.size()];
        java.util.Arrays.fill(ring, 1);
        // buildings and decoration fillers get their rings separately, so every tier adds real houses
        for (boolean decor : new boolean[]{false, true}) {
            java.util.List<Plot> sorted = plots.stream()
                    .filter(p -> !p.landmark() && p.spec().role().equals("decor") == decor)
                    .sorted(java.util.Comparator.comparingDouble(p -> Math.hypot(p.footprint().centerX() - centerX, p.footprint().centerZ() - centerZ)))
                    .toList();
            for (int i = 0; i < sorted.size(); i++) {
                double share = (i + 1.0) / sorted.size();
                int t = 1;
                while (t < SHARE.length && share > SHARE[t - 1] + 1e-9) t++;
                ring[sorted.get(i).index()] = t;
            }
        }
        return ring;
    }

    /** Tier from which a plot exists: its building's own minimum tier and its ring, whichever is later. */
    public static int requiredTier(Plot p, int ringTier) {
        return p.landmark() ? 1 : Math.max(p.spec().minTier(), ringTier);
    }

    /** Plots that exist at a given settlement tier, in build order. */
    public List<Plot> plotsForTier(int tier) {
        int[] ring = ringTiers();
        return plots.stream().filter(p -> requiredTier(p, ring[p.index()]) <= tier).toList();
    }
}
