package io.github.iixtapout.rebuildrome.settlement.plan;

import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TerraceRulesTest {
    private static final int N = 40;
    private static final Rect PLAZA = new Rect(10, 10, 20, 20);
    private static final SettlementPlan.Plot HOUSE = new SettlementPlan.Plot(0, new Rect(24, 10, 30, 16),
            new PlotSpec("house", "residential", 1, 1, 7, 7), 0, false);

    private static SettlementPlan plan(boolean[] roads) {
        return new SettlementPlan(N, N, 15, 15, PLAZA, roads, List.of(HOUSE));
    }

    @Test
    void aSquareCutIntoTheSlopeGetsAWallOnlyOnTheHillSide() {
        // hill in the north (z < 10) five blocks above the square, everything else level
        HeightGrid g = HeightGrid.of(N, N, (x, z) -> z < 10 ? 69 : 64);
        List<TerraceRules.Face> faces = TerraceRules.faces(g, plan(new boolean[N * N]), List.of(HOUSE));
        assertTrue(faces.stream().allMatch(f -> f.z() == 9 && f.fromY() == 65 && f.topY() == 69), "only the row above the step: " + faces);
        assertTrue(faces.stream().anyMatch(f -> f.x() == 15), "wall behind the square");
        assertTrue(faces.stream().noneMatch(f -> f.x() < 10 - TerraceRules.REACH || f.x() > 30 + TerraceRules.REACH), "open country stays wild");
    }

    @Test
    void lowStepsCliffsSquareAndHousesStayAsTheyAre() {
        assertTrue(TerraceRules.faces(HeightGrid.of(N, N, (x, z) -> z < 10 ? 65 : 64), plan(new boolean[N * N]), List.of(HOUSE)).isEmpty(), "one block is a step");
        assertTrue(TerraceRules.faces(HeightGrid.of(N, N, (x, z) -> z < 10 ? 90 : 64), plan(new boolean[N * N]), List.of(HOUSE)).isEmpty(), "a cliff");
        HeightGrid raised = HeightGrid.of(N, N, (x, z) -> PLAZA.contains(x, z) || HOUSE.footprint().contains(x, z) ? 68 : 64);
        assertTrue(TerraceRules.faces(raised, plan(new boolean[N * N]), List.of(HOUSE)).isEmpty(), "square and houses bring their own foundations");
    }

    @Test
    void streetsKeepTheirPaving() {
        boolean[] roads = new boolean[N * N];
        for (int z = 21; z < N; z++) roads[z * N + 15] = true;
        HeightGrid g = HeightGrid.of(N, N, (x, z) -> x == 15 && z > 20 ? 67 : 64);
        List<TerraceRules.Face> faces = TerraceRules.faces(g, plan(roads), List.of());
        assertEquals(N - 21, faces.size());
        assertTrue(faces.stream().allMatch(TerraceRules.Face::keepTop));
    }
}
