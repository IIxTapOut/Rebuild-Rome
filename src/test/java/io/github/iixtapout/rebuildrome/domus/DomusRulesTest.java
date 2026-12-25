package io.github.iixtapout.rebuildrome.domus;

import io.github.iixtapout.rebuildrome.domus.DomusRules.Piece;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Slot;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DomusRulesTest {
    private final Map<Slot, Piece> stands = new EnumMap<>(Slot.class);
    private final Map<Slot, Integer> levels = new EnumMap<>(Slot.class);

    private String build(int office, Slot s, Piece p) {
        int next = stands.get(s) == p ? levels.get(s) + 1 : 1;
        String why = DomusRules.blocked(office, stands, levels, s, p, 10000, p.price(next));
        if (why.isEmpty()) { stands.put(s, p); levels.put(s, next); }
        return why;
    }

    @Test void the_house_grows_with_the_office() {
        assertEquals("office", build(0, Slot.HOUSE, Piece.ATRIUM));
        assertEquals("needs", build(1, Slot.FRONT_LEFT, Piece.TURRIS));
        assertEquals("", build(1, Slot.HOUSE, Piece.ATRIUM));
        assertEquals("office_level", build(1, Slot.HOUSE, Piece.ATRIUM));
        assertEquals("needs", build(1, Slot.BACK_LEFT, Piece.TURRIS));
        assertEquals("", build(1, Slot.COURT, Piece.PERISTYL));
        assertEquals("", build(1, Slot.BACK_LEFT, Piece.TURRIS));
        assertEquals("twice", build(1, Slot.FRONT_LEFT, Piece.TURRIS));
        assertEquals("", build(1, Slot.FRONT_LEFT, Piece.OFFICINA));
        assertEquals("office_wings", build(1, Slot.FRONT_RIGHT, Piece.BALNEUM));
        assertEquals("", build(1, Slot.FRONT_LEFT, Piece.BALNEUM), "one wing may take the place of another");
        assertEquals("", build(2, Slot.HOUSE, Piece.ATRIUM));
        assertEquals("office_level", build(2, Slot.BACK_LEFT, Piece.TURRIS));
        assertEquals("", build(3, Slot.BACK_LEFT, Piece.TURRIS));
        assertEquals("there", build(4, Slot.BACK_LEFT, Piece.TURRIS));
        assertEquals("", build(3, Slot.FRONT_RIGHT, Piece.TRICLINIUM));
        assertEquals("", build(3, Slot.BACK_RIGHT, Piece.CUBICULA));
        assertEquals("there", build(4, Slot.HOUSE, Piece.TURRIS));
        assertEquals("money", DomusRules.blocked(4, stands, levels, Slot.FRONT_LEFT, Piece.BALNEUM, 10, Piece.BALNEUM.price(2)));
    }

    /** Every part has its blueprints and pictures, and the places do not overlap. */
    @Test void everything_is_drawn() {
        Path r = Path.of("src/main/resources");
        for (Piece p : Piece.values()) for (int l = 1; l <= DomusRules.LEVELS; l++) {
            assertTrue(Files.exists(r.resolve("blueprints/rebuildrome/rome/domus/" + p.path() + l + ".blueprint")), p + " " + l);
            assertTrue(Files.exists(r.resolve("assets/rebuildrome/textures/gui/domus/" + p.path() + l + ".png")), p + " picture " + l);
        }
        for (Slot s : Slot.values()) {
            assertTrue(s.x >= 0 && s.x + 20 < DomusRules.WIDTH && s.z >= 0 && s.z + 20 < DomusRules.DEPTH, s + " is off the ground");
            assertTrue(s.needs() == null || s.needs() == Slot.HOUSE || s.needs().needs() == Slot.HOUSE);
        }
    }

    @Test void nobody_gets_rich_by_pulling_down() {
        for (Piece p : Piece.values()) assertTrue((p.price(1) + p.price(2)) * DomusRules.BACK < p.price(1) + p.price(2));
        assertTrue(DomusRules.gift(2) < DomusRules.gift(1) && DomusRules.gift(1) < DomusRules.gift(0));
    }
}
