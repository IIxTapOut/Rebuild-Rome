package io.github.iixtapout.rebuildrome.life;

import java.util.random.RandomGenerator;

/** The day of a town in numbers: how many people are out at which hour, and what they are about. Pure, unit-tested. */
public final class LifeRules {
    private LifeRules() {}

    /** What somebody leaves the house for. */
    public enum Role {
        /** To the fountain with an amphora, and home again. */
        WATER,
        /** To the market, along the stalls, home with a full basket. */
        SHOPPER,
        /** Stands behind a stall as long as the market is open. */
        SELLER,
        /** A walk through gardens and squares, a rest on a bench, a chat. */
        STROLLER,
        /** Two or three who walk and talk together. */
        COMPANY,
        /** Father or mother with a child by the hand. */
        FAMILY,
        /** Children who chase each other round a square. */
        CHILDREN,
        /** Prayer at a temple or a shrine. */
        WORSHIPPER,
        /** Comes in through a gate, looks around, trades, leaves through a gate. */
        TRAVELLER,
        /** Carries timber and stone to a building site. */
        PORTER,
        /** Night watch with lanterns. */
        WATCH
    }

    /** Ticks of a Minecraft day: 0 = 6 a.m. */
    public static final int NOON = 6000, DUSK = 12200, NIGHT = 13400, DAWN = 23200;

    private static final int[] HOUR = {0, 1500, 4500, 6500, 7800, 10500, 12000, 13200, 14200, 18000, 22600, 23500, 24000};
    private static final double[] OUT = {0.55, 0.95, 1.0, 0.7, 0.85, 1.0, 0.95, 0.45, 0.16, 0.10, 0.10, 0.35, 0.55};

    /** Share of the people who go out that are out at this time of day. */
    public static double out(long dayTime, boolean raining) {
        int t = (int) Math.floorMod(dayTime, 24000L);
        int k = 1;
        while (HOUR[k] < t) k++;
        double f = (t - HOUR[k - 1]) / (double) (HOUR[k] - HOUR[k - 1]), v = OUT[k - 1] + (OUT[k] - OUT[k - 1]) * f;
        return raining ? Math.min(v, 0.25) : v;
    }

    /** People in the streets at the liveliest hour. */
    public static int crowd(int houses, int tier, int citizens, double factor, int most) {
        double n = 4 + tier * 4 + Math.min(houses, 40) * 0.5 + Math.min(citizens, 80) * 0.15;
        return (int) Math.round(Math.max(0, Math.min(most, n * factor)));
    }

    public static boolean night(long dayTime) {
        int t = (int) Math.floorMod(dayTime, 24000L);
        return t > NIGHT && t < DAWN;
    }

    /** How likely each role is at this hour (order of {@link Role}); what the town has no place for gets 0 from the caller. */
    public static double[] weights(long dayTime, boolean raining) {
        int t = (int) Math.floorMod(dayTime, 24000L);
        if (t > NIGHT && t < DAWN) return new double[]{0, 0, 0, 0.4, 0.3, 0, 0, 0, 0, 0, 1.6};
        if (raining) return new double[]{0.2, 0.6, 0.8, 0, 0.1, 0, 0, 0.4, 0.5, 0.2, 0};
        boolean morning = t < 4500 || t >= DAWN, noon = t >= 4500 && t < 7500, evening = t >= 10800;
        if (morning) return new double[]{1.6, 1.5, 3.0, 0.5, 0.5, 0.5, 0.5, 0.9, 0.8, 0.9, 0};
        if (noon) return new double[]{0.6, 0.9, 2.0, 1.2, 0.9, 0.7, 0.8, 0.3, 0.7, 0.4, 0};
        if (!evening) return new double[]{0.7, 1.0, 2.0, 1.4, 1.2, 0.9, 1.1, 0.5, 0.9, 0.7, 0};
        return new double[]{0.5, 0.2, 0, 2.0, 1.9, 1.3, 0.8, 0.7, 0.2, 0, 0};
    }

    public static Role choose(double[] weights, RandomGenerator rnd) {
        double sum = 0;
        for (double v : weights) sum += v;
        if (sum <= 0) return null;
        double r = rnd.nextDouble() * sum;
        for (int k = 0; k < weights.length; k++) {
            r -= weights[k];
            if (r < 0) return Role.values()[k];
        }
        return Role.values()[weights.length - 1];
    }

    /** Blocks per tick: an easy walk, old people slower, children and messengers quicker. */
    public static double pace(Role role, boolean child, double temper) {
        double v = switch (role) {
            case STROLLER, COMPANY, FAMILY -> 0.062;
            case WATCH -> 0.066;
            case PORTER, TRAVELLER -> 0.084;
            default -> 0.078;
        };
        return v * (0.88 + 0.24 * temper) * (child && role == Role.CHILDREN ? 1.9 : 1);
    }
}
