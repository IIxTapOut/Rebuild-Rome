package io.github.iixtapout.rebuildrome.skill;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SkillRulesTest {
    private static Skill skill(String id, int ranks, double amount, String... requires) {
        return new Skill(id, "x", 0, 0, "", ranks, List.of(requires), "lifesteal", "", "", amount, "percent", 0, "", 1);
    }

    private static Skill at(String id, int row, String deed, int goal) {
        return new Skill(id, "x", row, 0, "", 3, List.of(), "x", "", "", 0.1, "percent", 0, deed, goal);
    }

    private static Skill.Branch branch(String id, boolean way, int points, List<Integer> gates, Skill... skills) {
        return new Skill.Branch(id, 0, "", 0, way ? "ways" : "tree", way, points, gates, List.of(skills));
    }

    @Test
    void lowerRowsNeedRanksInTheBranch() {
        Skill a = at("a", 0, "", 1), b = at("b", 1, "", 1);
        Skill.Branch br = branch("x", false, 0, List.of(0, 2), a, b);
        assertEquals(SkillRules.Answer.GATE, SkillRules.check(b, br, Map.of("a", 1), 5, 5, List.of(br)));
        assertEquals(SkillRules.Answer.OK, SkillRules.check(b, br, Map.of("a", 2), 5, 5, List.of(br)));
    }

    @Test
    void onlyOneWayOfLife() {
        Skill a = at("a", 0, "", 1), b = at("b", 0, "", 1);
        Skill.Branch one = branch("one", true, 30, List.of(), a), two = branch("two", true, 30, List.of(), b);
        var all = List.of(one, two);
        assertEquals(SkillRules.Answer.POINTS, SkillRules.check(a, one, Map.of(), 5, 29, all));
        assertEquals(SkillRules.Answer.OK, SkillRules.check(a, one, Map.of(), 5, 30, all));
        assertEquals(SkillRules.Answer.WAY, SkillRules.check(b, two, Map.of("a", 1), 5, 40, all));
        assertEquals(SkillRules.Answer.OK, SkillRules.check(a, one, Map.of("a", 1), 5, 40, all));
    }

    @Test
    void deedsBringRanks() {
        Skill s = at("s", 0, "riders", 25);
        assertEquals(SkillRules.Answer.EARNED, SkillRules.check(s, branch("d", false, 0, List.of(), s), Map.of(), 5, 5, List.of()));
        assertEquals(0, SkillRules.earned(s, 24));
        assertEquals(1, SkillRules.earned(s, 25));
        assertEquals(2, SkillRules.earned(s, 75));
        assertEquals(3, SkillRules.earned(s, 9999));
        assertEquals(0.2, SkillRules.totals(List.of(s), Map.of(), Map.of("riders", 80.0)).get("x"), 1e-9);
    }

    @Test
    void keysOfActiveSkills() {
        var one = SkillRules.bind(SkillRules.bind(List.of(), 4, "a", 0), 4, "b", 1);
        assertEquals(List.of("a", "b", "", ""), one);
        assertEquals(List.of("b", "a", "", ""), SkillRules.bind(one, 4, "a", 1), "they change places");
        assertEquals(List.of("", "b", "", ""), SkillRules.bind(one, 4, "a", -1));
    }

    @Test
    void weaponsAreKnownByTheirNames() {
        assertEquals(WeaponClass.SWORD, WeaponClass.of("iron_gladius"));
        assertEquals(WeaponClass.SPEAR, WeaponClass.of("iron_triarii_spear"));
        assertEquals(WeaponClass.SPEAR, WeaponClass.of("pilum"));
        assertEquals(WeaponClass.AXE, WeaponClass.of("iron_rhomphaia"));
        assertEquals(WeaponClass.BOW, WeaponClass.of("longbow"));
        assertNull(WeaponClass.of("diamond_pickaxe"));
        assertNull(WeaponClass.of("bread"));
    }

    @Test
    void pointsGetDearer() {
        assertEquals(0, SkillRules.points(29));
        assertEquals(1, SkillRules.points(30));
        assertEquals(2, SkillRules.points(70));
        assertEquals(5, SkillRules.towardsNext(75), 1e-6);
        assertEquals(SkillRules.MOST, SkillRules.cost(500));
        assertTrue(SkillRules.points(1000) >= 10 && SkillRules.points(1000) <= 14, "a hundred soldiers: about a dozen points");
        assertTrue(SkillRules.points(14000) < 62 && SkillRules.points(14000) > 55, "the great heights take long: " + SkillRules.points(14000));
    }

    @Test
    void ranksNeedPointsAndTheSkillBefore() {
        Skill a = skill("a", 2, 0.03), b = skill("b", 1, 0.05, "a");
        Skill.Branch br = branch("x", false, 0, List.of(), a, b);
        assertEquals(SkillRules.Answer.LOCKED, SkillRules.check(b, br, Map.of(), 5, 5, List.of(br)));
        assertEquals(SkillRules.Answer.OK, SkillRules.check(b, br, Map.of("a", 1), 1, 5, List.of(br)));
        assertEquals(SkillRules.Answer.NO_POINTS, SkillRules.check(b, br, Map.of("a", 1), 0, 5, List.of(br)));
        assertEquals(SkillRules.Answer.MAXED, SkillRules.check(a, br, Map.of("a", 2), 5, 5, List.of(br)));
        assertEquals(0.11, SkillRules.totals(List.of(a, b), Map.of("a", 2, "b", 1), Map.of()).get("lifesteal"), 1e-9);
        assertEquals(0.06, SkillRules.totals(List.of(a, b), Map.of("a", 9), Map.of()).get("lifesteal"), 1e-9, "never more than the ranks there are");
    }

    @Test
    void soldiersCountMoreThanMonsters() {
        assertTrue(SkillRules.glory("infantry", false, false, 30, false) > SkillRules.glory(null, false, false, 20, true));
        assertTrue(SkillRules.glory("infantry", true, false, 60, false) > SkillRules.glory("cavalry", false, false, 40, false));
        assertEquals(0, SkillRules.glory(null, false, false, 10, false), "no glory for sheep");
        assertEquals(100, SkillRules.glory(null, false, false, 300, true));
    }
}
