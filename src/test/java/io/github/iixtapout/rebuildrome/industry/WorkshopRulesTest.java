package io.github.iixtapout.rebuildrome.industry;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WorkshopRulesTest {
    private static WorkshopRules.Recipe of(int count, String... parts) { return new WorkshopRules.Recipe(java.util.Arrays.stream(parts).map(p -> List.of(p.split("\\|"))).toList(), count); }

    private static final Map<String, List<WorkshopRules.Recipe>> BOOK = Map.of(
            "stairs", List.of(of(4, "stone", "stone", "stone", "stone", "stone", "stone"), of(1, "stone")),
            "planks", List.of(of(4, "log")),
            "slab", List.of(of(6, "planks", "planks", "planks")),
            "barrel", List.of(of(1, "planks", "planks", "planks", "planks", "planks", "planks", "slab", "slab")),
            "red stairs", List.of(of(1, "stairs", "dye")),
            "ingot", List.of(of(9, "block")),
            "block", List.of(of(1, "ingot", "ingot", "ingot", "ingot", "ingot", "ingot", "ingot", "ingot", "ingot")),
            "lamp", List.of(of(1, "ingot|gem", "stone")),
            "either", List.of(of(1, "gem|log")));

    private final WorkshopRules rules = new WorkshopRules(Set.of("stone", "log")::contains, Set.of("dye")::contains, x -> BOOK.getOrDefault(x, List.of()));

    @Test
    void recipesAreFollowedBackToGoods() {
        assertEquals(Map.of("stone", 1.0), rules.cost("stone"));
        assertEquals(Map.of("stone", 1.0), rules.cost("stairs"), "the cheaper way");
        assertEquals(0.25 * 7, rules.cost("barrel").get("log"), 1e-9, "six planks and two half slabs of a plank");
        assertEquals(Map.of("stone", 1.0), rules.cost("red stairs"), "dye is a trifle");
        assertEquals(Map.of("log", 1.0), rules.cost("either"), "the choice that can be had");
        assertEquals(Map.of(), rules.cost("dye"));
    }

    @Test
    void whatNobodyBringsCannotBeMade() {
        assertNull(rules.cost("gem"));
        assertNull(rules.cost("ingot"), "blocks from ingots from blocks lead nowhere");
        assertNull(rules.cost("lamp"));
    }

    @Test
    void theStoreLimitsTheWork() {
        assertEquals(4, WorkshopRules.affordable(Map.of("log", 1.75), Map.of("log", 8.0), 10));
        assertEquals(3, WorkshopRules.affordable(Map.of("log", 1.75), Map.of("log", 800.0), 3));
        assertEquals(0, WorkshopRules.affordable(Map.of("log", 1.0, "stone", 1.0), Map.of("log", 8.0), 3));
        assertEquals(5, WorkshopRules.affordable(Map.of(), Map.of(), 5), "trifles alone cost nothing");
    }
}
