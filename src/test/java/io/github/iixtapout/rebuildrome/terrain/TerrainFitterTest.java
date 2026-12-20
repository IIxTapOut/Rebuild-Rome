package io.github.iixtapout.rebuildrome.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerrainFitterTest {

    private static final TerrainFitter.Params P = TerrainFitter.Params.DEFAULT;

    @Test
    void flatTerrainNeedsNoEarthwork() {
        HeightGrid g = HeightGrid.of(40, 40, (x, z) -> 64);
        TerrainPlan plan = TerrainFitter.fit(g, new Footprint(15, 15, 24, 24), P);
        assertEquals(64, plan.floorY());
        assertEquals(0, plan.fillVolume());
        assertEquals(0, plan.cutVolume());
    }

    @Test
    void footprintOnHillsideIsLevelAndWithoutGaps() {
        // Hillside rising 1 block every 2 columns along X.
        HeightGrid g = HeightGrid.of(60, 40, (x, z) -> 60 + x / 2);
        Footprint fp = new Footprint(25, 15, 34, 24);
        TerrainPlan plan = TerrainFitter.fit(g, fp, P);
        for (int z = fp.minZ(); z <= fp.maxZ(); z++)
            for (int x = fp.minX(); x <= fp.maxX(); x++)
                assertEquals(plan.floorY(), plan.targetHeight(x, z), "footprint must be level -> no floating corners");
    }

    @Test
    void blendSlopeStaysWalkable() {
        // Steep step: building on a plateau edge.
        HeightGrid g = HeightGrid.of(70, 70, (x, z) -> x < 35 ? 64 : 70);
        Footprint fp = new Footprint(30, 30, 39, 39);
        TerrainPlan plan = TerrainFitter.fit(g, fp, P);
        assertFalse(plan.blendClamped());
        for (int z = 0; z < g.depth(); z++) {
            for (int x = 0; x < g.width() - 1; x++) {
                boolean blendZone = plan.kind(x, z) == TerrainPlan.Kind.BLEND || plan.kind(x + 1, z) == TerrainPlan.Kind.BLEND;
                if (blendZone) {
                    int diff = Math.abs(plan.targetHeight(x, z) - plan.targetHeight(x + 1, z));
                    int natural = Math.abs(g.get(x, z) - g.get(x + 1, z));
                    // We may never create a slope steeper than walkable, unless nature already had it there.
                    assertTrue(diff <= Math.max(P.maxSlope() + 1, natural),
                            "slope too steep at x=" + x + " z=" + z + ": " + diff);
                }
            }
        }
    }

    @Test
    void singleSpikeDoesNotRaiseTheFloor() {
        HeightGrid g = HeightGrid.of(40, 40, (x, z) -> (x == 20 && z == 20) ? 80 : 64);
        TerrainPlan plan = TerrainFitter.fit(g, new Footprint(15, 15, 24, 24), P);
        assertEquals(64, plan.floorY());
        assertEquals(TerrainPlan.Kind.CUT, plan.kind(20, 20));
    }

    @Test
    void terrainFarAwayIsUntouched() {
        HeightGrid g = HeightGrid.of(80, 80, (x, z) -> 60 + x / 3);
        TerrainPlan plan = TerrainFitter.fit(g, new Footprint(35, 35, 44, 44), P);
        assertEquals(TerrainPlan.Kind.UNCHANGED, plan.kind(0, 0));
        assertEquals(g.get(79, 79), plan.targetHeight(79, 79));
    }

    @Test
    void existingBuildingKeepsFootprintAndGroundMeetsFloor() {
        HeightGrid g = HeightGrid.of(60, 40, (x, z) -> 60 + x / 2);
        Footprint fp = new Footprint(25, 15, 34, 24);
        int floor = 70;
        TerrainPlan plan = TerrainFitter.fitAroundExisting(g, fp, floor, P);
        assertEquals(TerrainPlan.Kind.UNCHANGED, plan.kind(30, 20), "footprint of an existing building must not be touched");
        // directly next to the building the ground meets the building's floor level (±1)
        assertTrue(Math.abs(plan.targetHeight(24, 20) - floor) <= 1);
        assertTrue(Math.abs(plan.targetHeight(35, 20) - floor) <= 1);
    }

    @Test
    void deepFillBecomesPodium() {
        // Valley below one half of the footprint.
        HeightGrid g = HeightGrid.of(50, 50, (x, z) -> x < 25 ? 70 : 60);
        TerrainPlan plan = TerrainFitter.fit(g, new Footprint(15, 20, 34, 29), P);
        boolean hasPodium = false;
        for (int x = 25; x <= 34; x++) hasPodium |= plan.kind(x, 25) == TerrainPlan.Kind.PODIUM;
        assertTrue(hasPodium, "fill deeper than maxFill must be marked as podium/retaining wall");
    }
}
