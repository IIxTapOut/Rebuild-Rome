package io.github.iixtapout.rebuildrome.skill;

import java.util.Collection;
import java.util.Map;

/**
 * Glory, points and ranks. Glory comes from enemies the player defeats himself (and a share from those his soldiers
 * defeat near him); it buys points, each a little dearer than the last. Pure (unit-tested).
 */
public final class SkillRules {
    private SkillRules() {}

    public static final int FIRST = 30, STEP = 10, MOST = 200;
    /** Share of the glory when one of the player's soldiers strikes the enemy down. */
    public static final double SOLDIERS_SHARE = 0.2;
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

    /** A soldier is worth more the better he is; monsters little, so that nobody has to farm them. */
    public static double glory(String type, boolean elite, boolean officer, double maxHealth, boolean monster) {
        if (type != null) return (elite ? 25 : officer ? 20 : switch (type) {
            case "cavalry", "horse_archer", "heavy_infantry" -> 14;
            case "archer", "skirmisher" -> 8;
            default -> 10;
        });
        if (!monster) return 0;
        return maxHealth >= 150 ? 100 : Math.min(15, Math.ceil(maxHealth / 10));
    }

    public enum Answer { OK, MAXED, NO_POINTS, LOCKED }

    public static Answer check(Skill s, Map<String, Integer> ranks, int free) {
        if (ranks.getOrDefault(s.id(), 0) >= s.ranks()) return Answer.MAXED;
        for (String r : s.requires()) if (ranks.getOrDefault(r, 0) < 1) return Answer.LOCKED;
        return free < 1 ? Answer.NO_POINTS : Answer.OK;
    }

    /** Sum of an effect over all learnt ranks. */
    public static double total(Collection<Skill> skills, Map<String, Integer> ranks, String effect) {
        double sum = 0;
        for (Skill s : skills) if (s.effect().equals(effect)) sum += s.amount() * Math.min(s.ranks(), ranks.getOrDefault(s.id(), 0));
        return sum;
    }

    /** Title for the points gathered so far. */
    public static String title(int points) {
        return points >= 80 ? "imperator" : points >= 60 ? "legatus" : points >= 42 ? "tribunus" : points >= 28 ? "centurio" : points >= 16 ? "optio"
                : points >= 6 ? "miles" : "tiro";
    }
}
