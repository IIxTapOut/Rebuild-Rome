package io.github.iixtapout.rebuildrome.settlement.build;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.plan.BlueprintPool;
import io.github.iixtapout.rebuildrome.settlement.plan.BlueprintPoolRegistry;
import io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner;
import io.github.iixtapout.rebuildrome.settlement.plan.PlotSpec;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.plan.SettlementPlan;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState.Works;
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
    private static final int UNKNOWN_FLOOR = SettlementState.PlotState.UNKNOWN_FLOOR;

    public record Placed(SettlementPlan.Plot plot, Blueprint blueprint, Rotation rotation, int level,
                         BlueprintPlacer.Placement placement) {}

    /**
     * @param plazaFloor world Y of the plaza floor, known once the plaza step has run (-1 before)
     */
    public record Built(SettlementPlan plan, BlockPos origin, PlacementQueue.Ticket ticket, List<Placed> placed,
                        java.util.concurrent.atomic.AtomicInteger plazaFloor, Works works) {}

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
        boolean ruled = minBuildings <= 0 || landmarks.stream().noneMatch(s -> s.role().equals("townhall")) || plan.plots().stream().anyMatch(q -> q.spec().role().equals("townhall"));
        if (buildingCount < minBuildings || !ruled || water[half * size + half]) {
            RebuildRome.LOGGER.info("Site rejected (buildings {} < {}, {} or centre in water)", buildingCount, minBuildings, ruled ? "with a hall" : "no room for the hall");
            return Optional.empty();
        }

        Works works = new Works(true, seed);
        List<SettlementPlan.Plot> now = plan.plotsForTier(tier);
        for (SettlementPlan.Plot p : now) works.open.put(p.index(), UNKNOWN_FLOOR);
        return Optional.of(raise(level, center, origin, cultureId, tier, plan, now, water, pool, cache, entries, works, onComplete));
    }

    /**
     * Goes on with a settlement whose founding was broken off because the world was left: finished houses stay, the
     * one that was being built is put up again on the floor it had, everything else follows.
     */
    public static Optional<Built> resume(ServerLevel level, SettlementState state, java.util.function.BiConsumer<ServerLevel, Built> onComplete) {
        Works works = state.works();
        BlueprintPool pool = BlueprintPoolRegistry.INSTANCE.get(state.culture(), state.plots().stream().map(SettlementState.PlotState::blueprintId).toList()).orElse(null);
        if (works == null || pool == null || state.roads() == null || state.plaza() == null) return Optional.empty();
        Map<String, Blueprint> cache = new HashMap<>();
        Map<String, BlueprintPool.Entry> entries = new HashMap<>();
        Map<String, PlotSpec> specById = new HashMap<>();
        for (var list : List.of(pool.landmarks(), pool.buildings(), pool.fillers()))
            for (PlotSpec sp : specs(pool, list, cache, entries)) specById.put(sp.id(), sp);
        List<SettlementPlan.Plot> all = new ArrayList<>(), now = new ArrayList<>();
        for (int i = 0; i < state.plots().size(); i++) {
            var ps = state.plots().get(i);
            PlotSpec spec = specById.get(ps.blueprintId());
            if (spec == null) { works.open.remove(i); continue; }                                 // no longer in the mod
            var plot = new SettlementPlan.Plot(i, ps.footprint(), spec, ps.rotation(), ps.landmark());
            all.add(plot);
            if (ps.builtLevel() > 0) now.add(plot);
        }
        BlockPos origin = state.planOrigin(), center = state.center();
        int w = state.gridWidth(), d = state.gridDepth();
        boolean[] water = waterMask(level, origin, TerrainSampler.sample(level, origin, w, d, Math.max(level.getMinBuildHeight(), center.getY() - 48)));
        SettlementPlan plan = new SettlementPlan(w, d, w / 2, d / 2, state.plaza(), state.roadMask(), all);
        return Optional.of(raise(level, center, origin, state.culture(), state.tier(), plan, now, water, pool, cache, entries, works, onComplete));
    }

    /** Lines up everything {@code works} says is still to be done for the houses {@code now}. */
    private static Built raise(ServerLevel level, BlockPos center, BlockPos origin, String cultureId, int tier, SettlementPlan plan,
                               List<SettlementPlan.Plot> now, boolean[] water, BlueprintPool pool, Map<String, Blueprint> cache,
                               Map<String, BlueprintPool.Entry> entries, Works works, java.util.function.BiConsumer<ServerLevel, Built> onComplete) {
        var cultureDef = io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, cultureId));
        BlockState wall = cultureDef.flatMap(c -> BuiltInRegistries.BLOCK.getOptional(c.foundationBlock()))
                .map(Block::defaultBlockState).orElse(Blocks.STONE_BRICKS.defaultBlockState());
        var layout = cultureDef.map(io.github.iixtapout.rebuildrome.culture.CultureDefinition::layout).orElse(io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.GRID);
        var fort = cultureDef.flatMap(io.github.iixtapout.rebuildrome.culture.CultureDefinition::fortification).orElse(null);
        int minY = Math.max(level.getMinBuildHeight(), center.getY() - 48), top = origin.getY();
        BlockPos base = new BlockPos(origin.getX(), 0, origin.getZ());
        List<PlacementQueue.Job> jobs = new ArrayList<>();
        List<Placed> placed = Collections.synchronizedList(new ArrayList<>());
        // Finished footprints (grid coords): later earthworks must never dig under or fill into them.
        List<Rect> protectedRects = Collections.synchronizedList(new ArrayList<>());
        works.running = true;
        if (works.unsure) jobs.add(PlacementQueue.lazy("look what stands", () -> look(level, base, center, plan.plaza(), now, tier, works, pool, cache, entries)));

        if (works.step == 0) jobs.add(PlacementQueue.lazy("clearing", () -> new Clearing(base, plan, now,
                now.stream().filter(p -> !works.open.containsKey(p.index())).map(SettlementPlan.Plot::footprint).toList(),      // their gardens stay
                Clearing.reach(plan, now, layout == io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.HILL_FORT),
                layout == io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.SCATTERED ? 12 : 15, minY)));
        java.util.concurrent.atomic.AtomicInteger plazaFloor = new java.util.concurrent.atomic.AtomicInteger(-1);
        jobs.add(PlacementQueue.lazy("plaza", () -> {
            for (SettlementPlan.Plot p : now) if (!works.open.containsKey(p.index())) protectedRects.add(p.footprint());
            protectedRects.add(plan.plaza());
            if (works.paved) {
                plazaFloor.set(works.plaza);
                return PlacementQueue.noop();
            }
            PlacementQueue.Job j = plazaJob(level, base, plan.plaza(), pool, minY, top, cache, plazaFloor, wall, works.plaza);
            works.plaza = plazaFloor.get();
            return PlacementQueue.sequence(List.of(j, PlacementQueue.once("plaza stands", l -> works.paved = true)));
        }));
        for (SettlementPlan.Plot plot : now) {
            BlueprintPool.Entry entry = entries.get(plot.spec().id());
            jobs.add(PlacementQueue.lazy("plot " + plot.index(), () -> {
                if (!works.open.containsKey(plot.index())) return PlacementQueue.noop();
                PlacementQueue.Job j = plotJob(level, base, plot, entry, pool, tier, minY, top, cache, placed,
                        protectedRects, plot.landmark() ? plazaFloor.get() : Integer.MIN_VALUE, wall, works);
                protectedRects.add(plot.footprint());
                return j;
            }));
        }
        List<PlacementQueue.Job> then = new ArrayList<>();
        then.add(PlacementQueue.lazy("streets", () -> roadJob(level, base, plan, pool, minY, top)));
        then.add(banks(base, plan, minY, top));
        cultureDef.flatMap(c -> c.foundation().terrace()).ifPresent(t -> then.add(terraceWalls(base, plan, now, minY, top, t)));
        if (layout == io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.HILL_FORT)
            then.add(palisade(base, plan, io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS, water, fort));
        then.addAll(gates(base, plan, layout, cultureId, fort, pool));
        then.add(floatingLeavesCleanup(base, plan.width(), minY, top));
        then.add(PlacementQueue.snow(center, 80));
        for (int i = 0; i < then.size(); i++) {
            int n = i + 1;
            PlacementQueue.Job job = then.get(i);
            jobs.add(PlacementQueue.lazy("step " + n, () -> works.step >= n ? PlacementQueue.noop()
                    : PlacementQueue.sequence(List.of(job, PlacementQueue.once("step done", l -> works.step = n)))));
        }
        Built[] self = new Built[1];
        jobs.add(PlacementQueue.once("light", lvl -> PlacementQueue.submit(lvl, PlacementQueue.light(center, 90))));
        if (onComplete != null) jobs.add(PlacementQueue.once("settlement complete", lvl -> onComplete.accept(lvl, self[0])));

        PlacementQueue.Ticket ticket = PlacementQueue.submit(level, PlacementQueue.sequence(jobs));
        self[0] = new Built(plan, origin, ticket, placed, plazaFloor, works);
        return self[0];
    }

    /** Finds out what stands already: whole houses are done, a half one gives away its floor, and so does the paving of the square. */
    private static PlacementQueue.Job look(ServerLevel level, BlockPos base, BlockPos center, Rect plaza, List<SettlementPlan.Plot> plots, int tier,
                                           Works works, BlueprintPool pool, Map<String, Blueprint> cache, Map<String, BlueprintPool.Entry> entries) {
        List<PlacementQueue.Job> jobs = new ArrayList<>();
        for (SettlementPlan.Plot p : plots) if (works.open.containsKey(p.index())) jobs.add(PlacementQueue.once("look at plot " + p.index(), lvl -> {
            int[] lv = new int[1];
            Blueprint bp = blueprintFor(p, entries.get(p.spec().id()), pool, tier, cache, lv);
            if (bp == null) return;
            var there = BlueprintPlacer.prepare(level, bp, new BlockPos(base.getX() + p.footprint().minX(), center.getY(), base.getZ() + p.footprint().minZ()), Rotation.values()[p.rotationQuarterTurns() & 3]);
            double most = 0;
            int at = 0;
            for (int dy = -14; dy <= 14; dy++) {
                double much = there.likeness(level, dy);
                if (much > most) { most = much; at = dy; }
            }
            if (most > 0.8) works.finished(p.index(), p.rotationQuarterTurns(), lv[0], center.getY() + at);
            else if (most > 0.3) works.open.put(p.index(), center.getY() + at);
        }));
        jobs.add(PlacementQueue.once("look at the square", lvl -> {
            var paving = resolve(pool.plazaBlocks(), Blocks.SMOOTH_SANDSTONE).stream().map(BlockState::getBlock).collect(java.util.stream.Collectors.toSet());
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            for (int y = center.getY() - 14; y <= center.getY() + 14 && !works.paved; y++) {
                int n = 0;
                for (int z = plaza.minZ(); z <= plaza.maxZ(); z++) for (int x = plaza.minX(); x <= plaza.maxX(); x++)
                    if (paving.contains(level.getBlockState(q.set(base.getX() + x, y, base.getZ() + z)).getBlock())) n++;
                works.paved = n > 0.7 * plaza.sizeX() * plaza.sizeZ();
                if (works.paved) works.plaza = y;
            }
            works.unsure = false;
            RebuildRome.LOGGER.info("Unfinished settlement: {} of {} houses are missing, square {}", works.open.size(), plots.size(), works.paved ? "paved" : "missing");
        }));
        return PlacementQueue.sequence(jobs);
    }

    // ------------------------------------------------------------------ growth

    /**
     * Builds the plots a settlement has unlocked by growing (spec min tier ≤ current tier, not built yet), then
     * re-levels and re-paves the streets. Finished buildings and the plaza are protected from the new earthworks.
     *
     * @return the plots that will be built and the construction ticket; empty if there is nothing to do
     */
    public static Optional<Expansion> expand(ServerLevel level, SettlementState state,
                                       java.util.function.Consumer<ServerLevel> onComplete) {
        BlueprintPool pool = BlueprintPoolRegistry.INSTANCE.get(state.culture(),
                state.plots().stream().map(SettlementState.PlotState::blueprintId).toList()).orElse(null);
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
            if (state.works() != null && state.works().open.containsKey(i)) todo.add(plot);          // broken off when the world was left
            else if (ps.builtLevel() > 0) {
                protectedRects.add(ps.footprint());
                BlueprintPool.Entry entry = entries.get(spec.id());
                int[] lvl = new int[1];
                if (entry != null && entry.leveled() && ps.floor() != SettlementState.PlotState.UNKNOWN_FLOOR
                        && blueprintFor(plot, entry, pool, state.tier(), cache, lvl) != null && lvl[0] > ps.builtLevel()) upgrades.add(plot);
            } else if (SettlementPlan.requiredTier(plot, ps.ring()) <= state.tier()) todo.add(plot);
        }
        Works works = state.works() != null && !state.works().founding ? state.works() : new Works(false, 0);
        if (todo.isEmpty() && upgrades.isEmpty()) { state.setWorks(null); return Optional.empty(); }
        works.unsure = false;
        works.running = true;

        if (state.roads() != null) protectRing(protectedRects, new SettlementPlan(state.gridWidth(), state.gridDepth(), half, half, plaza, state.roadMask(), all));

        List<PlacementQueue.Job> jobs = new ArrayList<>();
        List<Placed> placed = Collections.synchronizedList(new ArrayList<>());
        List<Integer> indices = new ArrayList<>();
        if (!todo.isEmpty()) {                                                   // the clearing grows with the village
            var layout = io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, state.culture()))
                    .map(io.github.iixtapout.rebuildrome.culture.CultureDefinition::layout).orElse(io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.GRID);
            List<SettlementPlan.Plot> then = new ArrayList<>(all.stream().filter(q -> state.plots().get(q.index()).builtLevel() > 0 && !works.open.containsKey(q.index())).toList());
            List<Rect> gardens = then.stream().map(SettlementPlan.Plot::footprint).toList();
            then.addAll(todo);
            SettlementPlan now = new SettlementPlan(2 * half + 1, 2 * half + 1, half, half, plaza, state.roads() != null ? state.roadMask() : new boolean[(2 * half + 1) * (2 * half + 1)], all);
            jobs.add(new Clearing(base, now, then, gardens, Clearing.reach(now, then, layout == io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.HILL_FORT),
                    layout == io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout.SCATTERED ? 12 : 15, minY));
        }
        for (SettlementPlan.Plot plot : todo) {
            BlueprintPool.Entry entry = entries.get(plot.spec().id());
            int[] lvl = new int[1];
            if (blueprintFor(plot, entry, pool, state.tier(), cache, lvl) == null) continue;
            indices.add(plot.index());
            var old = state.plots().get(plot.index());
            state.plots().set(plot.index(), new SettlementState.PlotState(
                    old.footprint(), old.blueprintId(), old.rotation(), lvl[0], old.landmark(), old.ring()));
            works.open.putIfAbsent(plot.index(), UNKNOWN_FLOOR);
            jobs.add(PlacementQueue.lazy("growth plot " + plot.index(), () -> {
                PlacementQueue.Job j = plotJob(level, base, plot, entry, pool, state.tier(), minY, top, cache, placed,
                        protectedRects, Integer.MIN_VALUE, wall, works);
                protectedRects.add(plot.footprint());
                return j;
            }));
        }
        state.setWorks(works);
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
                        PlacementQueue.blueprint(placement),
                        PlacementQueue.once("plot stands", l -> works.finished(plot.index(), rot.ordinal(), finalLevel, ps.floor()))));
            }));
            upgraded++;
        }
        if (roadMask != null) {
            // only up to the gates: beyond them the street is finished, and the gatehouse would count as ground
            boolean[] inner = roadMask.clone();
            int lim = io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS - 4;
            for (int z = 0; z < state.gridDepth(); z++) for (int x = 0; x < state.gridWidth(); x++)
                if (Math.max(Math.abs(x - half), Math.abs(z - half)) > lim) inner[z * state.gridWidth() + x] = false;
            SettlementPlan plan = new SettlementPlan(state.gridWidth(), state.gridDepth(), half, half, plaza, inner, all);
            jobs.add(PlacementQueue.lazy("streets (growth)", () -> roadJob(level, base, plan, pool, minY, top)));
            List<SettlementPlan.Plot> standing = all.stream().filter(q -> state.plots().get(q.index()).builtLevel() > 0).toList();
            io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, state.culture()))
                    .flatMap(c -> c.foundation().terrace()).ifPresent(t -> jobs.add(terraceWalls(base, plan, standing, minY, top, t)));
        }
        jobs.add(floatingLeavesCleanup(base, 2 * half + 1, minY, top));
        jobs.add(PlacementQueue.snow(center, 80));
        jobs.add(PlacementQueue.once("light", lvl -> PlacementQueue.submit(lvl, PlacementQueue.light(center, 90))));
        if (onComplete != null) jobs.add(PlacementQueue.once("growth complete", onComplete::accept));
        PlacementQueue.Ticket ticket = PlacementQueue.submit(level, PlacementQueue.sequence(jobs));
        RebuildRome.LOGGER.info("Settlement {} grows to tier {}: {} new plots, {} upgrades", state.name(), state.tier(), indices.size(), upgraded);
        return Optional.of(new Expansion(indices, placed, ticket));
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
            out.add(new PlotSpec(e.path(), e.role(), e.weight(), e.minTier(), biggest.sizeX(), biggest.sizeZ(),
                    e.role().equals("decor") ? -1 : biggest.entranceSide()));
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

    /**
     * One building by itself in the open land: its ground is fitted into the terrain, then the blueprint is set.
     *
     * @param middle column of the middle of its footprint; {@code turns} = clockwise quarter turns
     * @param floor  receives the height of its ground; if it holds a height already (not {@link Integer#MIN_VALUE}) that one is kept as long as it is near the natural one
     */
    public static PlacementQueue.Job alone(ServerLevel level, Blueprint bp, BlockPos middle, int turns, BlockState wall, java.util.concurrent.atomic.AtomicInteger floor) {
        return alone(level, bp, middle, turns, wall, floor, false, f -> {});
    }

    /** @param half it was begun on this {@code floor} before and never finished, {@code begun} hears of the floor before the first block is laid */
    public static PlacementQueue.Job alone(ServerLevel level, Blueprint bp, BlockPos middle, int turns, BlockState wall, java.util.concurrent.atomic.AtomicInteger floor,
                                           boolean half, java.util.function.IntConsumer begun) {
        return PlacementQueue.lazy("building alone", () -> {
            Rotation rot = Rotation.values()[turns & 3];
            int sx = BlueprintPlacer.rotatedSizeX(bp, rot), sz = BlueprintPlacer.rotatedSizeZ(bp, rot), x0 = middle.getX() - sx / 2, z0 = middle.getZ() - sz / 2;
            int minY = Math.max(level.getMinBuildHeight(), middle.getY() - 48), top = Math.min(level.getMaxBuildHeight() - 1, middle.getY() + 64);
            BlockPos base = new BlockPos(x0 - MARGIN, 0, z0 - MARGIN);
            Rect rect = Rect.ofSize(MARGIN, MARGIN, sx, sz);
            BlockPos[] sub = new BlockPos[1];
            TerrainPlan terrain = fitRect(level, base, rect, minY, top, sub, floor.get(), half);
            floor.set(terrain.floorY());
            begun.accept(terrain.floorY());
            var placement = BlueprintPlacer.prepare(level, bp, new BlockPos(x0, terrain.floorY(), z0), rot);
            return PlacementQueue.sequence(List.of(
                    half ? PlacementQueue.clearBox(new BlockPos(x0, terrain.floorY() + 1, z0), new BlockPos(x0 + sx - 1, terrain.floorY() + bp.sizeY() - bp.groundLevel() + 2, z0 + sz - 1)) : PlacementQueue.noop(),
                    PlacementQueue.terrain(sub[0], terrain, wall), PlacementQueue.blueprint(placement)));
        });
    }

    /** How gently a field runs out into the land around it. */
    private static final TerrainFitter.Params FIELD = new TerrainFitter.Params(96, 10, 28, 1, 1.2);
    /** Columns a field reaches beyond its edge. */
    public static final int FIELD_EDGE = FIELD.maxBlend() + 2;

    /**
     * Levels a whole piece of land ({@code r} in world columns) with long slopes around it and fells what grows there.
     *
     * @param cover what the ground is covered with, thinning out towards the edge; null = as it is
     * @param floor its height, known when the job has run; whatever is in it before (not MIN_VALUE) is the height that is wanted
     */
    public static PlacementQueue.Job field(ServerLevel level, Rect r, int about, BlockState wall, @org.jetbrains.annotations.Nullable BlockState cover, java.util.concurrent.atomic.AtomicInteger floor) {
        return field(level, r, about, wall, cover, floor, null);
    }

    /** @param quay a harbour: columns of its own buildings (in the world); around them the sea stays as it is, no beach is heaped up before its walls. Null = everywhere the same */
    public static PlacementQueue.Job field(ServerLevel level, Rect r, int about, BlockState wall, @org.jetbrains.annotations.Nullable BlockState cover, java.util.concurrent.atomic.AtomicInteger floor, @org.jetbrains.annotations.Nullable java.util.function.BiPredicate<Integer, Integer> quay) {
        int minY = Math.max(level.getMinBuildHeight(), about - 60), top = Math.min(level.getMaxBuildHeight() - 1, about + 70), sx = r.sizeX() + 2 * FIELD_EDGE, sz = r.sizeZ() + 2 * FIELD_EDGE;
        BlockPos o = new BlockPos(r.minX() - FIELD_EDGE, top, r.minZ() - FIELD_EDGE), base = new BlockPos(o.getX(), 0, o.getZ());
        HeightGrid[] land = new HeightGrid[1];
        java.util.concurrent.CompletableFuture<?>[] drawn = new java.util.concurrent.CompletableFuture<?>[1];
        TerrainPlan[] fitted = new TerrainPlan[1];
        // the ground is read here, the plateau is worked out in the background
        PlacementQueue.Job survey = new PlacementQueue.Job() {
            @Override public boolean step(ServerLevel lvl, int budget) {
                if (drawn[0] == null) {
                    land[0] = TerrainSampler.sample(lvl, o, sx, sz, minY);
                    Footprint fp = new Footprint(FIELD_EDGE, FIELD_EDGE, FIELD_EDGE + r.sizeX() - 1, FIELD_EDGE + r.sizeZ() - 1);
                    int wanted = floor.get();
                    drawn[0] = java.util.concurrent.CompletableFuture.runAsync(() ->
                            fitted[0] = (wanted == Integer.MIN_VALUE ? TerrainFitter.fit(land[0], fp, FIELD) : TerrainFitter.fitWithFloor(land[0], fp, wanted, FIELD)).frayed(base.getX(), base.getZ()));
                    return false;
                }
                if (!drawn[0].isDone()) return false;
                drawn[0].join();
                return true;
            }
            @Override public String describe() { return "surveying the field"; }
        };
        return PlacementQueue.sequence(List.of(survey, PlacementQueue.lazy("field", () -> {
            HeightGrid g = land[0];
            TerrainPlan plan = fitted[0];
            floor.set(plan.floorY());
            List<PlacementQueue.Job> jobs = new ArrayList<>();
            for (int z = 0; z < sz; z += 24) for (int x = 0; x < sx; x += 24) jobs.add(fell(base, g, Rect.ofSize(x, z, Math.min(24, sx - x), Math.min(24, sz - z)), top));
            if (quay == null) jobs.add(PlacementQueue.terrain(base, plan, wall));
            else {
                java.util.Set<Long> sea = new java.util.HashSet<>();
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                for (int z = -1; z <= sz; z++) for (int x = -1; x <= sx; x++) {
                    int wx = base.getX() + x, wz = base.getZ() + z;
                    if (!quay.test(wx, wz) && level.isLoaded(p.set(wx, plan.floorY(), wz)) && level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) sea.add(net.minecraft.world.level.ChunkPos.asLong(wx, wz));
                }
                jobs.add(PlacementQueue.terrain(base, plan, wall, (x, z) -> !sea.contains(net.minecraft.world.level.ChunkPos.asLong(x, z))));
            }
            if (cover != null) for (int z = 0; z < sz; z += 24) for (int x = 0; x < sx; x += 24) jobs.add(cover(base, plan, Rect.ofSize(x, z, Math.min(24, sx - x), Math.min(24, sz - z)), r.sizeX(), r.sizeZ(), cover));
            for (int z = -14; z < sz + 14; z += 48) for (int x = -14; x < sx + 14; x += 48) jobs.add(floatingLeavesCleanup(base.offset(x, 0, z), 64, minY, top));
            return PlacementQueue.sequence(jobs);
        })));
    }

    /**
     * Ground for one building between others: level on {@code floor}, sloping into the land around it wherever {@code allowed} (world columns) says so,
     * trees and hanging leaves taken away.
     */
    public static PlacementQueue.Job plot(ServerLevel level, Rect r, int floor, BlockState wall, java.util.function.BiPredicate<Integer, Integer> allowed) {
        return PlacementQueue.lazy("plot", () -> {
            int minY = Math.max(level.getMinBuildHeight(), floor - 48), top = Math.min(level.getMaxBuildHeight() - 1, floor + 64);
            BlockPos base = new BlockPos(r.minX() - MARGIN, 0, r.minZ() - MARGIN);
            Rect in = Rect.ofSize(MARGIN, MARGIN, r.sizeX(), r.sizeZ());
            BlockPos[] sub = new BlockPos[1];
            TerrainPlan plan = fitRect(level, base, in, minY, top, sub, floor, true);
            return PlacementQueue.sequence(List.of(fell(sub[0], plan.original(), in.expand(2), top), PlacementQueue.terrain(sub[0], plan, wall, allowed),
                    floatingLeavesCleanup(new BlockPos(r.minX() - 10, 0, r.minZ() - 10), Math.max(r.sizeX(), r.sizeZ()) + 20, minY, top)));
        });
    }

    /** Sand (or whatever it is) over a patch of the field; beyond its edge in drifts that become fewer. */
    private static PlacementQueue.Job cover(BlockPos base, TerrainPlan plan, Rect r, int sx, int sz, BlockState with) {
        return PlacementQueue.once("covering the ground", lvl -> {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            boolean loose = with.getBlock() instanceof net.minecraft.world.level.block.FallingBlock;
            for (int z = r.minZ(); z <= r.maxZ(); z++)
                for (int x = r.minX(); x <= r.maxX(); x++) {
                    double dx = Math.max(0, Math.max(FIELD_EDGE - x, x - FIELD_EDGE - sx + 1)), dz = Math.max(0, Math.max(FIELD_EDGE - z, z - FIELD_EDGE - sz + 1));
                    double drift = 0.5 + 0.35 * Math.sin((base.getX() + x) * 0.23 + (base.getZ() + z) * 0.11) + 0.35 * Math.sin((base.getZ() + z) * 0.19 - (base.getX() + x) * 0.07);
                    if (Math.hypot(dx, dz) > 6 + drift * (FIELD_EDGE - 6)) continue;
                    int y = plan.targetHeight(x, z);
                    for (int k = 0; k < 3; k++) {
                        BlockState s = lvl.getBlockState(p.set(base.getX() + x, y - k, base.getZ() + z));
                        if (!s.getFluidState().isEmpty() || !io.github.iixtapout.rebuildrome.terrain.TerrainApplier.isNaturalSurface(s) && !s.is(BlockTags.TERRACOTTA)) break;
                        if (loose && lvl.getBlockState(p.below()).isAir()) break;
                        lvl.setBlock(p, with, Block.UPDATE_CLIENTS);
                    }
                    BlockState plant = lvl.getBlockState(p.set(base.getX() + x, y + 1, base.getZ() + z));
                    if (!plant.isAir() && !plant.blocksMotion() && plant.getFluidState().isEmpty()) {              // meadow flowers do not grow in the desert
                        lvl.setBlock(p.move(0, 1, 0), lvl.getBlockState(p).blocksMotion() || !lvl.getBlockState(p).getFluidState().isEmpty() ? lvl.getBlockState(p) : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        lvl.setBlock(p.move(0, -1, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
        });
    }

    /** Takes trees and bushes off a patch of ground. */
    private static PlacementQueue.Job fell(BlockPos base, HeightGrid g, Rect r, int top) {
        return PlacementQueue.once("felling", lvl -> {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int z = r.minZ(); z <= r.maxZ(); z++)
                for (int x = r.minX(); x <= r.maxX(); x++) {
                    int wx = base.getX() + x, wz = base.getZ() + z;
                    for (int y = Math.min(top, lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz)); y > g.get(x, z); y--) {
                        BlockState s = lvl.getBlockState(p.set(wx, y, wz));
                        if (io.github.iixtapout.rebuildrome.city.TreeFeller.mushroom(s)) io.github.iixtapout.rebuildrome.city.TreeFeller.fell(lvl, p.immutable(), l -> false);
                        else if (s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) lvl.setBlock(p, (lvl.getBlockState(p.above()).isAir() ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
                        else if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(Blocks.CACTUS) || s.is(Blocks.VINE)) lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    for (int y = g.get(x, z); y > g.get(x, z) - 10; y--)     // a lava pool cut open would run over the field
                        if (lvl.getFluidState(p.set(wx, y, wz)).is(net.minecraft.tags.FluidTags.LAVA)) lvl.setBlock(p, (lvl.getBlockState(p.above()).isAir() ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        });
    }

    /** Samples the terrain around {@code rect} now and returns the plan and the world origin of the sub-grid. */
    private static TerrainPlan fitRect(ServerLevel level, BlockPos base, Rect rect, int minY, int top, BlockPos[] subOrigin, int alignTo) {
        return fitRect(level, base, rect, minY, top, subOrigin, alignTo, false);
    }

    /** @param alignTo preferred floor height (plaza level) used if it is within 4 blocks of the natural floor, or in any case if {@code exact} */
    private static TerrainPlan fitRect(ServerLevel level, BlockPos base, Rect rect, int minY, int top, BlockPos[] subOrigin,
                                       int alignTo, boolean exact) {
        Rect area = rect.expand(MARGIN);
        BlockPos o = new BlockPos(base.getX() + area.minX(), top, base.getZ() + area.minZ());
        HeightGrid g = TerrainSampler.sample(level, o, area.sizeX(), area.sizeZ(), minY);
        subOrigin[0] = new BlockPos(o.getX(), 0, o.getZ());
        Footprint fp = new Footprint(MARGIN, MARGIN, MARGIN + rect.sizeX() - 1, MARGIN + rect.sizeZ() - 1);
        TerrainPlan natural = TerrainFitter.fit(g, fp, TERRAIN);
        if (alignTo != Integer.MIN_VALUE && (exact || Math.abs(natural.floorY() - alignTo) <= 4)) {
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

    /** Masonry in front of every bare step around square, streets and houses, rock included – for peoples who build terraces. */
    private static PlacementQueue.Job terraceWalls(BlockPos base, SettlementPlan plan, List<SettlementPlan.Plot> built, int minY, int top,
                                                   io.github.iixtapout.rebuildrome.culture.CultureDefinition.Terrace style) {
        return PlacementQueue.once("terrace walls", lvl -> {
            List<BlockState> courses = resolve(style.courses(), Blocks.STONE_BRICKS);
            BlockState coping = BuiltInRegistries.BLOCK.getOptional(style.coping()).map(Block::defaultBlockState).orElse(courses.getFirst());
            HeightGrid g = TerrainSampler.sample(lvl, new BlockPos(base.getX(), top, base.getZ()), plan.width(), plan.depth(), minY);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (var f : io.github.iixtapout.rebuildrome.settlement.plan.TerraceRules.faces(g, plan, built)) {
                int x = base.getX() + f.x(), z = base.getZ() + f.z();
                BlockState edge = lvl.getBlockState(p.set(x, f.topY(), z));
                if (!f.keepTop() && !io.github.iixtapout.rebuildrome.road.RoadBuilder.natural(edge)) continue;   // something stands here
                for (int y = f.fromY(); y < f.topY(); y++)
                    if (io.github.iixtapout.rebuildrome.road.RoadBuilder.natural(lvl.getBlockState(p.set(x, y, z))))
                        lvl.setBlock(p, courses.get(Math.floorMod(y, courses.size())), Block.UPDATE_CLIENTS);
                if (f.keepTop() || lvl.getBlockState(p.set(x, f.topY() + 1, z)).is(BlockTags.LOGS)) continue;    // street or tree on top
                lvl.setBlock(p.set(x, f.topY(), z), coping, Block.UPDATE_CLIENTS);
                BlockState plant = lvl.getBlockState(p.set(x, f.topY() + 1, z));
                if (!plant.isAir() && !plant.blocksMotion() && plant.getFluidState().isEmpty()) lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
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
            int side = bp == null || plot.spec().entranceSide() < 0 ? -1 : bp.entranceSide();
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
                                              int alignTo, BlockState wall, Works works) {
        int[] lvlOut = new int[1];
        Blueprint bp = blueprintFor(plot, entry, pool, tier, cache, lvlOut);
        if (bp == null) return PlacementQueue.noop();
        int lvl = lvlOut[0];

        BlockPos[] sub = new BlockPos[1];
        int begun = works.open.getOrDefault(plot.index(), UNKNOWN_FLOOR);                          // half of it stands already
        TerrainPlan terrain = fitRect(level, base, plot.footprint(), minY, top, sub, begun == UNKNOWN_FLOOR ? alignTo : begun, begun != UNKNOWN_FLOOR);
        works.open.put(plot.index(), terrain.floorY());
        Rotation rot = Rotation.values()[plot.rotationQuarterTurns() & 3];
        BlockPos anchor = new BlockPos(base.getX() + plot.footprint().minX(), terrain.floorY(), base.getZ() + plot.footprint().minZ());
        BlueprintPlacer.Placement placement = BlueprintPlacer.prepare(level, bp, anchor, rot);
        placed.add(new Placed(plot, bp, rot, lvl, placement));
        Rect f = plot.footprint();
        return PlacementQueue.sequence(List.of(
                begun == UNKNOWN_FLOOR ? PlacementQueue.noop() : PlacementQueue.clearBox(new BlockPos(base.getX() + f.minX(), begun + 1, base.getZ() + f.minZ()),
                        new BlockPos(base.getX() + f.maxX(), begun + bp.sizeY() - bp.groundLevel() + 4, base.getZ() + f.maxZ())),
                PlacementQueue.terrain(sub[0], terrain, wall,
                        (wx, wz) -> {
                            int gx = wx - base.getX(), gz = wz - base.getZ();
                            // own footprint is registered as protected as soon as the job exists – it must still get its foundation
                            return plot.footprint().contains(gx, gz) || !isProtected(protectedRects, gx, gz);
                        }),
                retainingWalls(base, plot.footprint().expand(MARGIN), minY, top, wall, protectedRects),
                PlacementQueue.blueprint(placement),
                PlacementQueue.once("plot stands", l -> works.finished(plot.index(), rot.ordinal(), lvl, terrain.floorY()))));
    }

    private static PlacementQueue.Job plazaJob(ServerLevel level, BlockPos base, Rect plaza, BlueprintPool pool, int minY, int top,
                                               Map<String, Blueprint> cache, java.util.concurrent.atomic.AtomicInteger plazaFloor, BlockState wall, int begun) {
        BlockPos[] sub = new BlockPos[1];
        TerrainPlan terrain = fitRect(level, base, plaza, minY, top, sub, begun, begun != UNKNOWN_FLOOR);
        int floor = terrain.floorY();
        plazaFloor.set(floor);
        List<BlockState> paving = resolve(pool.plazaBlocks(), Blocks.SMOOTH_SANDSTONE);
        List<PlacementQueue.Job> jobs = new ArrayList<>();
        jobs.add(PlacementQueue.terrain(sub[0], terrain, wall));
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
            var gates = io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.gates(plan);
            int steps = (int) (2 * Math.PI * radius * 2);
            for (int i = 0; i < steps; i++) {
                double a = i * 2 * Math.PI / steps;
                int x = plan.centerX() + (int) Math.round(Math.cos(a) * radius);
                int z = plan.centerZ() + (int) Math.round(Math.sin(a) * radius);
                if (x < 0 || z < 0 || x >= plan.width() || z >= plan.depth() || !done.add(((long) x << 32) | (z & 0xffffffffL))) continue;
                if (water != null && water[z * plan.width() + x]) continue;
                // the gatehouses fill the gaps where the main streets cross (see gates)
                if (atGate(gates, x, z)) continue;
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

    private static boolean atGate(List<io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.Exit> gates, int x, int z) {
        for (var g : gates) {
            int across = Math.abs((x - g.x()) * g.dz() + (z - g.z()) * g.dx()), along = Math.abs((x - g.x()) * g.dx() + (z - g.z()) * g.dz());
            if (across < GateBuilder.HALF && along <= 4) return true;
        }
        return false;
    }

    /** A gate on every main street: gatehouse in a ring wall, otherwise a free-standing entrance. */
    private static List<PlacementQueue.Job> gates(BlockPos base, SettlementPlan plan, io.github.iixtapout.rebuildrome.culture.CultureDefinition.Layout layout,
                                            String culture, io.github.iixtapout.rebuildrome.culture.CultureDefinition.Fortification fort, BlueprintPool pool) {
        List<PlacementQueue.Job> jobs = new ArrayList<>();
        BlockState paving = resolve(pool.roadBlocks(), Blocks.GRAVEL).get(0);
        for (var g : io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.gates(plan))
            jobs.add(PlacementQueue.once("gate", lvl -> GateBuilder.build(lvl, base, g, GateBuilder.style(layout, fort, culture), culture, fort, paving)));
        return jobs;
    }

    /** Ring wall and gates as protected areas (3×3 per ring cell, whole gatehouses), so growth never digs into them. */
    private static void protectRing(List<Rect> protectedRects, SettlementPlan plan) {
        int r = io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS;
        for (int i = 0; i < 180; i++) {
            int x = plan.centerX() + (int) Math.round(Math.cos(i * Math.PI / 90) * r), z = plan.centerZ() + (int) Math.round(Math.sin(i * Math.PI / 90) * r);
            protectedRects.add(new Rect(x - 1, z - 1, x + 1, z + 1));
        }
        for (var g : io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.gates(plan)) {
            int hx = g.dx() != 0 ? 3 : GateBuilder.HALF, hz = g.dz() != 0 ? 3 : GateBuilder.HALF;
            protectedRects.add(new Rect(g.x() - hx, g.z() - hz, g.x() + hx, g.z() + hz));
        }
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
        // steps of at most one block: between the lowest (cut only) and the highest (fill only) such profile, so a slope
        // is neither cut into a gorge nor buried under a dam; dams at most MAX_DAM high
        int[] cut = envelope(plan, h, w, d, 1), dam = envelope(plan, h, w, d, -1);
        int worst = 0;
        for (int i = 0; i < h.length; i++) if (plan.roads()[i]) worst = Math.max(worst, dam[i] - h[i]);
        double mix = worst <= 0 ? 0.5 : Math.min(0.5, MAX_DAM / (double) worst);
        for (int i = 0; i < h.length; i++) if (plan.roads()[i]) h[i] = (int) Math.floor(cut[i] + (dam[i] - cut[i]) * mix);
        envelopeInPlace(plan, h, w, d, 1);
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
                        if (!s.isAir() && (y <= ground || !s.blocksMotion() || s.is(BlockTags.LEAVES) || io.github.iixtapout.rebuildrome.city.TreeFeller.trunk(s)))
                            lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    lvl.setBlock(p.set(wx, t, wz), pick(surface, x, z), Block.UPDATE_CLIENTS);
                }
                return next >= cells.size();
            }
            @Override public String describe() { return "streets"; }
        };
    }

    private static final int MAX_DAM = 4;

    /** Nearest profile with steps ≤ 1 below ({@code sign} 1) or above (−1) the given heights. */
    private static int[] envelope(SettlementPlan plan, int[] h, int w, int d, int sign) {
        int[] e = h.clone();
        envelopeInPlace(plan, e, w, d, sign);
        return e;
    }

    private static void envelopeInPlace(SettlementPlan plan, int[] e, int w, int d, int sign) {
        int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        boolean changed = true;
        for (int pass = 0; pass < 200 && changed; pass++) {
            changed = false;
            for (int n = 0; n < w * d; n++) {
                int i = pass % 2 == 0 ? n : w * d - 1 - n, x = i % w, z = i / w;
                if (!plan.isRoad(x, z)) continue;
                for (int[] o : nb) {
                    if (!plan.isRoad(x + o[0], z + o[1])) continue;
                    int lim = e[(z + o[1]) * w + x + o[0]] + sign;
                    if (sign > 0 ? e[i] > lim : e[i] < lim) { e[i] = lim; changed = true; }
                }
            }
        }
    }

    /**
     * Banks beside the outer main streets (no plots there): slopes of one block per block instead of vertical faces where
     * the street runs in a cutting or on a dam. Only natural ground is moved.
     */
    private static PlacementQueue.Job banks(BlockPos base, SettlementPlan plan, int minY, int top) {
        return PlacementQueue.once("street banks", lvl -> {
            HeightGrid g = TerrainSampler.sample(lvl, new BlockPos(base.getX(), top, base.getZ()), plan.width(), plan.depth(), minY);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int[] dir : new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}})
                for (int i = 34; ; i++) {
                    int x = plan.centerX() + dir[0] * i, z = plan.centerZ() + dir[1] * i;
                    if (!plan.isRoad(x, z)) break;
                    int street = g.get(x, z);
                    for (int side = -1; side <= 1; side += 2)
                        for (int k = 2; k <= 9; k++) {
                            int bx = x + dir[1] * k * side, bz = z + dir[0] * k * side;
                            if (!g.contains(bx, bz) || plan.isRoad(bx, bz) || plan.plaza().expand(1).contains(bx, bz)
                                    || plan.plots().stream().anyMatch(q -> q.footprint().expand(1).contains(bx, bz))) break;
                            int ground = g.get(bx, bz), hi = street + k - 1, lo = street - k + 1;
                            if (ground <= hi && ground >= lo) break;       // natural slope reached
                            int wx = base.getX() + bx, wz = base.getZ() + bz;
                            BlockState turf = lvl.getBlockState(p.set(wx, ground, wz));
                            if (!io.github.iixtapout.rebuildrome.road.RoadBuilder.natural(turf)) break;
                            if (!lvl.getFluidState(p.set(wx, ground + 1, wz)).isEmpty()) break;
                            for (int y = ground; y > hi; y--) lvl.setBlock(p.set(wx, y, wz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                            for (int y = ground; y < lo; y++) lvl.setBlock(p.set(wx, y, wz), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                            int now = Math.max(lo, Math.min(hi, ground));
                            for (int y = ground + 1; y <= ground + 2; y++) {   // plants that lost their ground
                                BlockState s = lvl.getBlockState(p.set(wx, y, wz));
                                if (y > now && !s.isAir() && !s.blocksMotion() && s.getFluidState().isEmpty()) lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                            }
                            BlockState cover = turf.is(Blocks.GRASS_BLOCK) || turf.is(BlockTags.SAND) || turf.is(BlockTags.DIRT) || turf.is(BlockTags.TERRACOTTA) ? turf : null;
                            if (cover != null) lvl.setBlock(p.set(wx, now, wz), cover, Block.UPDATE_CLIENTS);
                        }
                }
        });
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
     * Earthworks and squares cut trees off at the foot: what is left of the trunk hangs in the air. Removes every group of
     * logs that touches nothing but leaves and air (beams of buildings always touch a wall or another block).
     */
    private static int removeHangingTrunks(ServerLevel lvl, it.unimi.dsi.fastutil.longs.LongOpenHashSet logs, it.unimi.dsi.fastutil.longs.LongArrayList order, long end, BlockPos base, int size, int minY, int top) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int removed = 0;
        while (!order.isEmpty() && System.nanoTime() < end) {
            long first = order.removeLong(order.size() - 1);
            if (!logs.remove(first)) continue;                           // belongs to a tree looked at already
            var group = new it.unimi.dsi.fastutil.longs.LongArrayList();
            group.add(first);
            boolean held = false;
            for (int i = 0; i < group.size(); i++) {
                long at = group.getLong(i);
                int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
                // a tree that leaves the area cannot be judged from here
                if (x <= base.getX() || z <= base.getZ() || x >= base.getX() + size - 1 || z >= base.getZ() + size - 1 || y <= minY || y >= top) held = true;
                for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    long n = BlockPos.asLong(x + dx, y + dy, z + dz);
                    if ((x + dx >> 4 != x >> 4 || z + dz >> 4 != z >> 4) && !io.github.iixtapout.rebuildrome.core.Chunks.readyAt(lvl, x + dx, z + dz)) { held = true; continue; }
                    if (logs.remove(n)) group.add(n);
                    else if (!held && Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1) {
                        BlockState s = lvl.getBlockState(p.set(x + dx, y + dy, z + dz));
                        held = s.blocksMotion() && !s.is(BlockTags.LEAVES) && !io.github.iixtapout.rebuildrome.city.TreeFeller.trunk(s) && !s.is(Blocks.BEE_NEST) && !s.is(Blocks.COCOA) && !s.is(Blocks.BAMBOO);
                    }
                }
            }
            if (held) continue;
            for (long at : group) lvl.setBlock(p.set(at), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            removed += group.size();
        }
        return removed;
    }

    /**
     * Earthworks remove tree trunks without neighbour updates, so natural leaves would keep floating.
     * Removes natural (non-persistent) leaves without any log within 5 blocks.
     */
    public static PlacementQueue.Job floatingLeavesCleanup(BlockPos base, int size, int minY, int top) {
        return new PlacementQueue.Job() {
            /** Columns and milliseconds per tick: a whole town at once, or a piece of dense forest, stops the game for a second. */
            private static final int COLUMNS = 700, MILLIS = 12;
            private final it.unimi.dsi.fastutil.longs.LongOpenHashSet logs = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            private final it.unimi.dsi.fastutil.longs.LongArrayList order = new it.unimi.dsi.fastutil.longs.LongArrayList();
            private int column, removed;
            private boolean trunks;

            @Override
            public boolean step(ServerLevel lvl, int budget) {
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
                int total = size * size, until = Math.min(total, column + COLUMNS);
                long end = System.nanoTime() + MILLIS * 1_000_000L;
                for (; column < until; column++) {
                    if (System.nanoTime() > end) return false;
                    int wx = base.getX() + column % size, wz = base.getZ() + column / size;
                    if (!io.github.iixtapout.rebuildrome.core.Chunks.readyAt(lvl, wx, wz)) continue;          // land nobody has loaded: asking for it would stop the game until it is made
                    int high = Math.min(top, lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz));
                    for (int y = minY; y <= high; y++) {
                        BlockState s = lvl.getBlockState(p.set(wx, y, wz));
                        if (s.isAir()) continue;
                        if (!trunks) {
                            if (io.github.iixtapout.rebuildrome.city.TreeFeller.trunk(s) && logs.add(p.asLong())) order.add(p.asLong());
                            continue;
                        }
                        if (s.is(Blocks.BAMBOO)) {                       // cut off at the foot: from the bottom up the whole cane goes
                            BlockState foot = lvl.getBlockState(q.set(wx, y - 1, wz));
                            if (!foot.is(Blocks.BAMBOO) && !foot.is(BlockTags.BAMBOO_PLANTABLE_ON)) { lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); removed++; }
                            continue;
                        }
                        if (!s.is(BlockTags.LEAVES) || !s.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                                || s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) continue;
                        if (!supported(lvl, q, wx, y, wz)) { lvl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); removed++; }
                    }
                }
                if (column < total) return false;
                if (trunks) {
                    RebuildRome.LOGGER.debug("Removed {} floating logs, canes and leaves", removed);
                    return true;
                }
                removed += removeHangingTrunks(lvl, logs, order, end, base, size, minY, top);
                if (!order.isEmpty()) return false;
                trunks = true;
                column = 0;
                return false;
            }

            private boolean supported(ServerLevel lvl, BlockPos.MutableBlockPos q, int wx, int y, int wz) {
                for (int k = 0; k < 4; k++) {                             // a trunk may stand in land that is not loaded: the leaf stays
                    int nx = wx + (k % 2 == 0 ? -5 : 5), nz = wz + (k < 2 ? -5 : 5);
                    if ((nx >> 4 != wx >> 4 || nz >> 4 != wz >> 4) && !io.github.iixtapout.rebuildrome.core.Chunks.readyAt(lvl, nx, nz)) return true;
                }
                for (int dy : new int[]{0, -1, 1, -2, 2, -3, 3, -4, 4, -5, 5})                  // most trunks are close by: from the middle outwards
                    for (int dz = -5; dz <= 5; dz++)
                        for (int dx = -5; dx <= 5; dx++) if (lvl.getBlockState(q.set(wx + dx, y + dy, wz + dz)).is(BlockTags.LOGS)) return true;
                return false;
            }

            @Override public String describe() { return "floating leaves cleanup"; }
        };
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
