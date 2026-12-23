package io.github.iixtapout.rebuildrome.skill;

import java.util.Collection;
import java.util.Map;

/**
 * Glory, points and ranks. Glory comes from enemies the player defeats himself (and a share from those his soldiers
 * defeat near him); it buys points, each a little dearer than the last. Pure (unit-tested).
 */
public final class SkillRules {
    private SkillRules() {}

    public static final int FIRST = 20, STEP = 1, MOST = 40;
    /** Share of the glory when one of the player's soldiers strikes the enemy down. */
    public static final double SOLDIERS_SHARE = 0.3;
    /** Denarii for starting over. */
    public static final int RESET_PRICE = 25;

    /** Glory needed for the n-th point (n from 1). */
    public static int cost(int n) {
        return Math.min(MOST, FIRST + STEP * (n - 1));
    }

    public static int points(double glory) {
        int n = 0;
        double left = glory + 1e-6;
        while (left >= cost(n + 1)) left -= cost(++n);
        return n;
    }

    /** Glory already gathered towards the next point. */
    public static double towardsNext(double glory) {
        int n = points(glory);
        for (int i = 1; i <= n; i++) glory -= cost(i);
        return Math.max(0, glory);
    }

    public static int spent(Map<String, Integer> ranks) {
        return ranks.values().stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * Glory by strength: health, armour and the force of a blow. Trained soldiers count more than beasts, riders, officers and
     * elites most; the great monsters are capped. Nothing for peaceful creatures.
     */
    public static double glory(boolean soldier, boolean mounted, boolean officer, boolean elite, boolean monster, double health, double armor, double damage) {
        if (!soldier && !monster) return 0;
        if (!soldier && health >= 150) return 150;                       // dragon, wither, warden
        double v = health / 6 + armor * 0.35 + damage * (soldier ? 0.5 : 0.7);
        if (soldier) v = (v + 4 + (mounted ? 4 : 0)) * (elite ? 1.6 : officer ? 1.4 : 1);
        return Math.min(150, Math.max(1, Math.round(v)));
    }

    /** Monsters whose danger does not show in health and blow: they shoot, burst, cast spells or bring others. 0 = use {@link #glory}. */
    public static double special(String monster) {
        return switch (monster) {
            case "creeper" -> 7;
            case "ghast", "shulker", "witch", "wither_skeleton" -> 9;
            case "breeze", "evoker" -> 12;
            case "elder_guardian" -> 40;
            default -> 0;
        };
    }

    /** Glory for deeds that are no single victory. */
    public static double deedGlory(String deed) {
        return switch (deed) {
            case "conquests" -> 150;
            case "triumphs" -> 80;
            case "monuments", "alliances", "tombs" -> 60;
            case "camps", "hunts" -> 40;
            case "orders" -> 20;
            case "buildings" -> 15;
            case "trades" -> 1;
            default -> 0;
        };
    }

    /**
     * Why a skill can (not) be learnt: LOCKED = needs another skill, GATE = more ranks in this branch, POINTS = more points
     * gathered altogether, WAY = another way of life was chosen, EARNED = only deeds bring it.
     */
    public enum Answer { OK, MAXED, NO_POINTS, LOCKED, GATE, POINTS, WAY, EARNED }

    public static Answer check(Skill s, Skill.Branch b, Map<String, Integer> ranks, int free, int points, Collection<Skill.Branch> all) {
        if (s.earned()) return Answer.EARNED;
        if (ranks.getOrDefault(s.id(), 0) >= s.ranks()) return Answer.MAXED;
        if (points < b.points()) return Answer.POINTS;
        if (b.way()) for (Skill.Branch o : all) if (o.way() && !o.id().equals(b.id()) && inBranch(o, ranks, Integer.MAX_VALUE) > 0) return Answer.WAY;
        for (String r : s.requires()) if (ranks.getOrDefault(r, 0) < 1) return Answer.LOCKED;
        if (inBranch(b, ranks, s.row()) < b.gate(s.row())) return Answer.GATE;
        return free < 1 ? Answer.NO_POINTS : Answer.OK;
    }

    /** Ranks bought in the rows of a branch above {@code row}. */
    public static int inBranch(Skill.Branch b, Map<String, Integer> ranks, int row) {
        int n = 0;
        for (Skill s : b.skills()) if (s.row() < row) n += Math.min(s.ranks(), ranks.getOrDefault(s.id(), 0));
        return n;
    }

    /** Deeds needed for the n-th rank of an earned skill. */
    public static int goal(Skill s, int rank) {
        return s.goal() * rank * (rank + 1) / 2;
    }

    /** Ranks that so many deeds have earned. */
    public static int earned(Skill s, double deeds) {
        int r = 0;
        while (r < s.ranks() && deeds + 1e-6 >= goal(s, r + 1)) r++;
        return r;
    }

    /** Ranks of a skill, bought or earned by deeds. */
    public static int rank(Skill s, Map<String, Integer> ranks, Map<String, Double> deeds) {
        return s.earned() ? earned(s, deeds.getOrDefault(s.deed(), 0.0)) : Math.min(s.ranks(), ranks.getOrDefault(s.id(), 0));
    }

    /** Puts an active skill on key {@code slot} (below 0: takes it off); whatever was there moves to its old key. */
    public static java.util.List<String> bind(java.util.List<String> slots, int size, String id, int slot) {
        java.util.List<String> s = new java.util.ArrayList<>(slots);
        while (s.size() < size) s.add("");
        boolean on = slot >= 0 && slot < size;
        int old = s.indexOf(id);
        if (old >= 0) s.set(old, on ? s.get(slot) : "");
        if (on) s.set(slot, id);
        return java.util.List.copyOf(s);
    }

    /** Sums of all effects for these ranks and deeds. */
    public static Map<String, Double> totals(Collection<Skill> skills, Map<String, Integer> ranks, Map<String, Double> deeds) {
        Map<String, Double> sums = new java.util.HashMap<>();
        for (Skill s : skills) {
            int r = rank(s, ranks, deeds);
            if (r > 0) sums.merge(s.effect(), s.amount() * r, Double::sum);
        }
        return sums;
    }

    /** Title for the points gathered so far. */
    public static String title(int points) {
        return points >= 110 ? "imperator" : points >= 80 ? "legatus" : points >= 55 ? "tribunus" : points >= 35 ? "centurio" : points >= 18 ? "optio"
                : points >= 6 ? "miles" : "tiro";
    }
}
