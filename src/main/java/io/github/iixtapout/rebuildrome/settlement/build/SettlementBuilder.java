package io.github.iixtapout.rebuildrome.settlement.build;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.plan.BlueprintPool;
import io.github.iixtapout.rebuildrome.settlement.plan.BlueprintPoolRegistry;
import io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner;
import io.github.iixtapout.rebuildrome.settlement.plan.PlotSpec;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.plan.SettlementPlan;
import io.github.iixtapout.rebuildrome.terrain.Footprint;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainFitter;
import io.github.iixtapout.rebuildrome.terrain.TerrainPlan;
import io.github.iixtapout.rebuildrome.terrain.TerrainSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Turns a culture's blueprint pool into a real settlement: masterplan → plaza → buildings → streets.
 * Everything runs through the {@link PlacementQueue}; each step samples the terrain when it starts, so later
 * steps see the earthworks of earlier ones.
 */
public final class SettlementBuilder {
    private static final TerrainFitter.Params TERRAIN = TerrainFitter.Params.DEFAULT;
    private static final int MARGIN = TERRAIN.maxBlend() + 2;

    public record Placed(SettlementPlan.Plot plot, Blueprint blueprint, Rotation rotation, int level,
                         BlueprintPlacer.Placement placement) {}

    /**
     * @param plazaFloor world Y of the plaza floor, known once the plaza step has run (-1 before)
     */
    public record Built(SettlementPlan plan, BlockPos origin, PlacementQueue.Ticket ticket, List<Placed> placed,
                        java.util.concurrent.atomic.AtomicInteger plazaFloor) {}

    private SettlementBuilder() {}

    public static Optional<Built> build(ServerLevel level, BlockPos center, String cultureId, int tier, long seed,
                                        GridPlanner.Params params) {
        return build(level, center, cultureId, tier, seed, params, 0, null);
    }

    /**
     * @param minBuildings abort (nothing is built) if the site allows fewer buildings – used by world generation
     * @param onComplete   runs on the server thread after the last block was placed (garrison, bookkeeping); may be null
     */
    public static Optional<Built> build(ServerLevel level, BlockPos center, String cultureId, int tier, long seed,
                                        GridPlanner.Params params, int minBuildings,
                                        java.util.function.BiConsumer<ServerLevel, Built> onComplete) {
        BlueprintPool pool = BlueprintPoolRegistry.INSTANCE.get(cultureId).orElse(null);
        if (pool == null) {
            RebuildRome.LOGGER.error("No blueprint pool for culture {}", cultureId);
            return Optional.empty();
        }
        var cultureDef = io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE
                .get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, cultureId));
        BlockState wall = cultureDef.flatMap(c -> BuiltInRegistries.BLOCK.getOptional(c.foundationBlock()))
                .map(Block::defaultBlockState).orElse(Blocks.STONE_BRICKS.defaultBlockState());
        var layout = cultureDef.map(io.github.iixtapout.rebuildrome.culture.CultureDefinition::layout)
                .orElse(io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.GRID);
        Map<String, Blueprint> cache = new HashMap<>();
        Map<String, BlueprintPool.Entry> entries = new HashMap<>();
        List<PlotSpec> landmarks = specs(pool, pool.landmarks(), cache, entries);
        List<PlotSpec> buildings = specs(pool, pool.buildings(), cache, entries);
        List<PlotSpec> fillers = specs(pool, pool.fillers(), cache, entries);

        int half = params.radius() + MARGIN;
        int size = 2 * half + 1;
        BlockPos origin = new BlockPos(center.getX() - half, center.getY() + 48, center.getZ() - half);
        int minY = Math.max(level.getMinBuildHeight(), center.getY() - 48);
        HeightGrid grid = TerrainSampler.sample(level, origin, size, size, minY);
        boolean[] water = waterMask(level, origin, grid);
        SettlementPlan raw = switch (layout) {
            case GRID -> GridPlanner.plan(grid, half, half, landmarks, buildings, fillers, params, seed, water);
            case HILL_FORT -> io.github.iixtapout.rebuildrome.settlement.plan.OrganicPlanner.plan(grid, half, half, landmarks, buildings,
                    fillers, io.github.iixtapout.rebuildrome.settlement.plan.OrganicPlanner.Params.GALLIC, seed, water);
            case SCATTERED -> io.github.iixtapout.rebuildrome.settlement.plan.OrganicPlanner.plan(grid, half, half, landmarks, buildings,
                    fillers, io.github.iixtapout.rebuildrome.settlement.plan.OrganicPlanner.Params.GERMANIC, seed, water);
        };
        // grid towns: the half turn that lets the door face a street; organic villages already face the green
        SettlementPlan plan = layout == io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.GRID
                ? orient(raw, entries, pool, tier, cache, params) : raw;
        long buildingCount = plan.plotsForTier(tier).stream().filter(p -> !p.spec().role().equals("decor")).count();
        RebuildRome.LOGGER.info("Settlement plan ({}): {} plots, {} buildings at tier {}", cultureId, plan.plots().size(), buildingCount, tier);
        if (buildingCount < minBuildings || water[half * size + half]) {
            RebuildRome.LOGGER.info("Site rejected (buildings {} < {} or centre in water)", buildingCount, minBuildings);
            return Optional.empty();
        }

        List<PlacementQueue.Job> jobs = new ArrayList<>();
        List<Placed> placed = Collections.synchronizedList(new ArrayList<>());
        BlockPos base = new BlockPos(origin.getX(), 0, origin.getZ());
        // Finished footprints (grid coords): later earthworks must never dig under or fill into them.
        List<Rect> protectedRects = Collections.synchronizedList(new ArrayList<>());

        java.util.concurrent.atomic.AtomicInteger plazaFloor = new java.util.concurrent.atomic.AtomicInteger(-1);
        jobs.add(PlacementQueue.lazy("plaza", () -> {
            PlacementQueue.Job j = plazaJob(level, base, plan.plaza(), pool, minY, origin.getY(), cache, plazaFloor);
            protectedRects.add(plan.plaza());
            return j;
        }));
        for (SettlementPlan.Plot plot : plan.plotsForTier(tier)) {
            BlueprintPool.Entry entry = entries.get(plot.spec().id());
            jobs.add(PlacementQueue.lazy("plot " + plot.index(), () -> {
                PlacementQueue.Job j = plotJob(level, base, plot, entry, pool, tier, minY, origin.getY(), cache, placed,
                        protectedRects, plot.landmark() ? plazaFloor.get() : Integer.MIN_VALUE, wall);
                protectedRects.add(plot.footprint());
                return j;
            }));
        }
        jobs.add(PlacementQueue.lazy("streets", () -> roadJob(level, base, plan, pool, minY, origin.getY())));
        if (layout == io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.HILL_FORT) {
            jobs.add(palisade(base, plan, io.github.iixtapout.rebuildrome.settlement.plan.OrganicPlanner.Params.GALLIC.radius() + 2, water,
                    cultureDef.flatMap(io.github.iixtapout.rebuildrome.culture.CultureDefinition::fortification).orElse(null)));
        }
        jobs.add(floatingLeavesCleanup(base, size, minY, origin.getY()));
        Built[] self = new Built[1];
        if (onComplete != null) jobs.add(PlacementQueue.once("settlement complete", lvl -> onComplete.accept(lvl, self[0])));

        PlacementQueue.Ticket ticket = PlacementQueue.submit(level, PlacementQueue.sequence(jobs));
        self[0] = new Built(plan, origin, ticket, placed, plazaFloor);
        return Optional.of(self[0]);
    }

    // ------------------------------------------------------------------ growth

    /**
     * Builds the plots a settlement has unlocked by growing (spec min tier ≤ current tier, not built yet), then
     * re-levels and re-paves the streets. Finished buildings and the plaza are protected from the new earthworks.
     *
     * @return the plots that will be built and the construction ticket; empty if there is nothing to do
     */
    public static Optional<Expansion> expand(ServerLevel level, io.github.iixtapout.rebuildrome.settlement.sim.SettlementState state,
                                       java.util.function.Consumer<ServerLevel> onComplete) {
        BlueprintPool pool = BlueprintPoolRegistry.INSTANCE.get(state.culture()).orElse(null);
        if (pool == null) return Optional.empty();
        BlockState wall = io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE
                .get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, state.culture()))
                .flatMap(c -> BuiltInRegistries.BLOCK.getOptional(c.foundationBlock()))
                .map(Block::defaultBlockState).orElse(Blocks.STONE_BRICKS.defaultBlockState());
        Map<String, Blueprint> cache = new HashMap<>();
        Map<String, BlueprintPool.Entry> entries = new HashMap<>();
        Map<String, PlotSpec> specById = new HashMap<>();
        for (var list : List.of(pool.landmarks(), pool.buildings(), pool.fillers()))
            for (PlotSpec sp : specs(pool, list, cache, entries)) specById.put(sp.id(), sp);

        GridPlanner.Params params = GridPlanner.Params.DEFAULT;
        int half = params.radius() + MARGIN;
        BlockPos origin = state.planOrigin();
        BlockPos center = state.center();
        int minY = Math.max(level.getMinBuildHeight(), center.getY() - 48);
        int top = center.getY() + 48;
        BlockPos base = new BlockPos(origin.getX(), 0, origin.getZ());
        int hp = params.plazaSize() / 2;
        Rect plaza = state.plaza() != null ? state.plaza() : new Rect(half - hp, half - hp, half + hp, half + hp);

        List<Rect> protectedRects = Collections.synchronizedList(new ArrayList<>());
        protectedRects.add(plaza);
        List<SettlementPlan.Plot> all = new ArrayList<>();
        List<SettlementPlan.Plot> todo = new ArrayList<>();
        List<SettlementPlan.Plot> upgrades = new ArrayList<>();
        for (int i = 0; i < state.plots().size(); i++) {
            var ps = state.plots().get(i);
            PlotSpec spec = specById.get(ps.blueprintId());
            if (spec == null) continue;
            var plot = new SettlementPlan.Plot(i, ps.footprint(), spec, ps.rotation(), ps.landmark());
            all.add(plot);
            if (ps.builtLevel() > 0) {
                protectedRects.add(ps.footprint());
                BlueprintPool.Entry entry = entries.get(spec.id());
                int[] lvl = new int[1];
                if (entry != null && entry.leveled() && ps.floor() != io.github.iixtapout.rebuildrome.settlement.sim.SettlementState.PlotState.UNKNOWN_FLOOR
                        && blueprintFor(plot, entry, pool, state.tier(), cache, lvl) != null && lvl[0] > ps.builtLevel()) upgrades.add(plot);
            } else if (SettlementPlan.requiredTier(plot, ps.ring()) <= state.tier()) todo.add(plot);
        }
        if (todo.isEmpty() && upgrades.isEmpty()) return Optional.empty();

        List<PlacementQueue.Job> jobs = new ArrayList<>();
        List<Placed> placed = Collections.synchronizedList(new ArrayList<>());
        List<Integer> indices = new ArrayList<>();
        for (SettlementPlan.Plot plot : todo) {
            BlueprintPool.Entry entry = entries.get(plot.spec().id());
            int[] lvl = new int[1];
            if (blueprintFor(plot, entry, pool, state.tier(), cache, lvl) == null) continue;
            indices.add(plot.index());
            var old = state.plots().get(plot.index());
            state.plots().set(plot.index(), new io.github.iixtapout.rebuildrome.settlement.sim.SettlementState.PlotState(
                    old.footprint(), old.blueprintId(), old.rotation(), lvl[0], old.landmark(), old.ring()));
            jobs.add(PlacementQueue.lazy("growth plot " + plot.index(), () -> {
                PlacementQueue.Job j = plotJob(level, base, plot, entry, pool, state.tier(), minY, top, cache, placed,
                        protectedRects, Integer.MIN_VALUE, wall);
                protectedRects.add(plot.footprint());
                return j;
            }));
        }
        boolean[] roadMask = state.roads() != null ? state.roadMask() : null;
        int upgraded = 0;
        for (SettlementPlan.Plot plot : upgrades) {
            var ps = state.plots().get(plot.index());
            BlueprintPool.Entry entry = entries.get(plot.spec().id());
            int[] lvl = new int[1];
            Blueprint bp = blueprintFor(plot, entry, pool, state.tier(), cache, lvl);
            // keep the footprint orientation; pick the half turn that lets the (possibly moved) door face the street
            int turns = ps.rotation() & 3;
            int side = bp.entranceSide();
            if (side >= 0 && roadMask != null) {
                boolean a = GridPlanner.facesAccess(plot.footprint(), (side + turns) % 4, roadMask, plaza, state.gridWidth(), state.gridDepth(), params);
                boolean b = GridPlanner.facesAccess(plot.footprint(), (side + turns + 2) % 4, roadMask, plaza, state.gridWidth(), state.gridDepth(), params);
                if (!a && b) turns = (turns + 2) & 3;
            }
            Rotation rot = Rotation.values()[turns];
            Rect r = plot.footprint();
            BlockPos anchor = new BlockPos(base.getX() + r.minX(), ps.floor(), base.getZ() + r.minZ());
            int height = bp.sizeY() - bp.groundLevel() + 4;
            var upgradedPlot = new SettlementPlan.Plot(plot.index(), r, plot.spec(), turns, plot.landmark());
            int finalLevel = lvl[0];
            jobs.add(PlacementQueue.lazy("upgrade plot " + plot.index(), () -> {
                BlueprintPlacer.Placement placement = BlueprintPlacer.prepare(level, bp, anchor, rot);
                placed.add(new Placed(upgradedPlot, bp, rot, finalLevel, placement));
                return PlacementQueue.sequence(List.of(
                        PlacementQueue.clearBox(new BlockPos(base.getX() + r.minX(), ps.floor() + 1, base.getZ() + r.minZ()),
                                new BlockPos(base.getX() + r.maxX(), ps.floor() + height, base.getZ() + r.maxZ())),
                        PlacementQueue.blueprint(placement)));
            }));
            upgraded++;
        }
        if (roadMask != null) {
            SettlementPlan plan = new SettlementPlan(state.gridWidth(), state.gridDepth(), half, half, plaza, roadMask, all);
            jobs.add(PlacementQueue.lazy("streets (growth)", () -> roadJob(level, base, plan, pool, minY, top)));
        }
        jobs.add(PlacementQueue.once("record floors", lvl2 -> recordFloors(state, placed)));
        jobs.add(floatingLeavesCleanup(base, 2 * half + 1, minY, top));
        if (onComplete != null) jobs.add(PlacementQueue.once("growth complete", onComplete::accept));
        PlacementQueue.Ticket ticket = PlacementQueue.submit(level, PlacementQueue.sequence(jobs));
        RebuildRome.LOGGER.info("Settlement {} grows to tier {}: {} new plots, {} upgrades", state.name(), state.tier(), indices.size(), upgraded);
        return Optional.of(new Expansion(indices, placed, ticket));
    }

    /** Stores level, rotation and floor height of finished buildings in the settlement state (needed for upgrades). */
    public static void recordFloors(io.github.iixtapout.rebuildrome.settlement.sim.SettlementState state, List<Placed> placed) {
        synchronized (placed) {
            for (Placed p : placed) {
                int i = p.plot().index();
                if (i < 0 || i >= state.plots().size()) continue;
                int floor = p.placement().origin().getY() + p.blueprint().groundLevel();
                state.plots().set(i, state.plots().get(i).withBuilt(p.rotation().ordinal(), Math.max(1, p.level()), floor));
            }
        }
    }

    /** Result of {@link #expand}: new plot indices, their placements (filled while building) and the ticket. */
    public record Expansion(List<Integer> plots, List<Placed> placed, PlacementQueue.Ticket ticket) {}

    // ------------------------------------------------------------------ specs

    private static List<PlotSpec> specs(BlueprintPool pool, List<BlueprintPool.Entry> list, Map<String, Blueprint> cache,
                                        Map<String, BlueprintPool.Entry> entries) {
        List<PlotSpec> out = new ArrayList<>();
        for (BlueprintPool.Entry e : list) {
            Blueprint biggest = load(e.file(pool.style(), 5), cache)
                    .or(() -> load(e.file(pool.style(), 3), cache))
                    .or(() -> load(e.file(pool.style(), 1), cache)).orElse(null);
            if (biggest == null) {
                RebuildRome.LOGGER.warn("Pool entry without blueprint: {}/{}", pool.style(), e.path());
                continue;
            }
            entries.put(e.path(), e);
            out.add(new PlotSpec(e.path(), e.role(), e.weight(), e.minTier(), biggest.sizeX(), biggest.sizeZ(), biggest.entranceSide()));
        }
        return out;
    }

    private static Optional<Blueprint> load(String file, Map<String, Blueprint> cache) {
        if (cache.containsKey(file)) return Optional.ofNullable(cache.get(file));
        Optional<Blueprint> bp = BlueprintLocator.load(file);
        cache.put(file, bp.orElse(null));
        return bp;
    }

    // ------------------------------------------------------------------ jobs

    /** Samples the terrain around {@code rect} now and returns the plan and the world origin of the sub-grid. */
    private static TerrainPlan fitRect(ServerLevel level, BlockPos base, Rect rect, int minY, int top, BlockPos[] subOrigin) {
        return fitRect(level, base, rect, minY, top, subOrigin, Integer.MIN_VALUE);
    }

    /** @param alignTo preferred floor height (plaza level) used if it is within 4 blocks of the natural floor */
    private static TerrainPlan fitRect(ServerLevel level, BlockPos base, Rect rect, int minY, int top, BlockPos[] subOrigin,
                                       int alignTo) {
        Rect area = rect.expand(MARGIN);
        BlockPos o = new BlockPos(base.getX() + area.minX(), top, base.getZ() + area.minZ());
        HeightGrid g = TerrainSampler.sample(level, o, area.sizeX(), area.sizeZ(), minY);
        subOrigin[0] = new BlockPos(o.getX(), 0, o.getZ());
        Footprint fp = new Footprint(MARGIN, MARGIN, MARGIN + rect.sizeX() - 1, MARGIN + rect.sizeZ() - 1);
        TerrainPlan natural = TerrainFitter.fit(g, fp, TERRAIN);
        if (alignTo != Integer.MIN_VALUE && Math.abs(natural.floorY() - alignTo) <= 4) {
            return TerrainFitter.fitWithFloor(g, fp, alignTo, TERRAIN);
        }
        return natural;
    }

    /**
     * Where earthworks leave a step of 2+ blocks next to soil (e.g. a terrace meeting the plaza), the exposed
     * soil face becomes a retaining wall of the culture's foundation block instead of a bare dirt wall.
     */
    private static PlacementQueue.Job retainingWalls(BlockPos base, Rect area, int minY, int top, BlockState wall,
                                                     List<Rect> protectedRects) {
        return PlacementQueue.once("retaining walls", lvl -> {
            BlockPos o = new BlockPos(base.getX() + area.minX(), top, base.getZ() + area.minZ());
            HeightGrid g = TerrainSampler.sample(lvl, o, area.sizeX(), area.sizeZ(), minY);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int z = 0; z < g.depth(); z++)
                for (int x = 0; x < g.width(); x++) {
                    int gx = area.minX() + x, gz = area.minZ() + z;
                    if (isProtected(protectedRects, gx, gz)) continue;
                    int h = g.get(x, z), lowest = h;
                    for (int[] n : nb) if (g.contains(x + n[0], z + n[1])) lowest = Math.min(lowest, g.get(x + n[0], z + n[1]));
                    if (h - lowest < 2) continue;
                    for (int y = lowest + 1; y < h; y++) {
                        p.set(o.getX() + x, y, o.getZ() + z);
                        BlockState s = lvl.getBlockState(p);
                        if (s.is(BlockTags.DIRT) || s.is(Blocks.GRAVEL) || s.is(BlockTags.SAND)) lvl.setBlock(p, wall, Block.UPDATE_CLIENTS);
                    }
                }
        });
    }

    /** The blueprint actually placed for a plot at this tier (falls back to lower levels); level written to lvlOut[0]. */
    static Blueprint blueprintFor(SettlementPlan.Plot plot, BlueprintPool.Entry entry, BlueprintPool pool, int tier,
                                  Map<String, Blueprint> cache, int[] lvlOut) {
        int lvl = entry.leveled() ? Math.max(1, Math.min(5, tier + (plot.landmark() ? 1 : 0) - (plot.index() % 3 == 0 ? 1 : 0))) : 0;
        if (!entry.leveled()) {
            lvlOut[0] = 1;
            return load(entry.file(pool.style(), 0), cache).orElse(null);
        }
        for (int l = Math.max(lvl, 1); l >= 1; l--) {
            Blueprint bp = load(entry.file(pool.style(), l), cache).orElse(null);
            if (bp != null) { lvlOut[0] = l; return bp; }
        }
        return null;
    }

    /**
     * Final entrance orientation: the door side can differ between building levels, so the half turn (which keeps the
     * footprint) is chosen with the blueprint that will really be placed at this tier.
     */
    static SettlementPlan orient(SettlementPlan plan, Map<String, BlueprintPool.Entry> entries, BlueprintPool pool, int tier,
                                 Map<String, Blueprint> cache, GridPlanner.Params params) {
        List<SettlementPlan.Plot> out = new ArrayList<>(plan.plots().size());
        int facing = 0, withDoor = 0;
        for (SettlementPlan.Plot plot : plan.plots()) {
            BlueprintPool.Entry entry = entries.get(plot.spec().id());
            Blueprint bp = entry == null ? null : blueprintFor(plot, entry, pool, Math.max(tier, plot.spec().minTier()), cache, new int[1]);
            int side = bp == null ? -1 : bp.entranceSide();
            int turns = plot.rotationQuarterTurns();
            if (side >= 0) {
                withDoor++;
                boolean a = GridPlanner.facesAccess(plot.footprint(), (side + turns) % 4, plan.roads(), plan.plaza(), plan.width(), plan.depth(), params);
                boolean b = GridPlanner.facesAccess(plot.footprint(), (side + turns + 2) % 4, plan.roads(), plan.plaza(), plan.width(), plan.depth(), params);
                if (!a && b) turns = (turns + 2) & 3;
                if (a || b) facing++;
                else {
                    StringBuilder sides = new StringBuilder();
                    for (int k = 0; k < 4; k++) if (GridPlanner.facesAccess(plot.footprint(), k, plan.roads(), plan.plaza(), plan.width(), plan.depth(), params)) sides.append(k);
                    RebuildRome.LOGGER.info("Entrance of {} (door side {}, turns {}, rect {}) faces no street; open sides: {}",
                            plot.spec().id(), side, turns, plot.footprint(), sides);
                }
            }
            out.add(new SettlementPlan.Plot(plot.index(), plot.footprint(), plot.spec(), turns, plot.landmark()));
        }
        RebuildRome.LOGGER.info("Entrances: {}/{} buildings with a door face a street or the plaza", facing, withDoor);
        return new SettlementPlan(plan.width(), plan.depth(), plan.centerX(), plan.centerZ(), plan.plaza(), plan.roads(), out);
    }

    private static PlacementQueue.Job plotJob(ServerLevel level, BlockPos base, SettlementPlan.Plot plot,
                                              BlueprintPool.Entry entry, BlueprintPool pool, int tier, int minY, int top,
                                              Map<String, Blueprint> cache, List<Placed> placed, List<Rect> protectedRects,
                                              int alignTo, BlockState wall) {
        int[] lvlOut = new int[1];
        Blueprint bp = blueprintFor(plot, entry, pool, tier, cache, lvlOut);
        if (bp == null) return PlacementQueue.noop();
        int lvl = lvlOut[0];

        BlockPos[] sub = new BlockPos[1];
        TerrainPlan terrain = fitRect(level, base, plot.footprint(), minY, top, sub, alignTo);
        Rotation rot = Rotation.values()[plot.rotationQuarterTurns() & 3];
        BlockPos anchor = new BlockPos(base.getX() + plot.footprint().minX(), terrain.floorY(), base.getZ() + plot.footprint().minZ());
        BlueprintPlacer.Placement placement = BlueprintPlacer.prepare(level, bp, anchor, rot);
        placed.add(new Placed(plot, bp, rot, lvl, placement));
        return PlacementQueue.sequence(List.of(
                PlacementQueue.terrain(sub[0], terrain, wall,
                        (wx, wz) -> {
                            int gx = wx - base.getX(), gz = wz - base.getZ();
                            // own footprint is registered as protected as soon as the job exists – it must still get its foundation
                            return plot.footprint().contains(gx, gz) || !isProtected(protectedRects, gx, gz);
                        }),
                retainingWalls(base, plot.footprint().expand(MARGIN), minY, top, wall, protectedRects),
                PlacementQueue.blueprint(placement)));
    }

    private static PlacementQueue.Job plazaJob(ServerLevel level, BlockPos base, Rect plaza, BlueprintPool pool, int minY, int top,
                                               Map<String, Blueprint> cache, java.util.concurrent.atomic.AtomicInteger plazaFloor) {
        BlockPos[] sub = new BlockPos[1];
        TerrainPlan terrain = fitRect(level, base, plaza, minY, top, sub);
        int floor = terrain.floorY();
        plazaFloor.set(floor);
        List<BlockState> paving = resolve(pool.plazaBlocks(), Blocks.SMOOTH_SANDSTONE);
        List<PlacementQueue.Job> jobs = new ArrayList<>();
        jobs.add(PlacementQueue.terrain(sub[0], terrain, Blocks.STONE_BRICKS.defaultBlockState()));
        jobs.add(PlacementQueue.once("plaza paving", lvl -> {
            for (int z = plaza.minZ(); z <= plaza.maxZ(); z++)
                for (int x = plaza.minX(); x <= plaza.maxX(); x++)
                    lvl.setBlock(new BlockPos(base.getX() + x, floor, base.getZ() + z), pick(paving, x, z), Block.UPDATE_CLIENTS);
        }));
        pool.plazaCenter().flatMap(p -> load(pool.style() + "/" + p + ".blueprint", cache)).ifPresent(bp -> {
            BlockPos a = new BlockPos(base.getX() + plaza.centerX() - bp.sizeX() / 2, floor, base.getZ() + plaza.centerZ() - bp.sizeZ() / 2);
            jobs.add(PlacementQueue.blueprint(BlueprintPlacer.prepare(level, bp, a, Rotation.NONE)));
        });
        // Market stalls in the four corners of the agora (only if they fit beside the centre piece).
        List<String> decor = pool.plazaDecor();
        int[][] corners = {{0, 0}, {1, 0}, {0, 1}, {1, 1}};
        for (int i = 0; i < Math.min(4, decor.size()); i++) {
            Optional<Blueprint> obp = load(pool.style() + "/" + decor.get(i) + ".blueprint", cache);
            if (obp.isEmpty()) continue;
            Blueprint bp = obp.get();
            int room = plaza.sizeX() / 2 - 3;
            if (bp.sizeX() > room || bp.sizeZ() > room) continue;
            int x = corners[i][0] == 0 ? plaza.minX() + 1 : plaza.maxX() - bp.sizeX();
            int z = corners[i][1] == 0 ? plaza.minZ() + 1 : plaza.maxZ() - bp.sizeZ();
            jobs.add(PlacementQueue.blueprint(BlueprintPlacer.prepare(level, bp,
                    new BlockPos(base.getX() + x, floor, base.getZ() + z), Rotation.NONE)));
        }
        return PlacementQueue.sequence(jobs);
    }

    /**
     * Gallic hill fort: a ring palisade of upright spruce logs (jagged top) around the village, open where the main
     * paths leave (gates). Built last, on the final ground.
     */
    private static PlacementQueue.Job palisade(BlockPos base, SettlementPlan plan, int radius, boolean[] water,
                                               io.github.iixtapout.rebuildrome.culture.CultureDefinition.Fortification fort) {
        return PlacementQueue.once("palisade", lvl -> {
            BlockState log = fort == null ? Blocks.SPRUCE_LOG.defaultBlockState()
                    : BuiltInRegistries.BLOCK.getOptional(fort.block()).map(Block::defaultBlockState).orElse(Blocks.SPRUCE_LOG.defaultBlockState());
            BlockState accent = fort == null ? null : fort.accent().flatMap(BuiltInRegistries.BLOCK::getOptional).map(Block::defaultBlockState).orElse(null);
            BlockState crest = fort == null ? null : fort.crest().flatMap(BuiltInRegistries.BLOCK::getOptional).map(Block::defaultBlockState).orElse(null);
            java.util.Set<Long> done = new java.util.HashSet<>();
            int steps = (int) (2 * Math.PI * radius * 2);
            for (int i = 0; i < steps; i++) {
                double a = i * 2 * Math.PI / steps;
                int x = plan.centerX() + (int) Math.round(Math.cos(a) * radius);
                int z = plan.centerZ() + (int) Math.round(Math.sin(a) * radius);
                if (x < 0 || z < 0 || x >= plan.width() || z >= plan.depth() || !done.add(((long) x << 32) | (z & 0xffffffffL))) continue;
                if (water != null && water[z * plan.width() + x]) continue;
                // gate: keep the main paths (and one block beside them) open
                boolean gate = false;
                for (int dz = -1; dz <= 1 && !gate; dz++)
                    for (int dx = -1; dx <= 1 && !gate; dx++)
                        if (plan.isRoad(x + dx, z + dz)) gate = true;
                if (gate) continue;
                BlockPos ground = io.github.iixtapout.rebuildrome.military.Duty.surface(lvl, base.getX() + x, base.getZ() + z);
                if (fort == null) {
                    int h = 3 + ((x + z) % 2 == 0 ? 1 : 0);
                    for (int y = 0; y < h; y++) lvl.setBlock(ground.above(y), log, Block.UPDATE_CLIENTS);
                } else {
                    // stone ring wall: courses of the main block, every third column the accent (dressed stone)
                    for (int y = 0; y < fort.height(); y++)
                        lvl.setBlock(ground.above(y), accent != null && ((x * 3 + z + y) % 3 == 0) ? accent : log, Block.UPDATE_CLIENTS);
                    if (crest != null) {
                        BlockState c = crest;
                        if (c.getBlock() instanceof net.minecraft.world.level.block.WallBlock)
                            c = c.setValue(net.minecraft.world.level.block.WallBlock.UP, true);
                        if ((x + z) % 2 == 0 || !(c.getBlock() instanceof net.minecraft.world.level.block.WallBlock))
                            lvl.setBlock(ground.above(fort.height()), c, Block.UPDATE_ALL);
                    }
                }
            }
        });
    }

    /** Streets follow the (already shaped) terrain, smoothed so every step is walkable. */
    private static PlacementQueue.Job roadJob(ServerLevel level, BlockPos base, SettlementPlan plan, BlueprintPool pool,
                                              int minY, int top) {
        int w = plan.width(), d = plan.depth();
        HeightGrid g = TerrainSampler.sample(level, new BlockPos(base.getX(), top, base.getZ()), w, d, minY);
        int[] h = new int[w * d];
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                if (!plan.isRoad(x, z)) continue;
                int sum = 0, n = 0;
                for (int dz = -2; dz <= 2; dz++)
                    for (int dx = -2; dx <= 2; dx++)
                        if (plan.isRoad(x + dx, z + dz)) { sum += g.get(x + dx, z + dz); n++; }
                h[z * w + x] = Math.round((float) sum / n);
            }
        for (int pass = 0; pass < 12; pass++)
            for (int z = 0; z < d; z++)
                for (int x = 0; x < w; x++) {
                    if (!plan.isRoad(x, z)) continue;
                    int i = z * w + x;
                    int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    for (int[] o : nb)
                        if (plan.isRoad(x + o[0], z + o[1])) h[i] = Math.min(h[i], h[(z + o[1]) * w + x + o[0]] + 1);
                }
        List<BlockState> surface = resolve(pool.roadBlocks(), Blocks.GRAVEL);
        List<int[]> cells = new ArrayList<>();
        for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) if (plan.isRoad(x, z)) cells.add(new int[]{x, z});

        return new PlacementQueue.Job() {
            private int next;
            @Override public boolean step(ServerLevel lvl, int budget) {
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                int n = Math.max(1, budget / 8);
                for (int k = 0; k < n && next < cells.size(); k++, next++) {
                    int x = cells.get(next)[0], z = cells.get(next)[1];
                    int wx = base.getX() + x, wz = base.getZ() + z;
                    int ground = g.get(x, z), t = h[z * w + x];
                    if (lvl.getFluidState(p.set(wx, ground + 1, wz)).is(Fluids.WATER)) continue;
                    for (int y = ground + 1; y < t; y++) lvl.setBlock(p.set(wx, y, wz), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                    for (int y = t + 1; y <= Math.max(ground, t) + 4; y++) {
                        BlockState s = lvl.getBlockState(p.set(wx, y, wz));
                        if (!s.isAir() && (y <= ground || !s.blocksMotion() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)))
                            lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    lvl.setBlock(p.set(wx, t, wz), pick(surface, x, z), Block.UPDATE_CLIENTS);
                }
                return next >= cells.size();
            }
            @Override public String describe() { return "streets"; }
        };
    }

    /** Columns whose ground lies under water (sea, lakes, rivers) – never built on. */
    private static boolean[] waterMask(ServerLevel level, BlockPos origin, HeightGrid grid) {
        boolean[] m = new boolean[grid.width() * grid.depth()];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int z = 0; z < grid.depth(); z++)
            for (int x = 0; x < grid.width(); x++) {
                p.set(origin.getX() + x, grid.get(x, z) + 1, origin.getZ() + z);
                m[z * grid.width() + x] = !level.getFluidState(p).isEmpty();
            }
        return m;
    }

    /**
     * Earthworks remove tree trunks without neighbour updates, so natural leaves would keep floating.
     * Removes natural (non-persistent) leaves without any log within 5 blocks.
     */
    private static PlacementQueue.Job floatingLeavesCleanup(BlockPos base, int size, int minY, int top) {
        return PlacementQueue.once("floating leaves cleanup", lvl -> {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
            int removed = 0;
            for (int y = minY; y <= top; y++)
                for (int z = 0; z < size; z++)
                    for (int x = 0; x < size; x++) {
                        p.set(base.getX() + x, y, base.getZ() + z);
                        BlockState s = lvl.getBlockState(p);
                        if (!s.is(BlockTags.LEAVES) || !s.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                                || s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) continue;
                        boolean supported = false;
                        for (int dy = -5; dy <= 5 && !supported; dy++)
                            for (int dz = -5; dz <= 5 && !supported; dz++)
                                for (int dx = -5; dx <= 5 && !supported; dx++)
                                    if (lvl.getBlockState(q.set(p.getX() + dx, y + dy, p.getZ() + dz)).is(BlockTags.LOGS)) supported = true;
                        if (!supported) { lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); removed++; }
                    }
            RebuildRome.LOGGER.debug("Removed {} floating leaves", removed);
        });
    }

    private static boolean isProtected(List<Rect> rects, int gx, int gz) {
        synchronized (rects) {
            for (Rect r : rects) if (r.contains(gx, gz)) return true;
        }
        return false;
    }

    private static List<BlockState> resolve(List<ResourceLocation> ids, Block fallback) {
        List<BlockState> out = new ArrayList<>();
        for (ResourceLocation id : ids) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(b -> out.add(b.defaultBlockState()));
        if (out.isEmpty()) out.add(fallback.defaultBlockState());
        return out;
    }

    private static BlockState pick(List<BlockState> palette, int x, int z) {
        int hsh = (x * 73856093) ^ (z * 19349663);
        return palette.get(Math.floorMod(hsh, palette.size()));
    }
}
