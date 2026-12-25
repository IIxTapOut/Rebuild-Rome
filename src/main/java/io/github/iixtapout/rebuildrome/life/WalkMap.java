package io.github.iixtapout.rebuildrome.life;

import java.util.Arrays;

/**
 * Where one can walk in a town: height of the feet for every column of its streets and squares, NaN elsewhere. All ways to
 * one place are worked out once, as a field of directions everybody who goes there follows – a hundred people cost no more
 * than one. Pure data, no world access.
 */
public final class WalkMap {
    public final int w, d;
    public final float[] feet;
    /** Highest step between two columns. */
    public static final float STEP = 1.05f;
    /** In a field: here is the goal; no way from here. */
    public static final byte GOAL = 8, NONE = -1;
    static final int[] DX = {0, 1, 0, -1, 1, 1, -1, -1}, DZ = {-1, 0, 1, 0, -1, 1, 1, -1};

    public WalkMap(int w, int d) {
        this.w = w;
        this.d = d;
        feet = new float[w * d];
        Arrays.fill(feet, Float.NaN);
    }

    public boolean in(int x, int z) { return x >= 0 && z >= 0 && x < w && z < d; }

    public boolean open(int x, int z) { return in(x, z) && !Float.isNaN(feet[z * w + x]); }

    /** Can one step from column {@code i} in direction {@code k}? Diagonally only if both corners are free. */
    boolean step(int i, int k) {
        int x = i % w, z = i / w, nx = x + DX[k], nz = z + DZ[k];
        if (!open(nx, nz)) return false;
        if (Math.abs(feet[nz * w + nx] - feet[i]) > STEP) return false;
        return k < 4 || open(nx, z) && open(x, nz) && Math.abs(feet[z * w + nx] - feet[i]) <= STEP && Math.abs(feet[nz * w + x] - feet[i]) <= STEP;
    }

    /** Which way one can leave a column (bit k = direction k), and what it costs to enter it; worked out once, the town does not move. */
    private byte[] ways, costs;

    private void prepare() {
        ways = new byte[w * d];
        costs = new byte[w * d];
        for (int i = 0; i < ways.length; i++) {
            if (Float.isNaN(feet[i])) continue;
            int m = 0;
            for (int k = 0; k < 8; k++) if (step(i, k)) m |= 1 << k;
            ways[i] = (byte) m;
            costs[i] = (byte) (tight(i % w, i / w) ? 4 : 0);
        }
    }

    /** The ground has changed: everything is worked out anew. */
    public void changed() { ways = null; }

    /** Directions towards column {@code goal} from everywhere; people keep off the walls where there is room. */
    public byte[] field(int goal) { return field(goal, Integer.MAX_VALUE); }

    /** @param most cost up to which it is worked out (a step costs 5, beside a wall 9): the rest of a great city is too far away anyway */
    public byte[] field(int goal, int most) {
        byte[] dir = new byte[w * d];
        Arrays.fill(dir, NONE);
        if (Float.isNaN(feet[goal])) return dir;
        if (ways == null) prepare();
        int[] cost = new int[w * d], by = new int[8];
        for (int k = 0; k < 8; k++) by[k] = DZ[k] * w + DX[k];
        Arrays.fill(cost, Integer.MAX_VALUE);
        // Dijkstra with a ring of buckets: the costs of a step are small numbers
        int[][] bucket = new int[RING][64];
        int[] size = new int[RING];
        cost[goal] = 0;
        dir[goal] = GOAL;
        bucket[0][size[0]++] = goal;
        int left = 1;
        for (int c = 0; left > 0 && c <= most; c++) {
            int b = c % RING;
            for (int n = 0; n < size[b]; n++) {
                int i = bucket[b][n];
                left--;
                if (cost[i] != c) continue;
                int x = i % w;
                for (int k = 0; k < 8; k++) {
                    int j = i + by[k], nx = x + DX[k];
                    if (j < 0 || j >= cost.length || nx < 0 || nx >= w || cost[j] <= c || (ways[j] >> back(k) & 1) == 0) continue;
                    int to = c + (k < 4 ? 5 : 7) + costs[j];
                    if (to >= cost[j]) continue;
                    cost[j] = to;
                    dir[j] = (byte) back(k);
                    int e = to % RING;
                    if (size[e] == bucket[e].length) bucket[e] = Arrays.copyOf(bucket[e], size[e] * 2);
                    bucket[e][size[e]++] = j;
                    left++;
                }
            }
            size[b] = 0;
        }
        return dir;
    }

    private static final int RING = 16;

    private static int back(int k) { return k < 4 ? (k + 2) % 4 : 4 + (k - 4 + 2) % 4; }

    /** Beside a wall, a basin or a step nobody can take. */
    private boolean tight(int x, int z) { return !open(x - 1, z) || !open(x + 1, z) || !open(x, z - 1) || !open(x, z + 1); }

    /** Is the straight line between two points of the map free, without steps too high? */
    public boolean straight(double x0, double z0, double x1, double z1) {
        double dx = x1 - x0, dz = z1 - z0, far = Math.hypot(dx, dz);
        int n = (int) Math.ceil(far * 3);
        int last = (int) Math.floor(z0) * w + (int) Math.floor(x0);
        if (!open((int) Math.floor(x0), (int) Math.floor(z0))) return false;
        for (int s = 1; s <= n; s++) {
            double x = x0 + dx * s / n, z = z0 + dz * s / n;
            for (int side = -1; side <= 1; side += 2) {                  // as wide as a person
                int cx = (int) Math.floor(x - dz / far * 0.28 * side), cz = (int) Math.floor(z + dx / far * 0.28 * side);
                if (!open(cx, cz)) return false;
            }
            int i = (int) Math.floor(z) * w + (int) Math.floor(x);
            if (Math.abs(feet[i] - feet[last]) > STEP) return false;
            last = i;
        }
        return true;
    }

    /**
     * Next point to walk to for somebody at (x, z): as far along the field as he can see, so that he crosses a square
     * straight and does not walk in zigzags. Returns {x, z}, or null if there is no way.
     */
    public double[] ahead(byte[] field, double x, double z, int look) {
        int cx = (int) Math.floor(x), cz = (int) Math.floor(z);
        if (!in(cx, cz)) return null;
        int i = cz * w + cx;
        if (field[i] == NONE) {                                          // pushed off the way: the nearest column that leads on
            int best = -1;
            for (int k = 0; k < 8 && best < 0; k++) if (open(cx + DX[k], cz + DZ[k]) && field[(cz + DZ[k]) * w + cx + DX[k]] != NONE) best = (cz + DZ[k]) * w + cx + DX[k];
            return best < 0 ? null : new double[]{best % w + 0.5, best / w + 0.5};
        }
        int at = i, seen = i;
        for (int n = 0; n < look && field[at] != GOAL; n++) {
            at += DZ[field[at]] * w + DX[field[at]];
            if (n == 0 || straight(x, z, at % w + 0.5, at / w + 0.5)) seen = at; else break;
        }
        return new double[]{seen % w + 0.5, seen / w + 0.5};
    }

    /** The next column on the way. */
    public int towards(byte[] field, int at) { return field[at] == GOAL || field[at] == NONE ? at : at + DZ[field[at]] * w + DX[field[at]]; }

    /** As {@link #straight}, with room for more than one beside each other. */
    public boolean wide(double[] a, double[] b, double half) {
        double dx = b[0] - a[0], dz = b[1] - a[1], far = Math.hypot(dx, dz);
        if (far < 1e-6) return true;
        double sx = -dz / far * half, sz = dx / far * half;
        return straight(a[0], a[1], b[0], b[1]) && straight(a[0] + sx, a[1] + sz, b[0] + sx, b[1] + sz) && straight(a[0] - sx, a[1] - sz, b[0] - sx, b[1] - sz);
    }

    /** Length of the way in columns, −1 if there is none. */
    public int length(byte[] field, int from) {
        if (from < 0 || from >= field.length || field[from] == NONE) return -1;
        int n = 0;
        for (int at = from; field[at] != GOAL; n++) at += DZ[field[at]] * w + DX[field[at]];
        return n;
    }
}
