package io.github.iixtapout.rebuildrome.terrain;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * Blends the landscape around a building that already stands (e.g. finished by a MineColonies builder):
 * the building itself is never touched, only natural ground around it is shaped so it meets the building's
 * ground level with walkable slopes. Columns with player-made surface blocks (roads, other buildings) are protected.
 */
public final class BuildingTerrainPass {
    private BuildingTerrainPass() {}

    public static TerrainFitter.Params params() {
        return new TerrainFitter.Params(RRConfig.TERRAIN_MAX_FILL.get(), RRConfig.TERRAIN_MIN_BLEND.get(),
                RRConfig.TERRAIN_MAX_BLEND.get(), 1, 1.5);
    }

    /**
     * @param min    building bounding box min corner (world)
     * @param max    building bounding box max corner (world)
     * @param floorY world Y of the building's ground level (the layer below the anchor / hut block)
     */
    public static PlacementQueue.Ticket schedule(ServerLevel level, BlockPos min, BlockPos max, int floorY,
                                                 TerrainFitter.Params params) {
        int margin = params.maxBlend() + 1;
        int width = max.getX() - min.getX() + 1 + 2 * margin;
        int depth = max.getZ() - min.getZ() + 1 + 2 * margin;
        BlockPos origin = new BlockPos(min.getX() - margin, Math.max(max.getY(), floorY + 24), min.getZ() - margin);

        HeightGrid grid = TerrainSampler.sample(level, origin, width, depth, floorY - 40);
        Footprint fp = new Footprint(margin, margin, margin + max.getX() - min.getX(), margin + max.getZ() - min.getZ());
        TerrainPlan plan = TerrainFitter.fitAroundExisting(grid, fp, floorY, params);

        RebuildRome.LOGGER.debug("Terrain pass around building {}..{} floor={} blend={}", min, max, floorY, plan.blendWidth());
        return PlacementQueue.submitUrgent(level, naturalOnly(origin, plan));
    }

    /** Terrain job that skips columns whose current surface is not natural ground. */
    private static PlacementQueue.Job naturalOnly(BlockPos origin, TerrainPlan plan) {
        return new PlacementQueue.Job() {
            private int next;
            @Override public boolean step(ServerLevel level, int budget) {
                HeightGrid g = plan.original();
                int total = g.width() * g.depth();
                int columns = Math.max(1, budget / 8);
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                for (int n = 0; n < columns && next < total; n++, next++) {
                    int x = next % g.width(), z = next / g.width();
                    if (plan.kind(x, z) == TerrainPlan.Kind.UNCHANGED) continue;
                    p.set(origin.getX() + x, g.get(x, z), origin.getZ() + z);
                    if (!TerrainApplier.isNaturalSurface(level.getBlockState(p))) continue;
                    TerrainApplier.applyColumn(level, origin, plan, Blocks.STONE_BRICKS.defaultBlockState(), x, z);
                }
                return next >= total;
            }
            @Override public String describe() { return "building terrain pass @" + origin; }
        };
    }
}
