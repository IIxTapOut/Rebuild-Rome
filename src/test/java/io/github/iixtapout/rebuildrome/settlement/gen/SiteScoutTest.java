package io.github.iixtapout.rebuildrome.settlement.gen;

import io.github.iixtapout.rebuildrome.road.RoadRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SiteScoutTest {
    /** Cliffs in the west, a plain in the middle, the sea in the east of every cell. */
    private static final RoadRules.Terrain LAND = new RoadRules.Terrain() {
        @Override public int ground(int x, int z) {
            int k = Math.floorMod(x, 800);
            return k < 330 ? 70 + Math.floorMod(x * 7 + z * 13, 60) : k < 530 ? 70 + z / 40 % 3 : 40;
        }
        @Override public int water(int x, int z) { return 62; }
    };

    @Test void villagesLikeEvenDryLand() {
        for (int c = 0; c < 40; c++) {
            List<int[]> places = SiteScout.places(c, -c, 800, 12345L, LAND);
            assertFalse(places.isEmpty(), "cell " + c);
            for (int i = 1; i < places.size(); i++) assertTrue(SiteScout.score(LAND, places.get(i - 1)[0], places.get(i - 1)[1]) <= SiteScout.score(LAND, places.get(i)[0], places.get(i)[1]));
            for (int[] p : places) {
                assertEquals(c, SettlementCells.cellOf(p[0], 800));
                assertTrue(LAND.ground(p[0], p[1]) >= 62, "in the sea");
            }
        }
    }

    @Test void theSameWorldTheSamePlaces() {
        var a = SiteScout.places(3, 4, 800, 77L, LAND);
        var b = SiteScout.places(3, 4, 800, 77L, LAND);
        for (int i = 0; i < a.size(); i++) assertArrayEquals(a.get(i), b.get(i));
    }
}
