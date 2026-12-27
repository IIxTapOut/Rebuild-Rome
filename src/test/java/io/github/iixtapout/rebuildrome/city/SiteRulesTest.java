package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.road.RoadRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SiteRulesTest {
    private static final int R = 120;

    /** Mountains in the west, a plain round (500, 100), a sea in the south. */
    private static final RoadRules.Terrain LAND = new RoadRules.Terrain() {
        @Override public int ground(int x, int z) {
            if (z > 420) return 40;
            double plain = Math.max(0, 1 - Math.max(0, Math.hypot(x - 500, z - 100) - 170) / 120);
            return (int) Math.round(66 + (1 - plain) * (40 + 30 * Math.sin(x / 37.0) + 22 * Math.cos(z / 29.0)));
        }
        @Override public int water(int x, int z) { return ground(x, z) < 63 ? 63 : Integer.MIN_VALUE; }
    };

    @Test
    void gradesTellPlainFromMountainAndSea() {
        assertEquals(0, SiteRules.look(LAND, 500, 100, R, 6).grade());
        assertTrue(SiteRules.look(LAND, -100, 0, R, 6).grade() >= 2);
        assertEquals(4, SiteRules.look(LAND, 0, 600, R, 6).grade());
    }

    @Test
    void findsThePlain() {
        int[] at = SiteRules.best(LAND, 0, 0, R, List.of(), false);
        assertNotNull(at);
        assertTrue(Math.hypot(at[0] - 500, at[2] - 100) < 130, "found " + at[0] + " " + at[2]);
        assertEquals(LAND.ground(at[0], at[2]) + 1, at[1]);
    }

    @Test
    void keepsAwayFromOthersAndStaysWhereItIsGood() {
        int[] at = SiteRules.best(LAND, 0, 0, R, List.of(new int[]{500, 100, 380}), false);
        assertTrue(at == null || Math.hypot(at[0] - 500, at[2] - 100) >= 380);
        assertNull(SiteRules.best(LAND, 500, 100, R, List.of(), false), "there is nothing better than the plain itself");
        int[] other = SiteRules.best(LAND, 500, 100, R, List.of(new int[]{500, 100, 300}), true);
        assertNotNull(other, "somebody else's land: another place, even if it is worse");
    }
}
