package io.github.iixtapout.rebuildrome.empire;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CityTiersTest {
    static final List<CityTierDefinition> TIERS = List.of(
            new CityTierDefinition("oppidum", 1, 8, 2, 0, Map.of("barracks", 1), 8),
            new CityTierDefinition("vicus", 0, 0, 0, 0, Map.of(), 4),
            new CityTierDefinition("municipium", 2, 18, 3, 12, Map.of(), 14));

    @Test
    void newColonyIsAVicus() {
        assertEquals("vicus", CityTiers.evaluate(TIERS, new ColonyStats(3, 1, 2, Map.of())).id());
    }

    @Test
    void oppidumNeedsCitizensTownHallAndBarracks() {
        assertEquals("vicus", CityTiers.evaluate(TIERS, new ColonyStats(10, 2, 5, Map.of())).id(), "no barracks");
        assertEquals("oppidum", CityTiers.evaluate(TIERS, new ColonyStats(10, 2, 5, Map.of("barracks", 1))).id());
    }

    @Test
    void tiersCannotBeSkipped() {
        // meets municipium numbers but has no barracks → stays a vicus
        assertEquals("vicus", CityTiers.evaluate(TIERS, new ColonyStats(30, 4, 20, Map.of())).id());
        assertEquals("municipium", CityTiers.evaluate(TIERS, new ColonyStats(30, 4, 20, Map.of("barracks", 2))).id());
    }

    @Test
    void nextTier() {
        assertEquals("oppidum", CityTiers.next(TIERS, TIERS.get(1)).id());
        assertNull(CityTiers.next(TIERS, TIERS.get(2)));
    }

    @Test
    void prestigeGatesHigherTiers() {
        var tiers = java.util.List.of(new CityTierDefinition("vicus", 0, 0, 0, 0, Map.of(), 4),
                new CityTierDefinition("colonia", 1, 0, 0, 0, Map.of(), 8, 10));
        assertEquals("vicus", CityTiers.evaluate(tiers, new ColonyStats(50, 5, 50, Map.of(), 9)).id());
        assertEquals("colonia", CityTiers.evaluate(tiers, new ColonyStats(50, 5, 50, Map.of(), 10)).id());
    }

    @Test
    void officeBonusesAddUpAlongTheLadder() {
        var tiers = java.util.List.of(new CityTierDefinition("vicus", 0, 0, 0, 0, Map.of(), 4, 0, "magister_vici", Map.of()),
                new CityTierDefinition("oppidum", 1, 0, 0, 0, Map.of(), 8, 0, "quaestor", Map.of("trade_bonus", 5)),
                new CityTierDefinition("colonia", 2, 0, 0, 0, Map.of(), 8, 0, "praetor", Map.of("trade_bonus", 2, "army_limit", 2)));
        assertEquals(Map.of(), CityTiers.officeBonuses(tiers, 0));
        assertEquals(Map.of("trade_bonus", 7, "army_limit", 2), CityTiers.officeBonuses(tiers, 2));
        assertEquals("rebuildrome.office.quaestor", tiers.get(1).officeKey());
    }
}
