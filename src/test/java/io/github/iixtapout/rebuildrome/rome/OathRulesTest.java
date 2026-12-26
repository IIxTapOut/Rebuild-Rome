package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.retinue.Legend;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
import io.github.iixtapout.rebuildrome.rome.figures.OathRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class OathRulesTest {
    @Test
    void corvusAsksAFriendForHalf() {
        assertEquals(OathRules.SHIELD, OathRules.pawn(0));
        assertEquals(OathRules.SHIELD / 2, OathRules.pawn(FigureRules.FRIEND));
    }

    @Test
    void dentatusHoldsBackAfterEveryLostBout() {
        assertEquals(1, OathRules.strength(0));
        assertTrue(OathRules.strength(2) < OathRules.strength(1));
        assertEquals(0.6, OathRules.strength(50));
    }

    @Test
    void everyWayOfFightingHasItsLegend() {
        for (String kind : new String[]{"thraex", "murmillo", "secutor", "retiarius", "provocator"}) assertEquals(kind, Legend.in("rudiarius", kind).kind);
        assertNotNull(Legend.in("rudiarius", "gallus"));
        assertNull(Legend.in("equus", ""));
        assertEquals(Legend.SCAEVA, Legend.in("custos_scuti", ""));
        assertTrue(Legend.DENTATUS.replaces("Aulus Lupus") && !Legend.DENTATUS.replaces("Obelix"));
        assertEquals(Legend.values().length, Arrays.stream(Legend.values()).map(l -> l.called).distinct().count());
    }
}
