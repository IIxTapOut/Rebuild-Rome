package io.github.iixtapout.rebuildrome.trade.caravan;

/** Pure caravan numbers (unit tests). */
public final class CaravanRules {
    private CaravanRules() {}

    /** Walking pace of a loaded caravan in blocks per tick (≈ 2 blocks/s). */
    public static final double SPEED = 0.1;
    public static final int MIN_DISTANCE = 150, MAX_DISTANCE = 1400, MAX_CARAVANS = 8;

    public static long duration(double distance) {
        return Math.max(600, Math.round(distance / SPEED));
    }

    /** Roads make caravans a third faster. */
    public static long durationOnRoad(double distance) {
        return Math.max(600, Math.round(distance / (SPEED * 1.33)));
    }

    /** Share of the way done at {@code now} (0..1). */
    public static double progress(long start, long end, long now) {
        if (end <= start) return 1;
        return Math.max(0, Math.min(1, (double) (now - start) / (end - start)));
    }

    /** Chance per in-game day that a realm sends a caravan on this route ("WAR", "HOSTILE", "NEUTRAL", "TRADE", "ALLIANCE"). */
    public static double dailyChance(String status, double distance) {
        if (distance < MIN_DISTANCE || distance > MAX_DISTANCE) return 0;
        return switch (status) {
            case "ALLIANCE" -> 0.6;
            case "TRADE" -> 0.5;
            case "NEUTRAL" -> 0.15;
            default -> 0;
        };
    }

    /** Distance of a point to the straight route a→b (all in block coordinates, 2D). */
    public static double distanceToRoute(double ax, double az, double bx, double bz, double px, double pz) {
        double dx = bx - ax, dz = bz - az, len2 = dx * dx + dz * dz;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (pz - az) * dz) / len2));
        return Math.hypot(ax + t * dx - px, az + t * dz - pz);
    }
}
