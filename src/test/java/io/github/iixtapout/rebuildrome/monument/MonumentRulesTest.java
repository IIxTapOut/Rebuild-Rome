package io.github.iixtapout.rebuildrome.monument;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MonumentRulesTest {
    static final MonumentDefinition PORTA = new MonumentDefinition("porta", List.of("walls/porta"), 2, Map.of(Bonus.ARMY_LIMIT, 2, Bonus.PRESTIGE, 5));
    static final MonumentDefinition CASTRA = new MonumentDefinition("castellum", List.of("military/castellum"), 1, Map.of(Bonus.RECRUIT_DISCOUNT, 40, Bonus.ARMY_LIMIT, 6));
    static final MonumentDefinition AMPHI = new MonumentDefinition("amphitheatrum", List.of("entertainment/amphitheatrum"), 1, Map.of(Bonus.RECRUIT_DISCOUNT, 20));

    @Test
    void normalisesStructurizePaths() {
        assertEquals("walls/porta", MonumentRules.normalise("/walls/porta.blueprint"));
        assertEquals("walls/porta", MonumentRules.normalise("blueprints/rebuildrome/roma/walls/porta.blueprint"));
        assertEquals("walls/porta", MonumentRules.normalise("walls\\porta"));
    }

    @Test
    void findsDefinitionForBlueprint() {
        assertEquals("porta", MonumentRules.definitionFor("walls/porta.blueprint", List.of(PORTA, CASTRA)).orElseThrow().id());
        assertTrue(MonumentRules.definitionFor("walls/murus", List.of(PORTA, CASTRA)).isEmpty());
    }

    @Test
    void totalsRespectMaxAndCaps() {
        var t = MonumentRules.total(Map.of("porta", 5, "castellum", 1, "amphitheatrum", 1), List.of(PORTA, CASTRA, AMPHI));
        assertEquals(2 * 2 + 6, t.get(Bonus.ARMY_LIMIT));      // only 2 gates count
        assertEquals(10, t.get(Bonus.PRESTIGE));
        assertEquals(Bonus.RECRUIT_DISCOUNT.cap(), t.get(Bonus.RECRUIT_DISCOUNT)); // 40 + 20 capped at 50
    }

    @Test
    void completenessCountsEachKindAtMostAsNeeded() {
        var expected = Map.of("a", 10, "b", 10);
        assertEquals(1.0, MonumentRules.completeness(expected, Map.of("a", 30, "b", 10)), 1e-9);
        assertEquals(0.5, MonumentRules.completeness(expected, Map.of("a", 50)), 1e-9);
        assertEquals(0.0, MonumentRules.completeness(Map.of(), Map.of("a", 1)), 1e-9);
    }

    @Test
    void reduceNeverDropsToZero() {
        assertEquals(17, MonumentRules.reduce(20, 15));
        assertEquals(1, MonumentRules.reduce(3, 90));
        assertEquals(0, MonumentRules.reduce(0, 50));
        assertEquals(3, MonumentRules.reduce(3, 0));
    }
}
