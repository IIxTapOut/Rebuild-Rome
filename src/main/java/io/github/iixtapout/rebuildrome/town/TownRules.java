package io.github.iixtapout.rebuildrome.town;

/** The town in numbers: how long building takes, what it costs, who moves in and what they pay. Pure, unit-tested. */
public final class TownRules {
    private TownRules() {}

    /** Pieces of each {@link Stuff} and coins for what is neither (glass, lamps, cloth). */
    public record Cost(int wood, int stone, int brick, int marble, int coins, int blocks) {
        public static final Cost FREE = new Cost(0, 0, 0, 0, 0, 0);

        public int of(Stuff s) { return switch (s) { case WOOD -> wood; case STONE -> stone; case BRICK -> brick; case MARBLE -> marble; }; }

        /** @param saved percent the town's craftsmen save, by stuff */
        public Cost times(double factor, int[] saved) {
            return new Cost(round(wood * factor * keep(saved, 0)), round(stone * factor * keep(saved, 1)), round(brick * factor * keep(saved, 2)), round(marble * factor * keep(saved, 3)),
                    coins == 0 ? 0 : (int) Math.max(1, Math.round(coins * factor)), blocks);
        }

        private static double keep(int[] saved, int k) { return saved == null ? 1 : 1 - Math.min(60, saved[k]) / 100.0; }

        /** Prices look like prices: tens, from five hundred on fifties. */
        private static int round(double n) {
            if (n < 5) return 0;
            int step = n >= 500 ? 50 : 10;
            return (int) Math.max(step, Math.round(n / step) * step);
        }
    }

    /** A block of a building needs so much stuff: the hidden inside of walls is rubble. */
    public static final double SHARE = 0.5;

    /** Coins for 64 pieces bought when the storehouse has too little: delivered to the site they cost more than on the market. */
    public static int price(Stuff s) { return switch (s) { case WOOD, STONE -> 2; case BRICK -> 3; case MARBLE -> 5; }; }

    /** Coins for {@code missing} pieces from the merchants. */
    public static int buy(Stuff s, int missing) { return missing <= 0 ? 0 : (int) Math.ceil(missing * price(s) / 64.0); }

    /**
     * Seconds to raise a building of so many blocks. Large ones have more hands: a cottage takes one to two minutes, a temple five, the largest
     * arena some eight.
     */
    public static int seconds(int blocks, double speed) {
        return (int) Math.max(5, Math.round((20 + 4.2 * Math.sqrt(Math.max(0, blocks))) / Math.max(0.05, speed)));
    }

    /** Teams that build at the same time. */
    public static int crews(int fromYards) { return Math.clamp(2 + fromYards, 2, 6); }

    /** How fast the teams work with a master builder's yard of this level (0 = none). */
    public static double speed(int yard) { return 1 + 0.15 * Math.max(0, yard); }

    /** People a town of these homes keeps: an unhappy one stands half empty. */
    public static int room(int homes, int mood) { return (int) Math.floor(homes * (0.5 + 0.5 * Math.clamp(mood / 60.0, 0, 1)) + 1e-6); }

    /** What is added to or taken from the people within {@code seconds}. */
    public static double move(double people, int room, double seconds) {
        if (people < room) return Math.min(room, people + seconds / 12.0 * (1 + room / 40.0));
        return Math.max(room, people - seconds / 30.0);
    }

    /** 0–100: a town with houses only has 45. */
    public static int mood(int fromBuildings, int festive) { return Math.clamp(45 + fromBuildings + festive, 0, 100); }

    /** Coins a day. */
    public static int tax(double people, int mood, int percent, double factor) {
        return (int) Math.round(people * 0.6 * (0.5 + mood / 100.0) * (100 + percent) / 100.0 * factor);
    }

    /** Part of the price that comes back when a building site is given up. */
    public static double refund(double done) { return Math.clamp(1 - done, 0, 1); }
}
