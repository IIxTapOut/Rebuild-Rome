package io.github.iixtapout.rebuildrome.settlement.plan;

/**
 * A building type the planner may place. Footprint = size of the largest level, so upgrades fit the reserved plot.
 *
 * @param id      blueprint path inside the style (without level digit), e.g. "fundamentals/residence"
 * @param role    residential, craft, military, temple, townhall, ...
 * @param weight  relative frequency
 * @param minTier settlement tier from which this building appears
 */
public record PlotSpec(String id, String role, int weight, int minTier, int sizeX, int sizeZ) {}
