package io.github.iixtapout.rebuildrome.military.cavalry;

/**
 * How riders fight, as plain geometry (unit-tested). Angles are Minecraft yaws in degrees: 0 = +z, 90 = −x; the
 * direction of a yaw is (−sin, cos).
 */
public final class RiderRules {
    private RiderRules() {}

    /** Circle of the horse archers round their target, and how near an enemy on foot or on horseback may come before they ride off. */
    public static final double CIRCLE = 13, TOO_CLOSE = 7, TOO_CLOSE_MOUNTED = 11;
    /** Run-up of a charge, and how far the rider goes on behind the enemy before he wheels. */
    public static final double RUN_UP = 12, RIDE_THROUGH = 15;
    /** A levelled spear front is never charged head on; the charge starts at least this far off its facing. */
    public static final double FLANK = 110;

    public enum Phase {
        /** Gaining distance, or riding round a spear front to its flank. */
        POSITION,
        CHARGE,
        THROUGH,
        /** No room for a charge (street, forest, thick of the fight): hand to hand. */
        MELEE
    }

    public static double wrap(double a) {
        a %= 360;
        return a >= 180 ? a - 360 : a < -180 ? a + 360 : a;
    }

    /** Yaw from (x, z) to (tx, tz). */
    public static double yawTo(double x, double z, double tx, double tz) {
        return Math.toDegrees(Math.atan2(-(tx - x), tz - z));
    }

    public static double turn(double from, double to, double most) {
        double d = wrap(to - from);
        return wrap(from + Math.max(-most, Math.min(most, d)));
    }

    /**
     * Heading of a rider who circles a point: along the circle, bent inwards when he is too far out and outwards when he
     * is too near. {@code side} +1 keeps the point on his left (the archer's bow hand), −1 on his right.
     */
    public static double circle(double yawToPoint, double distance, double radius, int side) {
        double off = Math.max(-1, Math.min(1, (distance - radius) / 6));
        if (distance > radius + 14) return wrap(yawToPoint + side * 12);
        return wrap(yawToPoint + side * (90 - 65 * off));
    }

    /** Riding away from a pursuer, still drifting along the circle so the group does not scatter in all directions. */
    public static double evade(double yawToThreat, int side) {
        return wrap(yawToThreat + side * 150);
    }

    /**
     * Side to ride round an enemy front: the way that leads out of its facing. {@code bearing} = yaw from the enemy to
     * the rider, {@code front} = facing of the enemy.
     */
    public static int wayRound(double bearing, double front) {
        return wrap(bearing - front) >= 0 ? -1 : 1;                    // side −1 lets the bearing grow
    }

    /** True if a charge from here is worth it: enough run-up, and not onto the points of a spear front. */
    public static boolean mayCharge(double distance, double bearing, Double front) {
        return distance >= RUN_UP && (front == null || Math.abs(wrap(bearing - front)) >= FLANK);
    }

    /**
     * Next phase of a lancer.
     *
     * @param hit    he struck his target in this charge
     * @param ticks  ticks in the current phase
     * @param ready  {@link #mayCharge} and a clear way
     */
    public static Phase next(Phase p, double distance, boolean hit, int ticks, boolean ready) {
        return switch (p) {
            case POSITION -> ready ? Phase.CHARGE : ticks > 160 ? Phase.MELEE : p;
            case CHARGE -> hit ? Phase.THROUGH : ticks > 80 ? Phase.MELEE : p;
            case THROUGH -> distance >= RIDE_THROUGH || ticks > 60 ? Phase.POSITION : p;
            case MELEE -> ticks > 100 ? Phase.POSITION : p;
        };
    }

    /** What a charge runs into. */
    public enum Front { NONE, SHIELDS, SPEARS }

    /** Strongest charge there is, and strongest against a player (who should not fall to a single blow). */
    public static final double FORCE = 0.45, FORCE_PLAYER = 0.25;

    /** Damage of a blow struck at the gallop ({@code speed} in blocks per tick); an ordered front takes its force. */
    public static double chargeDamage(double speed, Front front, boolean player) {
        double force = 1 + (player ? FORCE_PLAYER : FORCE) * Math.max(0, Math.min(1, (speed - 0.2) / 0.35));
        return switch (front) {
            case SPEARS -> Math.min(0.8, force);
            case SHIELDS -> Math.min(0.95, force);
            case NONE -> force;
        };
    }

    /**
     * The blow a foot soldier gets in as the rider thunders past him, as a share of his normal damage. This is what a
     * charge costs: against spears more than against swords, least of all against men caught from behind.
     *
     * @param off angle between his facing and the rider, degrees
     */
    public static double riposte(boolean spear, boolean archer, Front front, double off) {
        if (archer) return 0;
        double share = spear ? 0.9 : 0.85;
        if (front != Front.NONE) share += 0.1;
        return Math.abs(off) > 110 ? share * 0.4 : share;
    }

    /** Arrows in the quiver of a horse archer, and ticks until he has gathered new ones. Meanwhile he fights with the sword. */
    public static final int QUIVER = 16, REFILL = 400;
}
