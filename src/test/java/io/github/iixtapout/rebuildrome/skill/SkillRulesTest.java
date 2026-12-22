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
        assertEquals(0, SkillRules.points(19));
        assertEquals(1, SkillRules.points(20));
        assertEquals(2, SkillRules.points(41));
        assertEquals(5, SkillRules.towardsNext(46), 1e-6);
        assertEquals(SkillRules.MOST, SkillRules.cost(500));
    }

    /**
     * Finn, 22.12.: 30 points after 2.5 to 3 hours, 60 after about 5, the highest title after about 10. An hour of ordinary play
     * is taken as 400 glory (estimate, see docs/systeme/balance.md).
     */
    @Test
    void theClimbTakesHoursNotWeeks() {
        double hour = 400;
        assertTrue(hours(30, hour) >= 2 && hours(30, hour) <= 3, "30 points: " + hours(30, hour));
        assertTrue(hours(60, hour) >= 4.5 && hours(60, hour) <= 6, "60 points: " + hours(60, hour));
        assertTrue(hours(110, hour) >= 9 && hours(110, hour) <= 11, "110 points: " + hours(110, hour));
    }

    private static double hours(int points, double glory) {
        double sum = 0;
        for (int n = 1; n <= points; n++) sum += SkillRules.cost(n);
        return sum / glory;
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
    void everybodyCountsByHisStrength() {
        double zombie = monster(20, 2, 3), enderman = monster(40, 0, 7), ravager = monster(100, 0, 12), spider = monster(16, 0, 2);
        double velite = soldier(20, 4, 5), legionary = soldier(26, 12, 6), praetorian = SkillRules.glory(true, false, false, true, false, 40, 14, 7);
        assertTrue(zombie >= 5 && zombie <= 8, "zombie " + zombie);
        assertTrue(spider < zombie && zombie < enderman && enderman < ravager, spider + " " + zombie + " " + enderman + " " + ravager);
        assertTrue(zombie < velite && velite < legionary && legionary < praetorian, velite + " " + legionary + " " + praetorian);
        assertTrue(SkillRules.glory(true, true, false, false, false, 26, 12, 6) > legionary, "riders");
        assertEquals(0, SkillRules.glory(false, false, false, false, false, 10, 0, 0), "no glory for sheep");
        assertEquals(150, monster(500, 0, 30), "even a warden has a price");
        assertEquals(1, monster(4, 0, 0));
    }

    private static double monster(double health, double armor, double damage) { return SkillRules.glory(false, false, false, false, true, health, armor, damage); }

    private static double soldier(double health, double armor, double damage) { return SkillRules.glory(true, false, false, false, false, health, armor, damage); }
}
