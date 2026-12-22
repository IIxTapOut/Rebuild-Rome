package io.github.iixtapout.rebuildrome.settlement.plan;

import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MainStreetsTest {
    private static final int HALF = 74, W = 2 * HALF + 1;
    private static final List<PlotSpec> HOUSES = List.of(new PlotSpec("house", "house", 1, 1, 9, 9, 2));

    private static HeightGrid flat() {
        return new HeightGrid(W, W, new int[W * W]);
    }

    private static void allFourLeadOut(SettlementPlan p) {
        assertEquals(4, MainStreets.gates(p).size(), "gates");
        var exits = MainStreets.exits(p.roads(), W, W, HALF, HALF, MainStreets.GATE_RADIUS, W);
        assertEquals(4, exits.size());
        for (var e : exits) {
            int edge = Math.min(Math.min(e.x(), W - 1 - e.x()), Math.min(e.z(), W - 1 - e.z()));
            assertTrue(edge <= 1, "street ends " + edge + " blocks before the edge of the plan");
            for (int k = -1; k <= 1; k++) assertTrue(p.isRoad(e.x() + e.dz() * k, e.z() + e.dx() * k), "street not three wide");
        }
    }

    @Test
    void mainStreetsOfEveryLayoutReachTheEdge() {
        allFourLeadOut(GridPlanner.plan(flat(), HALF, HALF, List.of(), HOUSES, GridPlanner.Params.DEFAULT, 1));
        allFourLeadOut(OrganicPlanner.plan(flat(), HALF, HALF, List.of(), HOUSES, List.of(), OrganicPlanner.Params.GALLIC, 1, null));
        allFourLeadOut(OrganicPlanner.plan(flat(), HALF, HALF, List.of(), HOUSES, List.of(), OrganicPlanner.Params.GERMANIC, 1, null));
    }

    @Test
    void noGateTowardsTheSea() {
        boolean[] water = new boolean[W * W];
        for (int z = 0; z < W; z++) for (int x = HALF + 50; x < W; x++) water[z * W + x] = true;
        var p = OrganicPlanner.plan(flat(), HALF, HALF, List.of(), HOUSES, List.of(), OrganicPlanner.Params.GALLIC, 1, water);
        assertEquals(3, MainStreets.gates(p).size());
        assertTrue(MainStreets.gates(p).stream().noneMatch(g -> g.dx() == 1));
        for (int x = HALF + 50; x < W; x++) assertFalse(p.isRoad(x, HALF), "street in the water");
    }

    @Test
    void noGateAtACliffButAlwaysTwoGates() {
        int[] h = new int[W * W];
        for (int z = 0; z < W; z++) for (int x = 0; x < W; x++) h[z * W + x] = x > HALF + 58 ? -20 : 0;      // cliff in the east
        var p = OrganicPlanner.plan(new HeightGrid(W, W, h), HALF, HALF, List.of(), HOUSES, List.of(), OrganicPlanner.Params.GALLIC, 1, null);
        assertEquals(3, MainStreets.gates(p).size());
        assertTrue(MainStreets.gates(p).stream().noneMatch(g -> g.dx() == 1));

        for (int z = 0; z < W; z++) for (int x = 0; x < W; x++) h[z * W + x] = (int) (-1.5 * Math.max(0, Math.hypot(x - HALF, z - HALF) - 50));  // table mountain
        var hill = OrganicPlanner.plan(new HeightGrid(W, W, h), HALF, HALF, List.of(), HOUSES, List.of(), OrganicPlanner.Params.GALLIC, 1, null);
        assertEquals(2, MainStreets.gates(hill).size());
    }
}
