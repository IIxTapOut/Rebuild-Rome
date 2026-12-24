package io.github.iixtapout.rebuildrome.settlement.plan;

import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GridPlannerTest {
    private static final List<PlotSpec> LANDMARKS = List.of(
            new PlotSpec("fundamentals/townhall", "townhall", 1, 1, 33, 27),
            new PlotSpec("decorations/structures/temple_of_zeus", "temple", 1, 1, 20, 26));
    private static final List<PlotSpec> BUILDINGS = List.of(
            new PlotSpec("fundamentals/residence", "residential", 6, 1, 17, 18),
            new PlotSpec("fundamentals/villa", "residential", 2, 1, 14, 18),
            new PlotSpec("fundamentals/restaurant", "craft", 1, 1, 11, 19),
            new PlotSpec("military/barracks", "military", 1, 2, 30, 30));
    private static final List<PlotSpec> FILLERS = List.of(
            new PlotSpec("decorations/parks/small_park1", "decor", 1, 1, 8, 11),
            new PlotSpec("decorations/parks/well", "decor", 1, 1, 7, 7),
            new PlotSpec("decorations/parks/trees", "decor", 1, 1, 3, 7));
    private static final int N = 140;

    private static SettlementPlan plan(HeightGrid g, long seed) {
        return GridPlanner.plan(g, N / 2, N / 2, LANDMARKS, BUILDINGS, FILLERS, GridPlanner.Params.DEFAULT, seed);
    }

    @Test
    void plotsNeverOverlapEachOtherRoadsOrPlaza() {
        SettlementPlan p = plan(HeightGrid.of(N, N, (x, z) -> 64), 42);
        long buildings = p.plots().stream().filter(pl -> !pl.spec().role().equals("decor")).count();
        System.out.println("[GridPlannerTest] buildings: " + buildings + ", total plots: " + p.plots().size());
        assertTrue(buildings >= 10, "too few buildings: " + buildings);
        for (var a : p.plots()) {
            assertFalse(a.footprint().intersects(p.plaza()), "plot on plaza");
            for (int z = a.footprint().minZ(); z <= a.footprint().maxZ(); z++)
                for (int x = a.footprint().minX(); x <= a.footprint().maxX(); x++)
                    assertFalse(p.isRoad(x, z), "plot on road at " + x + "," + z);
            for (var b : p.plots())
                if (a != b) assertFalse(a.footprint().intersects(b.footprint()), "plots overlap");
        }
    }

    @Test
    void landmarksArePlacedNextToThePlaza() {
        SettlementPlan p = plan(HeightGrid.of(N, N, (x, z) -> 64), 7);
        long landmarks = p.plots().stream().filter(SettlementPlan.Plot::landmark).count();
        assertEquals(2, landmarks);
        for (var plot : p.plots().stream().filter(SettlementPlan.Plot::landmark).toList()) {
            assertTrue(plot.footprint().expand(3).intersects(p.plaza()), "landmark not at plaza");
        }
    }

    @Test
    void everyPlotFacesAStreetOrThePlaza() {
        SettlementPlan p = plan(HeightGrid.of(N, N, (x, z) -> 64), 3);
        for (var plot : p.plots()) {
            var f = plot.footprint().expand(2);
            if (plot.spec().role().equals("decor")) continue; // decorations need no street access
            boolean facing = f.intersects(p.plaza());
            for (int z = f.minZ(); z <= f.maxZ() && !facing; z++)
                for (int x = f.minX(); x <= f.maxX() && !facing; x++)
                    facing = p.isRoad(x, z);
            assertTrue(facing, "plot " + plot.index() + " has no street access");
        }
    }

    @Test
    void steepGroundIsAvoided() {
        // East half is a steep slope: plots there must not exceed the allowed height span.
        HeightGrid g = HeightGrid.of(N, N, (x, z) -> x < N / 2 + 10 ? 64 : 64 + (x - N / 2 - 10) * 2);
        SettlementPlan p = plan(g, 11);
        for (var plot : p.plots()) {
            var r = plot.footprint();
            int span = io.github.iixtapout.rebuildrome.terrain.TerrainFitter.heightSpan(g,
                    new io.github.iixtapout.rebuildrome.terrain.Footprint(r.minX(), r.minZ(), r.maxX(), r.maxZ()));
            assertTrue(span <= GridPlanner.Params.DEFAULT.maxSiteSpan() + 3);
        }
    }

    @Test
    void entrancesFaceAStreetOrThePlaza() {
        List<PlotSpec> withDoors = List.of(
                new PlotSpec("res_n", "residential", 3, 1, 17, 18, 0),
                new PlotSpec("res_e", "residential", 3, 1, 14, 18, 1),
                new PlotSpec("res_s", "residential", 3, 1, 11, 19, 2));
        SettlementPlan p = GridPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2, List.of(), withDoors, List.of(),
                GridPlanner.Params.DEFAULT, 21);
        int ok = 0, total = 0;
        for (var plot : p.plots()) {
            int side = (plot.spec().entranceSide() + plot.rotationQuarterTurns()) % 4;
            total++;
            if (GridPlanner.facesAccess(plot.footprint(), side, p.roads(), p.plaza(), p.width(), p.depth(), GridPlanner.Params.DEFAULT)) ok++;
        }
        System.out.println("[GridPlannerTest] entrances facing access: " + ok + "/" + total);
        assertTrue(ok >= total * 0.9, "only " + ok + " of " + total + " entrances face a street");
    }

    @Test
    void sameSeedSamePlan() {
        HeightGrid g = HeightGrid.of(N, N, (x, z) -> 64 + (x + z) / 20);
        assertEquals(plan(g, 99).plots(), plan(g, 99).plots());
    }

    @Test
    void higherTiersUnlockMorePlots() {
        SettlementPlan p = plan(HeightGrid.of(N, N, (x, z) -> 64), 5);
        assertTrue(p.plotsForTier(1).size() <= p.plotsForTier(2).size());
    }

    @Test
    void settlementsGrowOutwardsTierByTier() {
        List<PlotSpec> specs = List.of(
                new PlotSpec("residence", "residential", 6, 1, 17, 18, 0),
                new PlotSpec("villa", "residential", 2, 1, 14, 18, 3),
                new PlotSpec("bakery", "craft", 1, 1, 11, 11, 0),
                new PlotSpec("smith", "craft", 1, 1, 18, 9, 2),
                new PlotSpec("library", "culture", 1, 3, 22, 30, -1));
        SettlementPlan p = GridPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2,
                List.of(new PlotSpec("townhall", "townhall", 1, 1, 33, 27, -1)), specs, List.of(), GridPlanner.Params.DEFAULT, 5);
        int prev = -1;
        StringBuilder sb = new StringBuilder();
        for (int t = 1; t <= 5; t++) {
            int n = (int) p.plotsForTier(t).stream().filter(pl -> !pl.spec().role().equals("decor")).count();
            sb.append(" t").append(t).append('=').append(n);
            assertTrue(n >= prev, "tier " + t + " has fewer buildings than the tier before");
            prev = n;
        }
        System.out.println("[GridPlannerTest] buildings per tier:" + sb);
        assertTrue(p.plotsForTier(1).stream().filter(pl -> !pl.spec().role().equals("decor")).count() >= 5, "village core too small");
        assertTrue(prev > p.plotsForTier(1).size() + 4, "growth adds too little");
    }

    /** The smallest type used to win every narrow gap (seven taverns in one town), and large buildings of later tiers never found room. */
    @Test
    void everyKindKeepsToItsShare() {
        List<PlotSpec> specs = List.of(
                new PlotSpec("hut", "residential", 9, 1, 13, 13),
                new PlotSpec("house", "residential", 6, 1, 19, 19),
                new PlotSpec("tower", "military", 1, 1, 11, 12),
                new PlotSpec("smithy", "craft", 2, 1, 19, 18),
                new PlotSpec("school", "culture", 1, 2, 23, 24),
                new PlotSpec("barracks", "military", 1, 3, 27, 26));
        for (int seed = 0; seed < 20; seed++) {
            SettlementPlan p = GridPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2, LANDMARKS, specs, List.of(), GridPlanner.Params.DEFAULT, seed);
            var kinds = p.plots().stream().filter(pl -> !pl.landmark()).collect(java.util.stream.Collectors.groupingBy(pl -> pl.spec().id(), java.util.stream.Collectors.counting()));
            long all = kinds.values().stream().mapToLong(n -> n).sum();
            assertTrue(kinds.getOrDefault("tower", 0L) <= 2 * OrganicPlanner.share(specs.get(2), 20, (int) all), "seed " + seed + ": towers everywhere " + kinds);
            assertTrue(kinds.containsKey("school") || kinds.containsKey("barracks"), "seed " + seed + ": no room for anything of a later tier " + kinds);
            assertTrue(p.plotsForTier(1).stream().filter(pl -> !pl.landmark()).count() >= 3, "seed " + seed + ": the first village is too small " + kinds);
        }
    }
}
