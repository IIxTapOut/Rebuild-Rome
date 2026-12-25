package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The line of the city wall: the ground the city covers, rounded to long straight sides. The outermost columns of the
 * region are the axis of the wall. Every side is long enough for its corner towers, a gate or a stretch of curtain.
 */
final class Outline {
    /** Shortest side of the wall between two corners. */
    static final int MIN_SIDE = 26;
    /** Distance between the axis of the wall and the blocks behind it: half the wall, a strip of grass, the lane, a kerb. */
    static final int BELT = 10;
    /** The lane runs this far behind the axis. */
    static final int LANE_NEAR = 7, LANE_FAR = 9;

    final int w, d;
    final boolean[] in;

    /**
     * A side of the wall, walked clockwise. {@code line} = its z (when it runs along x) or x; the axis goes from
     * {@code from} to {@code to} (corner to corner, in walking direction); {@code out} = world side it looks to.
     */
    record Side(boolean alongX, int line, int from, int to, int out) {
        int length() { return Math.abs(to - from) + 1; }
        int lo() { return Math.min(from, to); }
        int hi() { return Math.max(from, to); }
        /** The column {@code inwards} blocks behind the axis at position {@code at}. */
        int x(int at, int inwards) { return alongX ? at : line - Lot.DX[out] * inwards; }
        int z(int at, int inwards) { return alongX ? line - Lot.DZ[out] * inwards : at; }
    }

    private final CityMap map;

    Outline(CityMap map) {
        this.map = map;
        this.w = map.w;
        this.d = map.d;
        this.in = new boolean[w * d];
    }

    void fill(Rect r) {
        for (int z = Math.max(0, r.minZ()); z <= Math.min(d - 1, r.maxZ()); z++)
            Arrays.fill(in, z * w + Math.max(0, r.minX()), z * w + Math.min(w - 1, r.maxX()) + 1, true);
    }

    /** Houses near the city that stand already come inside the wall, together with the ground between. */
    void takeIn(java.util.List<Rect> houses, int reach) {
        for (boolean more = true; more; ) {
            more = false;
            for (Rect h : houses) {
                Rect need = h.expand(BELT + 1);
                if (all(need) || need.minX() < 14 || need.minZ() < 14 || need.maxX() > w - 15 || need.maxZ() > d - 15) continue;
                int best = reach + 1, bx = 0, bz = 0;
                for (int z = Math.max(0, h.minZ() - reach); z <= Math.min(d - 1, h.maxZ() + reach); z++)
                    for (int x = Math.max(0, h.minX() - reach); x <= Math.min(w - 1, h.maxX() + reach); x++) {
                        if (!in[z * w + x]) continue;
                        int far = Math.max(Math.max(h.minX() - x, x - h.maxX()), Math.max(h.minZ() - z, z - h.maxZ()));
                        if (far < best) { best = far; bx = x; bz = z; }
                    }
                if (best > reach) continue;
                fill(new Rect(Math.min(need.minX(), bx), Math.min(need.minZ(), bz), Math.max(need.maxX(), bx), Math.max(need.maxZ(), bz)));
                more = true;
            }
        }
    }

    private boolean all(Rect r) {
        for (int z = Math.max(0, r.minZ()); z <= Math.min(d - 1, r.maxZ()); z++)
            for (int x = Math.max(0, r.minX()); x <= Math.min(w - 1, r.maxX()); x++) if (!in[z * w + x]) return false;
        return true;
    }

    boolean has(int x, int z) { return x >= 0 && z >= 0 && x < w && z < d && in[z * w + x]; }

    /** Closes holes and makes every side at least {@link #MIN_SIDE} long by adding ground. */
    List<Side> straighten() {
        join();
        for (int round = 0; round < 400; round++) {
            fillHoles();
            List<int[]> v = corners();
            int n = v.size(), worst = -1, shortest = MIN_SIDE;
            for (int i = 0; i < n; i++) {
                int len = length(v.get(i), v.get((i + 1) % n));
                if (len < shortest && n > 4) { shortest = len; worst = i; }
            }
            if (worst < 0) return sides(v);
            int[] a = v.get(worst), b = v.get((worst + 1) % n), p = v.get((worst + n - 1) % n), q = v.get((worst + 2) % n);
            int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);      // walking direction; outside is to the left
            int ox = dz, oz = -dx;
            boolean ca = concave(p, a, b), cb = concave(a, b, q);
            int more = MIN_SIDE - shortest;
            if (ca && cb) {                                                             // a notch: fill it up to the nearer shoulder
                int depth = Math.min(length(p, a), length(b, q));
                corner(a, b, ox * depth, oz * depth);
            } else if (!ca && !cb) {                                                    // a narrow spur: widen it to one side
                cheaper(new int[][]{p, a, {-dx * more, -dz * more}}, new int[][]{b, q, {dx * more, dz * more}});
            } else if (ca) {                                                            // a step: move the lower side up, or the higher one further out
                cheaper(new int[][]{p, a, {dx * shortest, dz * shortest}}, new int[][]{b, q, {dx * more, dz * more}});
            } else {
                cheaper(new int[][]{b, q, {-dx * shortest, -dz * shortest}}, new int[][]{p, a, {-dx * more, -dz * more}});
            }
        }
        return sides(corners());
    }

    /** Of two ways to move a side (from, to, by) the one that takes in less ground, water counting many times over. */
    private void cheaper(int[][] m, int[][] n) {
        int[][] k = cost(swept(m[0], m[1], m[2][0], m[2][1])) <= cost(swept(n[0], n[1], n[2][0], n[2][1])) ? m : n;
        corner(k[0], k[1], k[2][0], k[2][1]);
    }

    private double cost(Rect r) {
        double c = 0;
        for (int z = r.minZ(); z <= r.maxZ(); z += 2)
            for (int x = r.minX(); x <= r.maxX(); x += 2) {
                if (!map.in(x, z)) { c += 60; continue; }
                int i = z * w + x;
                c += map.shore[i] < 4 || map.fixed[i] ? 25 : 1;
                if (map.in(x + 6, z + 6)) c += 0.5 * Math.max(0, Math.abs(map.smooth[i + 6] - map.smooth[i]) + Math.abs(map.smooth[i + 6 * w] - map.smooth[i]) - 5);   // steep rock
            }
        return c;
    }

    /** Fills the rectangle swept by the side a–b (corner coordinates) moved by (mx, mz). */
    private void corner(int[] a, int[] b, int mx, int mz) { fill(swept(a, b, mx, mz)); }

    private static Rect swept(int[] a, int[] b, int mx, int mz) {
        int x0 = Math.min(Math.min(a[0], b[0]), Math.min(a[0] + mx, b[0] + mx)), x1 = Math.max(Math.max(a[0], b[0]), Math.max(a[0] + mx, b[0] + mx));
        int z0 = Math.min(Math.min(a[1], b[1]), Math.min(a[1] + mz, b[1] + mz)), z1 = Math.max(Math.max(a[1], b[1]), Math.max(a[1] + mz, b[1] + mz));
        return new Rect(x0, z0, x1 - 1, z1 - 1);
    }

    private static int length(int[] a, int[] b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]); }

    /** Walking clockwise with the city on the right, a left turn is a corner that points inwards. */
    private static boolean concave(int[] p, int[] a, int[] b) {
        return (a[0] - p[0]) * (b[1] - a[1]) - (a[1] - p[1]) * (b[0] - a[0]) < 0;
    }

    /** A quarter that lies apart, joined to the rest by a street only, comes inside the same wall: the ground in between is taken in. */
    private void join() {
        for (int[] gap = gap(); gap != null; gap = gap())
            fill(new Rect(Math.min(gap[0], gap[2]), Math.min(gap[1], gap[3]), Math.max(gap[0], gap[2]), Math.max(gap[1], gap[3])).expand(MIN_SIDE / 2));
    }

    /** The shortest way {x, z, x, z} between the first quarter found and any other one; null if all of them hang together. */
    private int[] gap() {
        int first = 0;
        while (first < in.length && !in[first]) first++;
        if (first == in.length) return null;
        int[] from = new int[in.length];                                                    // where the search came from, 0 = unknown
        ArrayDeque<Integer> q = new ArrayDeque<>(List.of(first)), rim = new ArrayDeque<>();
        from[first] = first + 1;
        while (!q.isEmpty()) {
            int i = q.poll();
            rim.add(i);
            for (int k = 0; k < 4; k++) {
                int x = i % w + Lot.DX[k], z = i / w + Lot.DZ[k], j = z * w + x;
                if (has(x, z) && from[j] == 0) { from[j] = j + 1; q.add(j); }
            }
        }
        while (!rim.isEmpty()) {
            int i = rim.poll();
            for (int k = 0; k < 4; k++) {
                int x = i % w + Lot.DX[k], z = i / w + Lot.DZ[k], j = z * w + x;
                if (x < 0 || z < 0 || x >= w || z >= d || from[j] != 0) continue;
                from[j] = from[i];
                if (in[j]) return new int[]{(from[i] - 1) % w, (from[i] - 1) / w, x, z};
                rim.add(j);
            }
        }
        return null;
    }

    private void fillHoles() {
        boolean[] out = new boolean[w * d];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int x = 0; x < w; x++) { seed(out, q, x, 0); seed(out, q, x, d - 1); }
        for (int z = 0; z < d; z++) { seed(out, q, 0, z); seed(out, q, w - 1, z); }
        while (!q.isEmpty()) {
            int i = q.poll(), x = i % w, z = i / w;
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) seed(out, q, x + dx, z + dz);
        }
        for (int i = 0; i < in.length; i++) if (!out[i]) in[i] = true;
    }

    private void seed(boolean[] out, ArrayDeque<Integer> q, int x, int z) {
        if (x < 0 || z < 0 || x >= w || z >= d || in[z * w + x] || out[z * w + x]) return;
        out[z * w + x] = true;
        q.add(z * w + x);
    }

    /** Corner points of the region, clockwise (z grows downwards), in corner coordinates (column x covers x..x+1). */
    List<int[]> corners() {
        int sx = -1, sz = -1;
        search:
        for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) if (in[z * w + x]) { sx = x; sz = z; break search; }
        List<int[]> out = new ArrayList<>();
        if (sx < 0) return out;
        int x = sx, z = sz, dx = 1, dz = 0;
        out.add(new int[]{x, z});
        do {
            x += dx;
            z += dz;
            // the two columns ahead: right-hand (city side) and left-hand
            boolean right = ahead(x, z, dx, dz, true), left = ahead(x, z, dx, dz, false);
            if (left) { out.add(new int[]{x, z}); int t = dx; dx = dz; dz = -t; }
            else if (!right) { out.add(new int[]{x, z}); int t = dx; dx = -dz; dz = t; }
        } while (x != sx || z != sz);
        if (out.size() > 1 && out.getLast()[0] == sx && out.getLast()[1] == sz) out.removeLast();
        return out;
    }

    private boolean ahead(int x, int z, int dx, int dz, boolean right) {
        int cx = dx > 0 ? x : dx < 0 ? x - 1 : (dz > 0) == right ? x - 1 : x;
        int cz = dz > 0 ? z : dz < 0 ? z - 1 : (dx > 0) == right ? z : z - 1;
        return has(cx, cz);
    }

    private static List<Side> sides(List<int[]> v) {
        List<Side> out = new ArrayList<>();
        int n = v.size();
        for (int i = 0; i < n; i++) {
            int[] p = v.get((i + n - 1) % n), a = v.get(i), b = v.get((i + 1) % n), q = v.get((i + 2) % n);
            int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
            boolean alongX = dx != 0;
            int side = alongX ? (dx > 0 ? 0 : 2) : (dz > 0 ? 1 : 3);
            int line = alongX ? (dx > 0 ? a[1] : a[1] - 1) : (dz > 0 ? a[0] - 1 : a[0]);
            // the axis columns of both neighbours are the ends
            int from = alongX ? axis(p, a) : axis(p, a), to = axis(b, q);
            out.add(new Side(alongX, line, from, to, side));
        }
        return out;
    }

    /** Column (or row) of the axis of the side a–b. */
    private static int axis(int[] a, int[] b) {
        int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
        return dx != 0 ? (dx > 0 ? a[1] : a[1] - 1) : (dz > 0 ? a[0] - 1 : a[0]);
    }
}
