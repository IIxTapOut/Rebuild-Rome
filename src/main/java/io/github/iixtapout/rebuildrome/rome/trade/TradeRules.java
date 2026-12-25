package io.github.iixtapout.rebuildrome.rome.trade;

/**
 * Prices, storage and freight of the trading house in Rome (docs/systeme/handelshaus.md), without Minecraft.
 *
 * <p>The price of a ware is its usual price times {@code exp(mood + want - glut)}: the mood wanders from day to day and always comes home, the want grows
 * when a people that delivers it is at war or the city needs it, the glut is what the players have sold there and is eaten up again within days.
 */
public final class TradeRules {
    private TradeRules() {}

    public static final int DAYS = 12;
    /** What one load more on the market does to the price, and how much of it is left the next day. */
    static final double PER_LOAD = 0.055, LEFT = 0.72;
    /** What the merchants earn on a load they sell. */
    static final double SPREAD = 0.18;
    static final double WAR = 0.38, NEED = 0.25;

    /** Loads that find room in Rome, and what each further room costs. */
    public static final int[] ROOM = {8, 20, 40, 80}, ROOM_PRICE = {0, 60, 150, 320};
    public static final int WAGON = 8, WAGONS = 3, GUARDS = 4;

    /** Tomorrow's mood; {@code dice} is normally distributed. */
    public static double mood(double mood, double swing, double dice) { return Math.clamp(mood * 0.78 + dice * swing, -0.45, 0.45); }

    /** The want follows what is going on, not at once. */
    public static double want(double want, double goal) { return want + (goal - want) * 0.45; }

    public static double glut(double glut) { return Math.abs(glut) < 0.01 ? 0 : glut * LEFT; }

    /** What Rome pays for a load just now. */
    public static double price(double base, double mood, double want, double glut) { return base * Math.exp(Math.clamp(mood + want - glut, -0.9, 0.85)); }

    /** Denarii for so many loads, each a little less than the one before. */
    public static int sale(double base, double mood, double want, double glut, int loads, double factor) {
        double sum = 0;
        for (int k = 0; k < loads; k++) sum += price(base, mood, want, glut + k * PER_LOAD);
        return (int) Math.floor(sum * factor + 1e-6);
    }

    /** What so many loads cost, each a little more than the one before. */
    public static int purchase(double base, double mood, double want, double glut, int loads, double spread, double factor) {
        double sum = 0;
        for (int k = 0; k < loads; k++) sum += price(base, mood, want, glut - (k + 1) * PER_LOAD);
        return loads == 0 ? 0 : Math.max(1, (int) Math.ceil(sum * (1 + spread) * factor - 1e-6));
    }

    /** The merchants' share: less on market day, less for a friend of the mistress of the house. */
    public static double spread(boolean marketDay, boolean friend) { return SPREAD - (marketDay ? 0.09 : 0) - (friend ? 0.05 : 0); }

    /** Drivers and mules for so many loads over that way, and the guards. */
    public static int freight(int loads, double distance, int guards) { return loads == 0 ? 0 : (int) Math.ceil(wagons(loads) * (3 + distance / 500)) + guards * 4; }

    public static int wagons(int loads) { return (loads + WAGON - 1) / WAGON; }

    /** Chance that robbers whose camp lies by the road dare to attack. */
    public static double robbery(int guards) { return 0.45 * Math.pow(0.55, guards); }

    /** Chance that such a train is robbed on its way past so many camps. */
    public static double risk(int camps, int guards) { return camps == 0 ? 0 : robbery(guards); }

    /** What a customer pays who needs it by a certain day: more than the market, and the more the bigger the lot. */
    public static int reward(double base, int loads, double dice) { return (int) Math.round(base * loads * (1.35 + 0.3 * dice)); }

    /** Days for a delivery. */
    public static int days(int loads, double dice) { return 5 + loads / 4 + (int) (dice * 3); }
}
