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
            case PLAN -> 0.3 * land();
            case CITY -> city != null && CityService.works(city) != null ? 0.3 + 0.4 * CityService.works(city).progress() : 0.3;
            case HOUSES -> 0.7 + 0.28 * city.lots.values().stream().filter(l -> l == CityState.Lot.BUILT).count() / Math.max(1, city.plan.lots.size());
            case PEOPLE -> 0.98;
            case SEARCH, LAND -> 0.82;
            case WONDER -> 0.85;
            case DONE -> 1;
        };
    }

    /** Share of the land that is there: in a world nobody has seen yet that takes longest. */
    private double land() {
        int r = c.definition().radius() + CityService.AROUND, n = 0, all = 0;
        for (int z = c.site.getZ() - r; z <= c.site.getZ() + r; z += 32) for (int x = c.site.getX() - r; x <= c.site.getX() + r; x += 32) { all++; if (Chunks.readyAt(level, x, z)) n++; }
        return n / (double) all;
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
                if (city == null) city = CityState.get(level).cities().stream().filter(x -> x.people.equals(d.people()) && x.groma.equals(c.site)).findFirst().orElse(null);
                if (city != null) { step = Step.CITY; return; }
                if (asked && CityService.draft(c.site) != null) return;             // a draft nobody answered is given up after some minutes: once more then
                asked = true;
                CityService.propose(level, c.site, d.radius(), 0, -1, d.people(), (draft, plan) -> {
                    boolean palace = plan != null && d.palace().isEmpty() || plan != null && plan.plan.lots.stream().anyMatch(l -> l.wish().id().equals(d.palace()) && !l.wish().site().outside());
                    if (!palace || plan.plan.wall.gates().size() < 2 || plan.plan.lots.size() < (d.town() ? CapitalRules.TOWN_LOTS : CapitalRules.LOTS)) {
                        RebuildRome.LOGGER.info("[Capital] {} does not fit at {}: {} buildings, palace {}", d.name(), c.site.toShortString(), plan == null ? 0 : plan.plan.lots.size(), palace);
                        if (plan != null) CityState.get(level).remove(plan);
                        CapitalService.elsewhere(level, c);
                    } else {
                        city = plan;
                        int h = 1, inside = 0;
                        for (var l : plan.plan.lots) if (!l.wish().site().outside()) { h = h * 31 + (l.wish().id() + l.rect() + l.turns() + l.level()).hashCode(); inside++; }
                        RebuildRome.LOGGER.info("[Capital] plan of {}: {} lots, {} inside the walls: {}", d.name(), plan.plan.lots.size(), inside, Integer.toHexString(h));       // in the drawn world the same whatever the seed
                        var core = CityCatalog.INSTANCE.core(d.people());
                        var missing = core == null ? List.of() : core.missing(plan.plan.lots.stream().map(l -> l.wish().id()).toList());
                        if (!missing.isEmpty()) RebuildRome.LOGGER.warn("[Capital] {}: no room for {}", d.name(), missing);
                    }
                });
            }
            case CITY -> {
                CityService.keepLoaded(level, city);
                if ((city.walled || !d.walls() && city.opened >= 5) && !city.working) step = Step.HOUSES;
                else if (CityService.works(city) == null) CityService.carryOut(level, city, 5, d.walls());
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
                if (d.wonder().pieces().isEmpty()) { c.wonderBuilt = true; CapitalState.get(level).setDirty(); step = Step.DONE; return; }
                if (city == null && c.settlement != null) city = CityState.get(level).of(c.settlement);
                var within = city == null ? null : d.wonderIn(city.plan);
                if (within != null) {                                            // the Acropolis: built together with the city, only its place is noted
                    c.wonder = new BlockPos(city.x0 + within.rect().centerX(), within.level() + 1, city.z0 + within.rect().centerZ());
                    c.wonderTurns = within.turns();
                    c.wonderBuilt = true;
                    CapitalState.get(level).setDirty();
                    CapitalService.wonderStands(level, c);
                    step = Step.DONE;
                    return;
                }
                if (c.wonder != null) { step = Step.LAND; return; }
                for (var w : io.github.iixtapout.rebuildrome.mare.MareWorld.is(level) ? io.github.iixtapout.rebuildrome.mare.MareWorld.wonders() : List.<io.github.iixtapout.rebuildrome.mare.MareWorld.Wonder>of())
                    if (w.town().equals(d.town() ? d.id() : d.drawn().plan())) {                 // chosen by hand, the same in every world
                        c.wonder = new BlockPos(w.x(), d.wonder().shore() ? level.getSeaLevel() : (int) io.github.iixtapout.rebuildrome.mare.MareWorld.map().surface(w.x(), w.z()) + 1, w.z());
                        c.wonderTurns = w.turns();
                        CapitalState.get(level).setDirty();
                        step = Step.LAND;
                        return;
                    }
                if (search == null) {
                    var avoid = CapitalService.avoid(level, CapitalState.get(level), c);
                    int reach = d.radius() + CityService.AROUND;
                    if (city != null && io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) {      // laid out by hand: the harbour lies right by its town, only the yards outside the walls are in the way
                        reach = d.radius() + 12;
                        for (var l : city.plan.lots) if (l.wish().site().outside()) avoid.add(new CapitalSites.Avoid(city.x0 + l.rect().centerX(), city.z0 + l.rect().centerZ(), 18));
                    }
                    int from = reach;
                    search = CompletableFuture.supplyAsync(() -> CapitalSites.wonder(CapitalSites.World.of(level), d, c.site, from, avoid), io.github.iixtapout.rebuildrome.core.Surveyor.thread());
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
        for (var a : city.plan.arches) jobs.add(PlacementQueue.lazy("arch " + a.id(), () -> arch(a)));
        for (int i : order) {
            CityCatalog.Building b = all.get(city.plan.lots.get(i).wish().id());
            if (b == null) continue;
            int lv = Math.max(c.definition().home() ? 3 : 2, 5 - (far(i) > city.radius * 0.45 ? 1 : 0) - (far(i) > city.radius * 0.75 ? 1 : 0) - (i % 3 == 0 ? 1 : 0));
            jobs.add(PlacementQueue.lazy("capital " + b.entry().path(), () -> {
                var job = CityService.building(level, city, i, b, lv);
                return job == null ? PlacementQueue.noop() : job;
            }));
            jobs.add(PlacementQueue.once("capital lot " + i, l -> {
                city.lots.put(i, CityState.Lot.BUILT);
                CityState.get(l).setDirty();
            }));
        }
        if (c.definition().home()) {
            jobs.add(PlacementQueue.lazy("avenues", () -> io.github.iixtapout.rebuildrome.city.Avenue.plant(level, city)));
            jobs.add(PlacementQueue.lazy("green", () -> CityService.evergreen(city)));
        } else if (!city.plan.promenades.isEmpty()) jobs.add(PlacementQueue.lazy("avenues", () -> io.github.iixtapout.rebuildrome.city.Avenue.plant(level, city)));
        jobs.add(PlacementQueue.snow(c.site, city.radius + 40));
        jobs.add(PlacementQueue.once("light", l -> PlacementQueue.submit(l, PlacementQueue.light(c.site, city.radius + 40))));
        return PlacementQueue.sequence(jobs);
    }

    /** A gate of honour across a main street, standing on its paving. */
    private PlacementQueue.Job arch(io.github.iixtapout.rebuildrome.city.plan.CityPlan.Arch a) {
        var bp = BlueprintLocator.load(CityCatalog.INSTANCE.path(a.id()) + ".blueprint");
        if (bp.isEmpty()) return PlacementQueue.noop();
        var b = bp.get();
        var rot = net.minecraft.world.level.block.Rotation.values()[a.side() - 2 & 3];
        int sx = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.rotatedSizeX(b, rot), sz = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.rotatedSizeZ(b, rot);
        BlockPos corner = new BlockPos(city.x0 + a.x() - sx / 2, a.level(), city.z0 + a.z() - sz / 2);
        return PlacementQueue.blueprint(io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.prepare(level, b, corner, rot));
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
        // 0 = the land, n = the n-th piece: goes on where it stopped when the world was left in the middle of it
        if (c.pieces.length != d.wonder().pieces().size() + 1) { c.pieces = new int[d.wonder().pieces().size() + 1]; java.util.Arrays.fill(c.pieces, Integer.MIN_VALUE); c.piecesDone = 0; }
        boolean levelled = c.pieces[0] != Integer.MIN_VALUE;
        if (levelled) floor.set(c.pieces[0]);
        io.github.iixtapout.rebuildrome.settlement.plan.Rect land = null;                  // one plateau for everything that keeps to one height
        List<io.github.iixtapout.rebuildrome.settlement.plan.Rect> built = new java.util.ArrayList<>();
        for (CapitalDefinition.Piece p : d.wonder().pieces()) {
            var bp = BlueprintLocator.load(p.path() + ".blueprint");
            if (bp.isEmpty() || !p.level() && land != null) continue;
            boolean turned = (p.turns() + c.wonderTurns & 1) == 1;
            int[] off = turned(p);
            int sx = turned ? bp.get().sizeZ() : bp.get().sizeX(), sz = turned ? bp.get().sizeX() : bp.get().sizeZ();
            var r = io.github.iixtapout.rebuildrome.settlement.plan.Rect.ofSize(c.wonder.getX() + off[0] - sx / 2 - 5, c.wonder.getZ() + off[1] - sz / 2 - 5, sx + 10, sz + 10);
            built.add(r.expand(-5));
            land = land == null ? r : new io.github.iixtapout.rebuildrome.settlement.plan.Rect(Math.min(land.minX(), r.minX()), Math.min(land.minZ(), r.minZ()), Math.max(land.maxX(), r.maxX()), Math.max(land.maxZ(), r.maxZ()));
        }
        if (land != null && !levelled) {
            Block sand = d.wonder().ground().isEmpty() ? null : BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(d.wonder().ground())).orElse(null);
            jobs.add(SettlementBuilder.field(level, land, c.wonder.getY(), wall, sand == null ? null : sand.defaultBlockState(), floor, d.wonder().shore() ? (x, z) -> built.stream().anyMatch(r -> r.contains(x, z)) : null));
            jobs.add(PlacementQueue.once("height of the wonder", l -> { c.wonder = c.wonder.atY(floor.get() + 1); c.pieces[0] = floor.get(); CapitalState.get(l).setDirty(); }));
        }
        for (int i = 0; i < d.wonder().pieces().size(); i++) {
            CapitalDefinition.Piece p = d.wonder().pieces().get(i);
            int n = i + 1;
            if (n <= c.piecesDone) continue;
            var bp = BlueprintLocator.load(p.path() + ".blueprint");
            if (bp.isEmpty()) { RebuildRome.LOGGER.error("[Capital] wonder piece missing: {}", p.path()); continue; }
            boolean half = c.pieces[n] != Integer.MIN_VALUE;
            AtomicInteger own = half ? new AtomicInteger(c.pieces[n]) : p.level() || i == 0 ? floor : new AtomicInteger(Integer.MIN_VALUE);
            jobs.add(PlacementQueue.lazy("wonder " + p.path(), () -> {
                int[] off = turned(p);
                int x = c.wonder.getX() + off[0], z = c.wonder.getZ() + off[1];
                return SettlementBuilder.alone(level, bp.get(), new BlockPos(x, RoadService.realColumn(level, x, z)[0], z), p.turns() + c.wonderTurns, wall, own, half, f -> { c.pieces[n] = f; CapitalState.get(level).setDirty(); });
            }));
            jobs.add(PlacementQueue.once("piece of the wonder", l -> { c.piecesDone = n; CapitalState.get(l).setDirty(); }));
        }
        if (d.wonder().shore()) jobs.add(PlacementQueue.lazy("channel", () -> HarbourChannel.dig(c.wonder, CapitalSites.FRONT[c.wonderTurns & 3], d.wonder().mouth(), wall)));
        jobs.add(PlacementQueue.snow(c.wonder, d.wonder().reach() + SettlementBuilder.FIELD_EDGE));
        jobs.add(PlacementQueue.once("light", l -> PlacementQueue.submit(l, PlacementQueue.light(c.wonder, d.wonder().reach() + SettlementBuilder.FIELD_EDGE))));
        return PlacementQueue.sequence(jobs);
    }
}
