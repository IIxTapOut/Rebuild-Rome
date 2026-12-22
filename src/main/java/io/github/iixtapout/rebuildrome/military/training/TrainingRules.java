package io.github.iixtapout.rebuildrome.military.training;

/** What drill on the training ground brings. Pure (unit-tested). */
public final class TrainingRules {
    private TrainingRules() {}

    /** Minutes of drill until a man masters his focus; a centurion on the ground makes it a third faster. */
    public static final double MINUTES = 15, CENTURION = 1.5;
    /** Practice alone makes a Miles, never a Veteranus. */
    public static final double MOST_EXPERIENCE = 60, EXPERIENCE_PER_MINUTE = 2.5;
    /** Men that find room on one ground. */
    public static final int PLACES = 20;
    /** At full mastery: damage taken in close combat, damage of throws and shots, speed, damage of blows. */
    public static final double SHIELD = 0.10, THROW = 0.20, MARCH = 0.10, BLADE = 0.10;

    public enum Focus {
        SHIELD("shield"), THROW("throw"), MARCH("march"), BLADE("blade");

        public final String id;

        Focus(String id) { this.id = id; }

        public static Focus byId(String s) {
            for (Focus f : values()) if (f.id.equals(s)) return f;
            return null;
        }
    }

    /** Mastery (0–1) after so many seconds of drill. */
    public static double practise(double mastery, double seconds, boolean centurion) {
        return Math.min(1, Math.max(0, mastery) + seconds / (MINUTES * 60) * (centurion ? CENTURION : 1));
    }

    /** Experience gained by drill: none any more once he knows what the ground can teach. */
    public static double experience(double xp, double seconds, boolean centurion) {
        if (xp >= MOST_EXPERIENCE) return 0;
        return Math.min(MOST_EXPERIENCE - xp, seconds / 60 * EXPERIENCE_PER_MINUTE * (centurion ? CENTURION : 1));
    }

    /** Changing the focus: half of what he learnt before is gone, the rest helps with the new drill. */
    public static double change(double mastery) { return mastery / 2; }

    /** Is it time for drill? From sunrise until the evening. */
    public static boolean daytime(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t < 12000;
    }
}
