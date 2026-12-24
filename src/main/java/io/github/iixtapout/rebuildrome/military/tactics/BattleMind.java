package io.github.iixtapout.rebuildrome.military.tactics;

/**
 * How a formation that has been let loose on the enemy behaves: it goes for him, breaks through, gathers and comes again, and
 * it cuts its way out before it is destroyed. Decisions only, pure (unit-tested); {@link FormationMind} carries them out.
 */
public final class BattleMind {
    private BattleMind() {}

    public enum Act {
        /** Looking for an enemy, going for him, shield to shield (a wedge: every man for himself in the broken line), breaking through. */
        SEEK, CLOSE, CLASH, THROUGH,
        /** Dressing the ranks before the next attack. */
        REFORM,
        /** Cutting the way out, getting back their breath. */
        RETREAT, REST;

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /**
     * What the leader sees.
     *
     * @param men, started men now and when the attack was ordered, {@code health} their average share of health
     * @param enemies  enemies within 14 blocks, {@code near} within 5 blocks of the block
     * @param sides    how many of the eight directions hold an enemy within 7 blocks
     * @param distance to the nearest enemy, {@link Double#MAX_VALUE} without one
     * @param arrived  the point of this leg is reached
     * @param breaks   the formation is made for breaking through (wedge)
     * @param stopped  it has not moved for a while although it should
     * @param free     the men fight one by one; enemies on all sides are nothing special then
     * @param ringed   ticks that enemies have been on most sides without a break
     */
    public record View(int men, int started, double health, int enemies, int near, int sides, double distance, double cohesion, boolean contact, boolean arrived, boolean breaks, boolean stopped, boolean free, int ringed) {}

    /** Enemies on this many of the eight sides are a ring; who rides or pushes through a crowd has that for a moment. */
    public static final int RING = 5, RING_TICKS = 45;

    /** Ticks after a retreat before the men can be driven off again. */
    public static final int STEADY = 300;

    /** Time to cut one's way out: surrounded, bled white or hopelessly outnumbered – but never from an enemy who is nearly beaten. */
    public static boolean mustWithdraw(View v) {
        if (v.enemies * 3 <= v.men || v.enemies < 3) return false;
        boolean surrounded = v.sides >= RING && v.ringed >= RING_TICKS && v.near >= Math.max(3, v.men * (v.free ? 1.4 : 0.7));
        boolean bled = v.men * 2 <= v.started && v.enemies * 10 >= v.men * 8;
        boolean hurt = v.health < 0.4 && v.enemies * 10 >= v.men * 7;
        return surrounded || bled || hurt || v.enemies >= v.men * 2.5;
    }

    /** The next step; {@code ticks} in the present one, {@code steady}: they have retreated only just now. */
    public static Act next(Act a, View v, int ticks, boolean steady) {
        if (a != Act.RETREAT && a != Act.REST && !steady && mustWithdraw(v)) return Act.RETREAT;
        return switch (a) {
            case RETREAT -> v.arrived || ticks > 260 ? Act.REST : a;
            case REST -> v.contact && ticks > 20 ? Act.CLASH : ticks > 80 && v.cohesion >= 0.75 && (v.health >= 0.7 || ticks > 300) ? Act.SEEK : a;
            case SEEK -> v.contact ? v.breaks ? Act.THROUGH : Act.CLASH : v.distance < Double.MAX_VALUE && (v.cohesion >= 0.7 || ticks > 60) ? Act.CLOSE : a;
            case CLOSE -> v.contact ? v.breaks ? Act.THROUGH : Act.CLASH : v.distance == Double.MAX_VALUE ? Act.SEEK : a;
            case CLASH -> !v.breaks ? !v.contact && ticks > 20 ? Act.SEEK : a : ticks > 40 && v.distance > 13 ? Act.REFORM : a;
            // the shock is spent: now the men are among them, and there every one of them is worth more than in the ranks
            case THROUGH -> v.arrived || ticks > 90 || v.stopped && ticks > 30 ? Act.CLASH : a;
            case REFORM -> v.cohesion >= 0.8 && ticks > 15 || ticks > 90 ? Act.SEEK : a;
        };
    }

    /** The direction (0–7) with the fewest enemies, counting the neighbours half; ties go to the way back ({@code home}). */
    public static int wayOut(double[] weight, int home) {
        int best = home;
        double bw = Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            double off = Math.abs(((i - home) % 8 + 12) % 8 - 4);
            double w = weight[i] + 0.5 * (weight[(i + 1) % 8] + weight[(i + 7) % 8]) + 0.1 * off;
            if (w < bw - 1e-9) { bw = w; best = i; }
        }
        return best;
    }

    /** What a direction that is blocked after {@code free} of {@code far} blocks weighs against the enemies in the other ones. */
    public static double obstacle(double free, double far) { return free >= far ? 0 : 8 * (1 - free / far); }

    /** Sector of a direction given as Minecraft yaw. */
    public static int sector(double yaw) { return (int) Math.floorMod(Math.round(yaw / 45), 8L); }

    /**
     * Worth of an enemy as the point of the attack: near, in company, and archers rather than spears; {@code front}: his
     * formation shows us its shields or points.
     */
    public static double worth(double distance, int company, boolean shoots, boolean spear, boolean front, boolean mounted) {
        double w = -distance * (mounted ? 0.07 : 0.14) + Math.min(6, company) * 0.35;
        if (shoots) w += mounted ? 3 : 1.2;
        if (spear) w -= mounted ? 2 : 0.3;
        if (front) w -= mounted ? 3 : 0.8;
        return w;
    }

    /**
     * Going round a front: true if the attack should first gain the flank. {@code bearing}: yaw from the enemy to us,
     * {@code facing}: where he looks.
     */
    public static boolean goRound(double bearing, double facing, double distance) {
        return distance > 9 && Math.abs(TacticRules.wrap(bearing - facing)) < 70;
    }
}
