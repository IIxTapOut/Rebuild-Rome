package io.github.iixtapout.rebuildrome.skill;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SkillRulesTest {
    private static Skill skill(String id, int ranks, double amount, String... requires) {
        return new Skill(id, "x", 0, 0, "", ranks, List.of(requires), "lifesteal", "", "", amount, "percent");
    }

    @Test
    void pointsGetDearer() {
        assertEquals(0, SkillRules.points(29));
        assertEquals(1, SkillRules.points(30));
        assertEquals(2, SkillRules.points(70));
        assertEquals(5, SkillRules.towardsNext(75), 1e-6);
        assertEquals(SkillRules.MOST, SkillRules.cost(500));
        assertTrue(SkillRules.points(1000) >= 10 && SkillRules.points(1000) <= 14, "a hundred soldiers: about a dozen points");
    }

    @Test
    void ranksNeedPointsAndTheSkillBefore() {
        Skill a = skill("a", 2, 0.03), b = skill("b", 1, 0.05, "a");
        assertEquals(SkillRules.Answer.LOCKED, SkillRules.check(b, Map.of(), 5));
        assertEquals(SkillRules.Answer.OK, SkillRules.check(b, Map.of("a", 1), 1));
        assertEquals(SkillRules.Answer.NO_POINTS, SkillRules.check(b, Map.of("a", 1), 0));
        assertEquals(SkillRules.Answer.MAXED, SkillRules.check(a, Map.of("a", 2), 5));
        assertEquals(0.11, SkillRules.total(List.of(a, b), Map.of("a", 2, "b", 1), "lifesteal"), 1e-9);
        assertEquals(0.06, SkillRules.total(List.of(a, b), Map.of("a", 9), "lifesteal"), 1e-9, "never more than the ranks there are");
    }

    @Test
    void soldiersCountMoreThanMonsters() {
        assertTrue(SkillRules.glory("infantry", false, false, 30, false) > SkillRules.glory(null, false, false, 20, true));
        assertTrue(SkillRules.glory("infantry", true, false, 60, false) > SkillRules.glory("cavalry", false, false, 40, false));
        assertEquals(0, SkillRules.glory(null, false, false, 10, false), "no glory for sheep");
        assertEquals(100, SkillRules.glory(null, false, false, 300, true));
    }
}
