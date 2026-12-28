package io.github.iixtapout.rebuildrome.mare;

/**
 * The faces of gorges and single rocks. A height for every column can only make curtains; here the wall itself is worked: beds of hard rock stand out, soft
 * ones lie back, so there are ledges, niches and overhangs. Pure: a piece of land in, solid or not for every block out.
 */
final class MareRock {
    /** How far beds may stand out or lie back, and how far around a column the land has to be known for that. */
    static final int REACH = 6;

    private final int x0, z0, n, side;
    private final double[] h;

    /** @param n breadth of the square whose north-western column is {@code x0}, {@code z0} */
    MareRock(MareMap map, int x0, int z0, int n) {
        this.x0 = x0;
        this.z0 = z0;
        this.n = n;
        side = n + 2 * REACH + 2;
        h = new double[side * side];
        for (int k = 0; k < side; k++) for (int i = 0; i < side; i++) h[k * side + i] = map.ground(x0 - REACH - 1 + i + 0.5, z0 - REACH - 1 + k + 0.5);
    }

    private double raw(int i, int k) { return h[k * side + i]; }

    private double at(double i, double k) {
        i = Math.max(0, Math.min(side - 1.001, i));
        k = Math.max(0, Math.min(side - 1.001, k));
        int a = (int) i, b = (int) k;
        double u = i - a, v = k - b;
        return (raw(a, b) * (1 - u) + raw(a + 1, b) * u) * (1 - v) + (raw(a, b + 1) * (1 - u) + raw(a + 1, b + 1) * u) * v;
    }

    /** Height of the land at a column of the square before its face is worked. */
    double height(int x, int z) { return raw(x - x0 + REACH + 1, z - z0 + REACH + 1); }

    /** Lowest and highest block of a column that may be changed: {lo, hi}; lo > hi = no wall here. {@code lean} receives the way uphill and the steepness. */
    int[] span(int x, int z, double[] lean) {
        int i = x - x0 + REACH + 1, k = z - z0 + REACH + 1;
        double dx = (at(i + 3, k) - at(i - 3, k)) / 6, dz = (at(i, k + 3) - at(i, k - 3)) / 6, s = Math.hypot(dx, dz);
        lean[2] = s;
        if (s < 1.1) return new int[]{1, 0};
        lean[0] = dx / s;
        lean[1] = dz / s;
        double lo = raw(i, k), hi = lo;
        for (int q = 1; q <= REACH - 1; q++) {
            hi = Math.max(hi, at(i + lean[0] * q, k + lean[1] * q));
            lo = Math.min(lo, at(i - lean[0] * q, k - lean[1] * q));
        }
        return new int[]{Math.max(MareMap.SEA + 1, (int) Math.floor(lo)), (int) Math.floor(hi)};
    }

    /** Is there rock at this block of a wall? */
    boolean solid(int x, int y, int z, double[] lean) {
        double much = Math.min(1, (lean[2] - 1.1) / 1.2) * Math.min(1, (y - MareMap.SEA) / 5.0), slow = 1.5 * MareMap.fbm(x / 70.0, z / 70.0, 2, 281);
        double bed = MareMap.fbm(y / 6.5 + slow, 0.37 + x / 160.0 + z / 160.0, 2, 283), knobs = MareMap.fbm(x / 9.0 + y / 14.0, z / 9.0 - y / 11.0, 2, 293), thin = MareMap.fbm(y / 2.6 + slow, x / 60.0 - z / 60.0, 1, 307);
        double out = much * (4.6 * bed + 2.4 * knobs + 0.9 * thin);
        out = Math.max(-REACH + 1, Math.min(REACH - 1, out));
        return at(x - x0 + REACH + 1 + lean[0] * out, z - z0 + REACH + 1 + lean[1] * out) >= y;
    }
}
