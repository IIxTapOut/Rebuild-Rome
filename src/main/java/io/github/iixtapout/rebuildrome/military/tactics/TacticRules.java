package io.github.iixtapout.rebuildrome.military.tactics;

/**
 * What a formation is worth in numbers. Everything scales with cohesion (share of men in their places): a block that is
 * just forming up, wheeling over broken ground or thinned out protects nobody. Deliberately not overpowering – each
 * tactic has an open side. Pure (unit-tested).
 */
public final class TacticRules {
    private TacticRules() {}

    /** Half angle of the protected front, degrees. */
    public static final double FRONT = 65, REAR = 120;

    /** 0 below 40 % of the men in place, 1 from 80 %. */
    public static double effect(double cohesion) {
        return Math.max(0, Math.min(1, (cohesion - 0.4) / 0.4));
    }

    /** Chance that an arrow, sling stone or javelin is stopped by the shields. {@code angle}: 0 = from the front. */
    public static double missileBlock(Tactic t, double angle, double cohesion) {
        double a = Math.abs(angle);
        double chance = switch (t) {
            case TESTUDO -> a <= REAR ? 0.97 : 0.9;                 // closed on all sides: the answer to archers, on foot or on horseback
            case SHIELDWALL -> a <= FRONT ? 0.7 : 0;
            case PHALANX -> a <= FRONT ? 0.35 : 0;
            case WEDGE -> a <= FRONT ? 0.3 : 0;
            case LOOSE -> 0;
        };
        return chance * effect(cohesion);
    }

    /** Factor on melee damage taken. */
    public static double meleeTaken(Tactic t, double angle, double cohesion) {
        double a = Math.abs(angle);
        double f = switch (t) {
            case TESTUDO -> a <= REAR ? 0.8 : 1.2;
            case SHIELDWALL -> a <= FRONT ? 0.7 : a >= REAR ? 1.15 : 1.0;
            case PHALANX -> a <= FRONT ? 0.62 : a >= REAR ? 1.3 : 1.15;
            case WEDGE -> a <= FRONT ? 0.85 : a >= REAR ? 1.3 : 1.15;
            case LOOSE -> 1.0;
        };
        // the open side stays open however good the order is
        return f > 1 ? f : 1 + (f - 1) * effect(cohesion);
    }

    /** Factor on melee damage dealt by a man in the block. */
    public static double meleeDealt(Tactic t, boolean targetMounted, double cohesion) {
        return switch (t) {
            case TESTUDO -> 0.7;                                    // hardly room to swing
            case PHALANX -> targetMounted ? 1 + 0.15 * effect(cohesion) : 1.0;
            case WEDGE -> 1 + 0.2 * effect(cohesion);                // everybody pushes the same way
            default -> 1.0;
        };
    }

    /** From this cohesion on a phalanx stops a wedge at the points of its spears. */
    public static final double SOLID = 0.6;

    /** Men who have just broken a line fight with the swing of it for a while. */
    public static final double SWING = 1.15;
    public static final int SWING_TICKS = 200;

    /** Reach (centre to centre) of a man in the block. */
    public static double reach(FormationLayout.Kind kind) {
        return switch (kind) {
            case PIKE -> 5.2;
            case SHIELD_SPEAR, SPEAR -> 3.7;
            default -> 2.6;
        };
    }

    /** True if a man of this stance can strike at all from his place. */
    public static boolean strikes(Stance s, FormationLayout.Kind kind) {
        return switch (s) {
            case SPEAR_UP -> false;
            case SHIELD_ROOF, SHIELD_HIGH -> kind == FormationLayout.Kind.SHIELD_SPEAR || kind == FormationLayout.Kind.PIKE;
            default -> true;
        };
    }

    /** Turns {@code from} towards {@code to} by at most {@code step} degrees (both any range; result −180…180). */
    public static double turnTowards(double from, double to, double step) {
        double d = wrap(to - from);
        return wrap(from + Math.max(-step, Math.min(step, d)));
    }

    public static double wrap(double a) {
        a = a % 360;
        if (a >= 180) a -= 360;
        if (a < -180) a += 360;
        return a;
    }
}
