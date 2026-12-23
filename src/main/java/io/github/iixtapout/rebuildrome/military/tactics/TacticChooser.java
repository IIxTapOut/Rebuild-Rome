package io.github.iixtapout.rebuildrome.military.tactics;

import java.util.Collection;

/** Which tactic an AI commander orders. Pure (unit-tested). */
public final class TacticChooser {
    private TacticChooser() {}

    /**
     * @param shields    own foot soldiers with a shield
     * @param spears     own foot soldiers with a spear or pike
     * @param men        own foot soldiers altogether (without archers)
     * @param missiles   enemy archers and javelin men, {@code riders} enemy cavalry, {@code melee} the other enemies
     * @param distance   blocks to the nearest enemy
     * @param aggression culture personality 0…1: hotheads rather charge
     */
    public record Situation(int men, int shields, int spears, int missiles, int melee, int riders, double distance, double aggression) {
        int enemies() { return missiles + melee + riders; }
    }

    private static final double THRESHOLD = 0.4;

    public static double score(Tactic t, Situation s) {
        int e = s.enemies();
        if (e == 0) return 0;
        // a beaten enemy is pursued, and archers are run down once we are close
        if (t != Tactic.LOOSE && (e * 2 <= s.men() || s.missiles() * 10 >= e * 7 && s.distance() < 8)) return 0;
        double shot = s.missiles() / (double) e, horse = s.riders() / (double) e;
        return switch (t) {
            case LOOSE -> THRESHOLD;
            // under fire and nobody at the throat yet
            case TESTUDO -> s.shields() < t.minMen || s.missiles() < 2 || s.distance() < 6 ? 0 : 0.2 + 0.8 * shot;
            // for those who want the fight, and are not too few for it
            case WEDGE -> s.men() < t.minMen || e > s.men() * 1.3 || s.missiles() > 3 && s.distance() > 16 ? 0 : 0.2 + 0.45 * s.aggression() - 0.2 * shot;
            case PHALANX -> s.spears() < t.minMen ? 0 : 0.6 + 0.1 * horse - 0.3 * shot;
            case SHIELDWALL -> s.shields() < t.minMen ? 0 : 0.42 + 0.3 * shot + 0.3 * horse
                    + (e > s.men() * 1.2 ? 0.25 : 0) - 0.35 * s.aggression();
        };
    }

    /** Best tactic the people knows, {@link Tactic#LOOSE} if charging is better; changing needs a clear advantage. */
    public static Tactic choose(Collection<Tactic> known, Situation s, Tactic current) {
        Tactic best = Tactic.LOOSE;
        double bestScore = THRESHOLD;
        for (Tactic t : known) {
            double v = score(t, s);
            if (v > bestScore) { best = t; bestScore = v; }
        }
        if (best != current && current != Tactic.LOOSE && known.contains(current)) {
            double now = score(current, s);
            if (now > 0 && bestScore < now + 0.15) return current;
        }
        return best;
    }
}
