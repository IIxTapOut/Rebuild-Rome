package io.github.iixtapout.rebuildrome.settlement.gen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RealmsTest {
    @Test
    void theKingsPeopleComeFirstNearTheCapital() {
        assertTrue(Realms.worth(Realms.BEARABLE, 1000) > Realms.worth(Realms.HOME, 6000), "near Memphis the shrubland is Egyptian");
        assertTrue(Realms.worth(Realms.BEARABLE, 2300) < Realms.worth(Realms.HOME, 6000), "far away everybody has the land he likes best");
        assertEquals(0, Realms.worth(0, 100), "no Egyptians in the taiga, not even before the gates of Memphis");
        assertTrue(Realms.worth(Realms.HOME, 1500) > Realms.worth(Realms.BEARABLE, 1500), "between two capitals the land decides");
    }

    @Test
    void everyPlaceHasOneRulerAtMost() {
        var seats = List.of(new Realms.Seat("egyptian", 0, 0), new Realms.Seat("greek", 2000, 0));
        assertEquals("egyptian", Realms.ruler(900, 0, seats).culture());
        assertEquals("greek", Realms.ruler(1100, 0, seats).culture());
        assertNull(Realms.ruler(0, 1800, seats));
    }
}
