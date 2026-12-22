package io.github.iixtapout.rebuildrome.military.campaign;

/** Pure numbers of the campaigns (unit tests). Distances in blocks, times in ticks. */
public final class CampaignRules {
    private CampaignRules() {}

    public static final int MAX_MEN = 24, MAX_CAMPAIGNS = 6;
    /** Marching pace per tick on a road and across country (2.2 and 1.7 blocks per second). */
    public static final double PACE_ROAD = 0.11, PACE_FIELD = 0.085;
    /** The army deploys this far from the middle of a settlement (outside its walls) or of a colony. */
    public static final int DEPLOY_SETTLEMENT = 78, DEPLOY_COLONY = 95;
    /** Camp from dusk till dawn. */
    public static final int DUSK = 11800, DAWN = 23200;
    /** Ticks an army waits before an undefended colony (nobody of it at home) before it marches back. */
    public static final int PATIENCE = 48000;
    /** Longest real battle at a settlement; then the balance of forces decides. */
    public static final int BATTLE_LIMIT = 4800;
    /** Distance between two ranks on foot and half the width of the column; distance between beasts, which go in single file. */
    public static final double RANK = 1.9, FILE = 0.75, BEAST = 2.9;

    public static int men(int tier) {
        return Math.min(MAX_MEN, 6 + 3 * Math.max(1, tier));
    }

    /** Riders among the men (they lead the column). */
    public static int riders(int men, boolean horsePeople) {
        return horsePeople ? men / 2 : men >= 12 ? Math.min(4, men / 5) : 0;
    }

    public static boolean night(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= DUSK && t < DAWN;
    }

    /** In-game days the army is under way (it marches from dawn to dusk). */
    public static double days(double length, boolean road) {
        return length / (road ? PACE_ROAD : PACE_FIELD) / (24000 - (DAWN - DUSK));
    }

    /** Strength of an army in the field, on the scale of {@link io.github.iixtapout.rebuildrome.diplomacy.WarRules#strength}. */
    public static double strength(int tier, int men) {
        return tier * 8 + men * 2;
    }

    /** Chance per day of war that a realm without an army in the field sends one. */
    public static double launchChance(double aggression) {
        return Math.min(0.9, 0.35 + 0.4 * aggression);
    }

    /** Men left after a battle that was not fought out before the player's eyes. */
    public static int survivors(int men, boolean won) {
        return won ? Math.max(1, (int) Math.ceil(men * 0.7)) : (int) (men * 0.35);
    }

    /**
     * Place {@code i} in the column: {blocks behind the head, blocks to the right}. The riders lead in single file (two horses
     * abreast do not fit on a bridge), then the {@code foot} soldiers two by two, then the pack mules.
     */
    public static double[] place(int i, int riders, int foot) {
        if (i < riders) return new double[]{i * BEAST, 0};
        int k = i - riders;
        if (k < foot) return new double[]{riders * BEAST + (k / 2) * RANK, k % 2 == 0 ? -FILE : FILE};
        return new double[]{riders * BEAST + ((foot + 1) / 2) * RANK + (k - foot) * BEAST + 1, 0};
    }

    /**
     * Pace of a man who is {@code lag} blocks behind his place (negative = ahead of it): he hurries or waits, so the
     * column closes up by itself.
     */
    public static double pace(double marching, double lag) {
        return lag < -0.8 ? 0 : Math.max(0.04, Math.min(0.26, marching + lag * 0.035));
    }
}
