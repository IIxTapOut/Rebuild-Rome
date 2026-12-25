package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Phase;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/** Builds one capital step by step: plan, ground with streets and wall, houses, people, then the wonder. Can go on after a restart. */
final class CapitalWorks {
    private enum Step { PLAN, CITY, HOUSES, PEOPLE, SEARCH, LAND, WONDER, DONE }

    private final ServerLevel level;
    private final Capital c;
    private Step step;
    private CityState.City city;
    private boolean asked;
    private PlacementQueue.Ticket ticket;
    private CompletableFuture<CapitalSites.Spot> search;
    private int waited;

    boolean of(Capital other) { return c == other; }

    CapitalWorks(ServerLevel level, Capital c) {
        this.level = level;
        this.c = c;
        step = c.phase == Phase.STANDING ? Step.SEARCH : Step.PLAN;
    }

    double progress() {
        return switch (step) {
            case PLAN -> 0.05;
            case CITY -> city != null && CityService.works(city) != null ? 0.1 + 0.5 * CityService.works(city).progress() : 0.1;
            case HOUSES -> 0.6;
            case PEOPLE -> 0.8;
            case SEARCH, LAND -> 0.82;
            case WONDER -> 0.85;
            case DONE -> 1;
        };
    }

    void tick() {
        long t = System.nanoTime();
        Step was = step;
        work();
        long ms = (System.nanoTime() - t) / 1_000_000;
        if (ms > 120) RebuildRome.LOGGER.debug("[Capital] step {} took {} ms in one tick", was, ms);
    }

    private void work() {
        CapitalDefinition d = c.definition();
        if (d == null) return;
        switch (step) {
            case PLAN -> {
                if (city == null) city = CityState.get(level).cities().stream().filter(x -> x.people.equals(c.culture) && x.groma.equals(c.site)).findFirst().orElse(null);
                if (city != null) { step = Step.CITY; return; }
                if (asked && CityService.draft(c.site) != null) return;             // a draft nobody answered is given up after some minutes: once more then
                asked = true;
                CityService.propose(level, c.site, d.radius(), 0, -1, c.culture, (draft, plan) -> {
                    boolean palace = plan != null && plan.plan.lots.stream().anyMatch(l -> l.wish().id().equals(d.palace()) && !l.wish().site().outside());
                    if (!palace || plan.plan.wall.gates().size() < 2 || plan.plan.lots.size() < CapitalRules.LOTS) {
                        RebuildRome.LOGGER.info("[Capital] {} does not fit at {}: {} buildings, palace {}", d.name(), c.site.toShortString(), plan == null ? 0 : plan.plan.lots.size(), palace);
                        if (plan != null) CityState.get(level).remove(plan);
                        CapitalService.elsewhere(level, c);
                    } else city = plan;
                });
            }
            case CITY -> {
                CityService.keepLoaded(level, city);
                if (city.walled && !city.working) step = Step.HOUSES;
                else if (CityService.works(city) == null) CityService.carryOut(level, city, 5, true);
            }
            case HOUSES -> {
                CityService.keepLoaded(level, city);
                if (ticket == null) ticket = PlacementQueue.submit(level, houses());
                else if (ticket.isDone()) step = Step.PEOPLE;
            }
            case PEOPLE -> {
                CityService.keepLoaded(level, city);
                if (++waited < 3) return;                                        // doors, light and water have settled
                CapitalService.complete(level, c, city);
                ticket = null;
                step = Step.SEARCH;
            }
            case SEARCH -> {
                if (c.wonder != null) { step = Step.LAND; return; }
                if (search == null) {
                    var avoid = CapitalService.avoid(level, CapitalState.get(level), c);
                    int reach = d.radius() + CityService.AROUND;
                    search = CompletableFuture.supplyAsync(() -> CapitalSites.wonder(CapitalSites.World.of(level), d, c.site, reach, avoid), io.github.iixtapout.rebuildrome.core.Surveyor.thread());
                    return;
                }
                if (!search.isDone()) return;
                CapitalSites.Spot spot = search.join();
                if (spot != null) { c.wonder = spot.at(); c.wonderTurns = spot.turns(); }
                else { c.wonderBuilt = true; step = Step.DONE; RebuildRome.LOGGER.warn("[Capital] no land for the wonder of {}", d.name()); }
                CapitalState.get(level).setDirty();
            }
            case LAND -> {
                int r = around(d), x = c.wonder.getX(), z = c.wonder.getZ();
                CityService.keepLoaded(level, x - r, z - r, 2 * r + 1, 2 * r + 1);
                if (Chunks.ready(level, x - r, z - r, x + r, z + r)) step = Step.WONDER;
            }
            case WONDER -> {
                int r = around(d);
                CityService.keepLoaded(level, c.wonder.getX() - r, c.wonder.getZ() - r, 2 * r + 1, 2 * r + 1);
                if (ticket == null) ticket = PlacementQueue.submit(level, wonder(d));
                else if (ticket.isDone()) {
                    c.wonderBuilt = true;
                    CapitalState.get(level).setDirty();
                    CapitalService.wonderStands(level, c);
                    step = Step.DONE;
                }
            }
            case DONE -> { }
        }
    }

    /** Columns around the middle of the wonder that the works touch. */
    private static int around(CapitalDefinition d) {
        return Math.max(d.wonder().reach() + SettlementBuilder.FIELD_EDGE + 18, d.wonder().shore() ? d.wonder().mouth() + HarbourChannel.LONGEST + 12 : 0);
    }

    /** Column offset of a piece after the whole wonder has been turned. */
    private int[] turned(CapitalDefinition.Piece p) {
        int[] f = CapitalSites.FRONT[c.wonderTurns & 3];                         // where +z goes; +x goes to (fz, −fx)
        return new int[]{p.dx() * f[1] + p.dz() * f[0], -p.dx() * f[0] + p.dz() * f[1]};
    }

    /** All buildings, the ones in the middle finest and first. */
    private PlacementQueue.Job houses() {
        var all = CityCatalog.INSTANCE.buildings().join();
        List<PlacementQueue.Job> jobs = new java.util.ArrayList<>();
        var order = new java.util.ArrayList<Integer>();
        for (int i = 0; i < city.plan.lots.size(); i++) if (city.lot(i) != CityState.Lot.BUILT) order.add(i);
        order.sort(java.util.Comparator.comparingDouble(this::far));
        for (int i : order) {
            CityCatalog.Building b = all.get(city.plan.lots.get(i).wish().id());
            if (b == null) continue;
            int lv = Math.max(2, 5 - (far(i) > city.radius * 0.45 ? 1 : 0) - (far(i) > city.radius * 0.75 ? 1 : 0) - (i % 3 == 0 ? 1 : 0));
            jobs.add(PlacementQueue.lazy("capital " + b.entry().path(), () -> {
                var job = CityService.building(level, city, i, b, lv);
                return job == null ? PlacementQueue.noop() : job;
            }));
            jobs.add(PlacementQueue.once("capital lot " + i, l -> {
                city.lots.put(i, CityState.Lot.BUILT);
                CityState.get(l).setDirty();
            }));
        }
        jobs.add(PlacementQueue.snow(c.site, city.radius + 40));
        jobs.add(PlacementQueue.once("light", l -> PlacementQueue.submit(l, PlacementQueue.light(c.site, city.radius + 40))));
        return PlacementQueue.sequence(jobs);
    }

    private double far(int i) {
        var r = city.plan.lots.get(i).rect();
        return Math.hypot(r.centerX() - city.plan.cx, r.centerZ() - city.plan.cz);
    }

    private PlacementQueue.Job wonder(CapitalDefinition d) {
        BlockState wall = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, c.culture)).flatMap(x -> BuiltInRegistries.BLOCK.getOptional(x.foundationBlock()))
                .map(Block::defaultBlockState).orElse(Blocks.SANDSTONE.defaultBlockState());
        List<PlacementQueue.Job> jobs = new java.util.ArrayList<>();
        AtomicInteger floor = new AtomicInteger(d.wonder().shore() ? c.wonder.getY() - 1 : Integer.MIN_VALUE);          // a harbour lies on the level of the sea
        io.github.iixtapout.rebuildrome.settlement.plan.Rect land = null;                  // one plateau for everything that keeps to one height
        for (CapitalDefinition.Piece p : d.wonder().pieces()) {
            var bp = BlueprintLocator.load(p.path() + ".blueprint");
            if (bp.isEmpty() || !p.level() && land != null) continue;
            boolean turned = (p.turns() + c.wonderTurns & 1) == 1;
            int[] off = turned(p);
            int sx = turned ? bp.get().sizeZ() : bp.get().sizeX(), sz = turned ? bp.get().sizeX() : bp.get().sizeZ();
            var r = io.github.iixtapout.rebuildrome.settlement.plan.Rect.ofSize(c.wonder.getX() + off[0] - sx / 2 - 5, c.wonder.getZ() + off[1] - sz / 2 - 5, sx + 10, sz + 10);
            land = land == null ? r : new io.github.iixtapout.rebuildrome.settlement.plan.Rect(Math.min(land.minX(), r.minX()), Math.min(land.minZ(), r.minZ()), Math.max(land.maxX(), r.maxX()), Math.max(land.maxZ(), r.maxZ()));
        }
        if (land != null) {
            Block sand = d.wonder().ground().isEmpty() ? null : BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(d.wonder().ground())).orElse(null);
            jobs.add(SettlementBuilder.field(level, land, c.wonder.getY(), wall, sand == null ? null : sand.defaultBlockState(), floor));
            jobs.add(PlacementQueue.once("height of the wonder", l -> { c.wonder = c.wonder.atY(floor.get() + 1); CapitalState.get(l).setDirty(); }));
        }
        for (CapitalDefinition.Piece p : d.wonder().pieces()) {
            var bp = BlueprintLocator.load(p.path() + ".blueprint");
            if (bp.isEmpty()) { RebuildRome.LOGGER.error("[Capital] wonder piece missing: {}", p.path()); continue; }
            AtomicInteger own = p.level() || p == d.wonder().pieces().getFirst() ? floor : new AtomicInteger(Integer.MIN_VALUE);
            jobs.add(PlacementQueue.lazy("wonder " + p.path(), () -> {
                int[] off = turned(p);
                int x = c.wonder.getX() + off[0], z = c.wonder.getZ() + off[1];
                return SettlementBuilder.alone(level, bp.get(), new BlockPos(x, RoadService.realColumn(level, x, z)[0], z), p.turns() + c.wonderTurns, wall, own);
            }));
        }
        if (d.wonder().shore()) jobs.add(PlacementQueue.lazy("channel", () -> HarbourChannel.dig(c.wonder, CapitalSites.FRONT[c.wonderTurns & 3], d.wonder().mouth(), wall)));
        jobs.add(PlacementQueue.snow(c.wonder, d.wonder().reach() + SettlementBuilder.FIELD_EDGE));
        jobs.add(PlacementQueue.once("light", l -> PlacementQueue.submit(l, PlacementQueue.light(c.wonder, d.wonder().reach() + SettlementBuilder.FIELD_EDGE))));
        return PlacementQueue.sequence(jobs);
    }
}
