package io.github.iixtapout.rebuildrome.military.tactics;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TacticRulesTest {
    @Test
    void testudoStopsArrowsButFightsPoorly() {
        assertTrue(TacticRules.missileBlock(Tactic.TESTUDO, 0, 1) >= 0.95);
        assertTrue(TacticRules.missileBlock(Tactic.TESTUDO, 0, 1) < 1, "never invulnerable");
        assertTrue(TacticRules.meleeDealt(Tactic.TESTUDO, false, 1) < 1);
    }

    @Test
    void everyTacticHasAnOpenSide() {
        for (Tactic t : List.of(Tactic.SHIELDWALL, Tactic.TESTUDO, Tactic.PHALANX)) {
            assertTrue(TacticRules.meleeTaken(t, 0, 1) < 1, t + " front");
            assertTrue(TacticRules.meleeTaken(t, 180, 1) > 1, t + " rear");
        }
        assertEquals(0, TacticRules.missileBlock(Tactic.PHALANX, 180, 1));
        assertEquals(0, TacticRules.missileBlock(Tactic.SHIELDWALL, 90, 1));
    }

    @Test
    void protectionNeedsOrder() {
        for (Tactic t : Tactic.values()) {
            assertEquals(0, TacticRules.missileBlock(t, 0, 0.4), 1e-9);
            assertEquals(1, TacticRules.meleeTaken(t, 0, 0.3), 1e-9);
            assertTrue(TacticRules.missileBlock(t, 0, 0.6) <= TacticRules.missileBlock(t, 0, 0.9));
        }
    }

    @Test
    void turningTakesTheShortWay() {
        assertEquals(175, TacticRules.turnTowards(170, -170, 5), 1e-9);
        assertEquals(-179, TacticRules.turnTowards(179, -170, 2), 1e-9);
        assertEquals(10, TacticRules.turnTowards(8, 10, 5), 1e-9);
    }

    private static final List<Tactic> ROME = List.of(Tactic.SHIELDWALL, Tactic.TESTUDO, Tactic.PHALANX);

    @Test
    void romansUnderFireFormTheTestudoAndOpenItInMelee() {
        var fire = new TacticChooser.Situation(12, 12, 0, 8, 2, 0, 25, 0.5);
        assertEquals(Tactic.TESTUDO, TacticChooser.choose(ROME, fire, Tactic.LOOSE));
        var clash = new TacticChooser.Situation(12, 12, 0, 8, 2, 0, 3, 0.5);
        assertNotEquals(Tactic.TESTUDO, TacticChooser.choose(ROME, clash, Tactic.TESTUDO));
    }

    @Test
    void archersAreRunDownAndBeatenEnemiesPursued() {
        var close = new TacticChooser.Situation(12, 12, 0, 10, 0, 0, 6, 0.5);
        assertEquals(Tactic.LOOSE, TacticChooser.choose(ROME, close, Tactic.TESTUDO));
        var beaten = new TacticChooser.Situation(12, 12, 0, 2, 3, 0, 15, 0.5);
        assertEquals(Tactic.LOOSE, TacticChooser.choose(ROME, beaten, Tactic.SHIELDWALL));
    }

    @Test
    void greeksFormThePhalanx() {
        var s = new TacticChooser.Situation(10, 6, 9, 1, 8, 2, 20, 0.4);
        assertEquals(Tactic.PHALANX, TacticChooser.choose(List.of(Tactic.PHALANX), s, Tactic.LOOSE));
        var few = new TacticChooser.Situation(4, 4, 4, 1, 8, 2, 20, 0.4);
        assertEquals(Tactic.LOOSE, TacticChooser.choose(List.of(Tactic.PHALANX), few, Tactic.LOOSE));
    }

    @Test
    void barbariansChargeUnlessOutnumberedOrShotAt() {
        var known = List.of(Tactic.SHIELDWALL);
        assertEquals(Tactic.LOOSE, TacticChooser.choose(known, new TacticChooser.Situation(12, 12, 0, 0, 10, 0, 20, 0.8), Tactic.LOOSE));
        assertEquals(Tactic.SHIELDWALL, TacticChooser.choose(known, new TacticChooser.Situation(8, 8, 0, 4, 12, 4, 20, 0.8), Tactic.LOOSE));
    }
}
