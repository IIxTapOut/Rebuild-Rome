package io.github.iixtapout.rebuildrome.military;

import io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner;
import io.github.iixtapout.rebuildrome.settlement.plan.PlotSpec;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuardPlanTest {
    private static final int N = 141;

    @Test
    void flatVillageHasFourGatesOnStreetsAndPostsOnThePlaza() {
        var plan = GridPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2, List.of(),
                List.of(new PlotSpec("house", "residential", 1, 1, 9, 9)), GridPlanner.Params.DEFAULT, 3);
        GuardPlan g = GuardPlan.of(plan);
        assertEquals(4, g.gates().size(), "gates");
        for (int[] gate : g.gates()) {
            assertTrue(plan.isRoad(gate[0], gate[1]), "gate not on a street");
            assertTrue(Math.hypot(gate[0] - N / 2, gate[1] - N / 2) > 40, "gate too close to the centre");
        }
        assertEquals(8, g.gatePosts().size());
        for (int[] p : g.gatePosts()) {
            assertFalse(plan.isRoad(p[0], p[1]) && plan.isRoad(p[0] + 1, p[1]) && plan.isRoad(p[0] - 1, p[1])
                    && plan.isRoad(p[0], p[1] + 1) && plan.isRoad(p[0], p[1] - 1), "gate post in the middle of the street");
            boolean besideStreet = false;
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) besideStreet |= plan.isRoad(p[0] + dx, p[1] + dz);
            assertTrue(besideStreet, "gate post not next to the street");
        }
        for (int[] p : g.plazaPosts()) assertTrue(plan.plaza().contains(p[0], p[1]), "post outside the plaza");
        for (int[] p : g.plazaRound()) assertTrue(plan.plaza().contains(p[0], p[1]), "plaza round leaves the plaza");
        assertEquals(8, g.streetRound().size());
    }

    @Test
    void waterBlockedStreetHasNoGate() {
        // west part unusable (sea): the west main street stays short → no gate there
        boolean[] water = new boolean[N * N];
        for (int z = 0; z < N; z++) for (int x = 0; x < N / 2 - 15; x++) water[z * N + x] = true;
        var plan = GridPlanner.plan(HeightGrid.of(N, N, (x, z) -> 64), N / 2, N / 2, List.of(),
                List.of(new PlotSpec("house", "residential", 1, 1, 9, 9)), List.of(), GridPlanner.Params.DEFAULT, 3, water);
        GuardPlan g = GuardPlan.of(plan);
        assertEquals(3, g.gates().size());
        assertTrue(g.gates().stream().allMatch(gate -> gate[0] >= N / 2 - 15));
    }
}
