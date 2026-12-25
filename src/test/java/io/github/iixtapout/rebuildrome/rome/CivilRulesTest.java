package io.github.iixtapout.rebuildrome.rome;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules.Side;
import io.github.iixtapout.rebuildrome.rome.civil.General;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The civil war: nobody follows a stranger, everybody can be won, and an emperor who does nothing does not stay one in peace. */
class CivilRulesTest {
    @Test
    void nobodyFollowsAStranger() {
        for (General g : General.values()) assertNotEquals(Side.YOURS, CivilRules.side(CivilRules.lean(g, 0, 0, 0, 0, 0.5, false)), g.name());
        assertEquals(Side.ROME, CivilRules.side(CivilRules.lean(General.LABIENUS, 0, 0, 0, 0, 0.5, false)));
    }

    @Test
    void everybodyCanBeWonExceptTheRival() {
        double presents = 0;
        for (int i = 0; i < 3; i++) presents += CivilRules.pleased(i);
        for (General g : General.values()) {
            int regard = g.figure != null ? 45 : 0;
            assertEquals(Side.YOURS, CivilRules.side(CivilRules.lean(g, presents + CivilRules.PROMISE, 40, 20, regard, 0.6, false)), g + " cannot be won");
            assertNotEquals(Side.YOURS, CivilRules.side(CivilRules.lean(g, presents, 0, 0, 0, 0.5, false)), g + " is bought by presents alone");
        }
        assertNotEquals(Side.YOURS, CivilRules.side(CivilRules.lean(General.VARRO, presents, 40, 40, 20, 0.6, true)), "the rival");
    }

    @Test
    void caecinaCounts() {
        assertTrue(CivilRules.lean(General.CAECINA, 0, 0, 0, 0, 1, false) - CivilRules.lean(General.CAECINA, 0, 0, 0, 0, 0, false) >= 50);
    }

    @Test
    void armiesStayPlayable() {
        int all = 0;
        for (General g : General.values()) all += g.men;
        assertTrue(CivilRules.field(all, 2) <= 56 && CivilRules.field(0, 1) >= 12 && CivilRules.field(all, 1) > CivilRules.field(26, 1));
        assertTrue(CivilRules.allies(all) <= 26);
        assertTrue(CivilRules.city(1, true)[0] < CivilRules.city(1, false)[0]);
        for (int n : CivilRules.city(0.25, true)) assertTrue(n >= 3);
        assertTrue(CivilRules.broken(5, 30, false) && !CivilRules.broken(12, 30, true) && CivilRules.broken(14, 30, false));
    }

    @Test
    void anEmpireCostsWhatItBrings() {
        assertTrue(CivilRules.income(1, 0) - CivilRules.spent(1, 1, 1) > 0, "usual rule pays for itself");
        assertTrue(CivilRules.income(0, 0) < CivilRules.spent(2, 2, 2), "mild taxes and full hands do not go together");
        assertTrue(CivilRules.income(2, 1) < CivilRules.income(2, 0));
        // a month of usual rule: favour that was won in the war wears off, but does not turn into hatred
        double f = 40;
        for (int d = 0; d < 60; d++) f += CivilRules.mood(1, 1, (int) f);
        assertTrue(f > -5 && f < 30, "favour after two months: " + f);
        // hard taxes and nothing in return
        f = 20;
        for (int d = 0; d < 12; d++) f += CivilRules.mood(2, 0, (int) f);
        assertTrue(f < -15, "they put up with everything: " + f);
    }

    @Test
    void troubleComesToThoseWhoAskForIt() {
        assertEquals(0, CivilRules.usurper(-80, -40, 3, 1), "never at once");
        assertEquals(0, CivilRules.usurper(20, 0, 40, 1), "everybody content");
        assertEquals(0, CivilRules.usurper(-80, -40, 40, 0), "switched off");
        double bad = CivilRules.usurper(-60, -20, 20, 1), fair = CivilRules.usurper(-5, 10, 20, 1);
        assertTrue(bad > 2 * fair && fair > 0.05 && bad <= 0.4, bad + " and " + fair);
        assertEquals(0, CivilRules.plot(0, false, 40, 1));
        assertTrue(CivilRules.plot(-30, true, 40, 1) > 0.15);
    }

    @Test
    void everythingHasItsWords() throws Exception {
        for (String l : List.of("de_de", "en_us")) try (var in = new InputStreamReader(CivilRulesTest.class.getResourceAsStream("/assets/rebuildrome/lang/" + l + ".json"), StandardCharsets.UTF_8)) {
            JsonObject t = JsonParser.parseReader(in).getAsJsonObject();
            for (General g : General.values()) {
                assertTrue(t.has(g.figure != null ? g.figure.key("") : g.key("")) && t.has(g.key("text")) && t.has(g.key("thanks")), l + " " + g);
                assertTrue(t.has("rebuildrome.civil.want." + g.want.id()), l + " " + g.want);
            }
            for (String row : List.of("tax", "dole", "pay", "court")) for (int v = 0; v < 3; v++) assertTrue(t.has("rebuildrome.civil." + row + "." + v), l + " " + row + v);
        }
    }
}
