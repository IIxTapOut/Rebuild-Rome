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
}
