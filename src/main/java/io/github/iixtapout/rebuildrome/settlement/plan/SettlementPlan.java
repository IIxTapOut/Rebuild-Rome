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

    /** Plots that exist at a given settlement tier, in build order. */
    public List<Plot> plotsForTier(int tier) {
        return plots.stream().filter(p -> p.spec().minTier() <= tier).toList();
    }
}
