package io.github.iixtapout.rebuildrome.military.recruit;

/**
 * Pure rules of the auxiliaries: how many men a people sends, what they ask for and how fast new ones come forward.
 * Provinces send more and cheaper men than allies; both bring their own arms, so they cost denarii only.
 */
public final class AuxiliaRules {
    private AuxiliaRules() {}

    /** Share of a contingent that is ready again after one day. */
    static final double REFILL = 0.34;
    static final double PROVINCE_PRICE = 0.75;

    /** Men a town sends at most. */
    public static int contingent(int tier, boolean province) {
        int t = Math.clamp(tier, 1, 6);
        return province ? 2 + 2 * t : 1 + t;
    }

    /** Places for auxiliaries beside the legion: half of it again. */
    public static int limit(int armyLimit) { return (armyLimit + 1) / 2; }

    /** Which troops a town has to offer: elites only from great towns. */
    public static boolean offers(int roleMinTier, boolean elite, int tier) {
        return roleMinTier <= tier && (!elite || tier >= 4);
    }

    /** Hiring price in denarii before discounts. */
    public static int price(String role, int roleMinTier, boolean elite, boolean province) {
        int base = switch (role) {
            case "skirmisher" -> 5;
            case "archer", "infantry" -> 8;
            case "pikeman" -> 10;
            case "heavy_infantry" -> 16;
            case "cavalry" -> 16;
            case "horse_archer" -> 18;
            case "elephant" -> 80;
            default -> 10;
        };
        int p = role.equals("elephant") ? base : elite ? 36 : base + Math.max(0, roleMinTier - 1);
        return Math.max(1, (int) Math.round(p * (province ? PROVINCE_PRICE : 1)));
    }

    /** Men of a contingent of {@code size} that are still away after {@code days} more days. */
    public static double refill(double away, int size, double days) { return Math.max(0, away - size * REFILL * Math.max(0, days)); }
}
