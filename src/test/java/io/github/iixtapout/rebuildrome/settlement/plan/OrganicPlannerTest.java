package io.github.iixtapout.rebuildrome.settlement.plan;

import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrganicPlannerTest {
    static final int N = 129;
    static final List<PlotSpec> HOUSES = List.of(
            new PlotSpec("residence", "residential", 6, 1, 19, 13, 2),
            new PlotSpec("resalta", "residential", 3, 1, 13, 16, 2),
            new PlotSpec("smith", "craft", 1, 1, 19, 13, 2),
            new PlotSpec("baker", "craft", 1, 1, 13, 13, 0));
    static final List<PlotSpec> DECOR = List.of(new PlotSpec("lamp", "decor", 1, 1, 13, 13, -1));

    @Test
    void villageHasGreenPathsAndScatteredHousesFacingTheCentre() {
        SettlementPlan p = OrganicPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2,
                List.of(new PlotSpec("townhall", "townhall", 1, 1, 19, 19, 2)), HOUSES, DECOR, OrganicPlanner.Params.GALLIC, 11, null);
        long houses = p.plots().stream().filter(x -> !x.spec().role().equals("decor")).count();
        System.out.println("[OrganicPlannerTest] buildings " + houses + ", plots " + p.plots().size());
        assertTrue(houses >= 10, "too few buildings: " + houses);
        assertTrue(p.plots().get(0).landmark(), "town hall first");
        // no overlaps
        for (int i = 0; i < p.plots().size(); i++)
            for (int j = i + 1; j < p.plots().size(); j++)
                assertFalse(overlap(p.plots().get(i).footprint(), p.plots().get(j).footprint()), "plots overlap");
        // most doors face the centre
        int facing = 0, total = 0;
        for (var pl : p.plots()) {
            if (pl.spec().entranceSide() < 0) continue;
            total++;
            int side = (pl.spec().entranceSide() + pl.rotationQuarterTurns()) % 4;
            if (side == OrganicPlanner.sideTowards(pl.footprint(), N / 2, N / 2)) facing++;
        }
        assertTrue(facing >= total * 0.9, facing + "/" + total + " doors face the centre");
        // main paths reach the edge in all four directions (gates)
        assertTrue(p.isRoad(N / 2, N / 2 - 50) && p.isRoad(N / 2 + 50, N / 2), "main paths missing");
    }

    /** Large compounds, one monument, small wagons: homes must dominate, the monument has its place, small types keep to their share. */
    @Test
    void largeHomesAreNotCrowdedOutBySmallTypes() {
        var home = new PlotSpec("tent", "residential", 7, 1, 13, 13, 2);
        var camp = new PlotSpec("yurt", "residential", 6, 1, 19, 19, 2);
        var wagon = new PlotSpec("wagon", "residential", 2, 1, 11, 13, 2);
        var types = List.of(home, camp, wagon, new PlotSpec("corral", "craft", 2, 1, 21, 17, 2), new PlotSpec("smith", "craft", 1, 1, 17, 15, 2),
                new PlotSpec("lookout", "military", 1, 2, 13, 13, 2), new PlotSpec("altar", "culture", 1, 2, 17, 17, 2));
        var landmarks = List.of(new PlotSpec("royal_yurt", "townhall", 1, 1, 29, 25, 2), new PlotSpec("great_kurgan", "culture", 1, 4, 33, 33, 2));
        for (var params : List.of(OrganicPlanner.Params.GALLIC, OrganicPlanner.Params.GERMANIC))
            for (int seed = 0; seed < 12; seed++) {
                SettlementPlan p = OrganicPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2, landmarks, types,
                        List.of(new PlotSpec("racks", "decor", 1, 1, 9, 9, 2)), params, seed, null);
                long homes = p.plots().stream().filter(x -> x.spec() == home || x.spec() == camp).count(), wagons = p.plots().stream().filter(x -> x.spec() == wagon).count();
                System.out.println("[OrganicPlannerTest] margin " + params.margin() + ": homes " + homes + " (camps " + p.plots().stream().filter(x -> x.spec() == camp).count() + "), wagons " + wagons + ", plots " + p.plots().size());
                assertTrue(homes >= 6 && homes > 2 * wagons, "homes " + homes + ", wagons " + wagons);
                assertTrue(p.plots().stream().anyMatch(x -> x.spec().id().equals("great_kurgan")), "no place for the monument");
            }
    }

    @Test
    void sameSeedSamePlan() {
        var a = OrganicPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2, List.of(), HOUSES, DECOR, OrganicPlanner.Params.GERMANIC, 5, null);
        var b = OrganicPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2, List.of(), HOUSES, DECOR, OrganicPlanner.Params.GERMANIC, 5, null);
        assertEquals(a.plots().size(), b.plots().size());
        assertEquals(a.plots().get(3).footprint(), b.plots().get(3).footprint());
    }

    static boolean overlap(Rect a, Rect b) {
        return a.minX() <= b.maxX() && b.minX() <= a.maxX() && a.minZ() <= b.maxZ() && b.minZ() <= a.maxZ();
    }

    /** On a steep hill the chief still gets his hall, in scattered villages and in grid towns, on the least steep place. */
    @Test
    void theHallFindsRoomOnASteepHill() {
        int hall = 0, steep = 0;
        for (int seed = 0; seed < 30; seed++) {
            int s = seed;
            HeightGrid hills = HeightGrid.of(149, 149, (x, z) -> (int) (90 + 9 * Math.sin(x / 11.0 + s) + 9 * Math.cos(z / 12.0 + 2 * s)));
            PlotSpec big = new PlotSpec("hall", "townhall", 1, 1, 27, 23, 2);
            for (SettlementPlan p : List.of(
                    OrganicPlanner.plan(hills, 74, 74, List.of(big), HOUSES, DECOR, OrganicPlanner.Params.GALLIC, seed, null),
                    GridPlanner.plan(hills, 74, 74, List.of(big), HOUSES, DECOR, GridPlanner.Params.DEFAULT, seed))) {
                var h = p.plots().stream().filter(q -> q.spec() == big).findFirst();
                if (h.isEmpty()) continue;
                hall++;
                int span = OrganicPlanner.span(hills, h.get().footprint());
                if (span > 10) steep++;
                assertTrue(span <= OrganicPlanner.HALL_SPAN, "hall on a cliff: " + span);
            }
        }
        System.out.println("[OrganicPlannerTest] halls on steep hills: " + hall + " of 60, on a podium " + steep);
        assertTrue(hall >= 50, "only " + hall + " of 60 villages have a hall");
        assertTrue(steep > 0, "these hills are not steep enough to test anything");
    }
}
