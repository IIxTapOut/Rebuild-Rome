package io.github.iixtapout.rebuildrome.monument;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HouseRulesTest {
    @Test
    void readsKindAndLevelFromThePath() {
        assertEquals(new HouseRules.House("civil/domus", 3), HouseRules.parse("/civil/domus3.blueprint"));
        assertEquals("insula", HouseRules.parse("civil/insula5").name());
        assertNull(HouseRules.parse("civil/villa_rustica"));
        assertNull(HouseRules.parse("religion/temple"));
    }

    @Test
    void housesFollowTheCity() {
        assertEquals(1, HouseRules.allowed(-1));
        assertEquals(1, HouseRules.allowed(0));
        assertEquals(3, HouseRules.allowed(2));
        assertEquals(5, HouseRules.allowed(4));
        assertEquals(5, HouseRules.allowed(5));
    }

    @Test
    void onlyTheBestHousesCount() {
        assertEquals(0, HouseRules.prestige(List.of(1, 2, 2)));
        assertEquals(4, HouseRules.prestige(List.of(3, 5, 4, 1)));
        assertEquals(20, HouseRules.prestige(Collections.nCopies(30, 5)));
    }
}
