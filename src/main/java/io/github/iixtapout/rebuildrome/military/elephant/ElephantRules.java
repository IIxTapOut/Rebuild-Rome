package io.github.iixtapout.rebuildrome.military.elephant;

/** What a war elephant can do, in numbers. Pure (unit-tested). */
public final class ElephantRules {
    private ElephantRules() {}

    public static final double HEALTH = 260, ARMOR = 12;
    /** Pace in blocks per tick: at ease, coming closer, charging. */
    public static final double WALK = 0.15, TROT = 0.2, CHARGE = 0.29;
    /** Distance between the middle of the animal and the man at which the trunk reaches him. */
    public static final double REACH = 3.5;
    /** A charge needs this much room; ticks between two blows with trunk and tusks; the same man is trampled again after this long. */
    public static final double RUN_UP = 7;
    public static final int BLOW = 30, TRAMPLE_AGAIN = 24;
    public static final double TRUNK = 21, SWEEP = 10;
    /** Below this share of health he bolts once; how long he runs, and how long after fire or the death of the mahout. */
    public static final double PANIC_BELOW = 0.35;
    public static final int PANIC = 160, PANIC_FIRE = 200, PANIC_ALONE = 260;
    /** Horses shy at this distance, for this long, and get used to it for this long. */
    public static final double SHY = 7;
    public static final int SHY_FOR = 24, SHY_AGAIN = 90;
    /** Share of the arrows that the tower keeps from its crew. */
    public static final double TOWER = 0.45;

    /** Damage of being run over: a slow animal pushes, a charging one crushes. */
    public static double trample(double speed) {
        return speed < 0.09 ? 0 : 3 + 34 * Math.min(0.32, speed);
    }

    /** True if a blow that leaves this share of health makes him bolt (once). */
    public static boolean bolts(double healthShare, boolean before) {
        return !before && healthShare > 0 && healthShare < PANIC_BELOW;
    }

    /** Share of all this that a player feels: nobody in iron should fall at a single blow. */
    public static final double PLAYER = 0.55;

    /** Course of a bolting animal: away from what hurt him, swaying to both sides. */
    public static double flight(double away, int ticks) {
        return away + 40 * Math.sin(ticks / 11.0);
    }

    /** Pace towards an enemy: a charge over free ground, the last steps in a push. */
    public static double pace(double distance) {
        return distance > RUN_UP ? CHARGE : distance > REACH ? TROT : 0.05;
    }

    /** War elephants a settlement of this tier keeps. */
    public static int garrison(int tier) {
        return tier >= 5 ? 2 : tier >= 4 ? 1 : 0;
    }
}
