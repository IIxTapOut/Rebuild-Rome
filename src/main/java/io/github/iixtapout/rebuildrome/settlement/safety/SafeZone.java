package io.github.iixtapout.rebuildrome.settlement.safety;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * Ground plan of a village or city in world coordinates: the convex hull of its walls (or of its buildings when there are
 * none), plus buildings outside of it. Pure (unit-tested).
 *
 * @param hull    corners of the hull in order, x and z in turns
 * @param outside buildings beyond the hull
 * @param minY    below this it is cave, not city
 */
public record SafeZone(double[] hull, List<Rect> outside, int minY) {

    public static SafeZone of(List<double[]> points, List<Rect> more, int minY) {
        double[] hull = convex(points);
        SafeZone z = new SafeZone(hull, List.of(), minY);
        return new SafeZone(hull, more.stream().filter(r -> !(z.distance(r.minX(), r.minZ()) <= 0 && z.distance(r.maxX(), r.maxZ()) <= 0
                && z.distance(r.minX(), r.maxZ()) <= 0 && z.distance(r.maxX(), r.minZ()) <= 0)).toList(), minY);
    }

    public static List<double[]> corners(Rect r) {
        return List.of(new double[]{r.minX(), r.minZ()}, new double[]{r.maxX() + 1, r.minZ()}, new double[]{r.maxX() + 1, r.maxZ() + 1}, new double[]{r.minX(), r.maxZ() + 1});
    }

    /** Convex hull (monotone chain), flattened. */
    static double[] convex(List<double[]> in) {
        List<double[]> p = new ArrayList<>(in);
        p.sort((a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
        int n = p.size();
        if (n < 3) {
            double[] out = new double[n * 2];
            for (int i = 0; i < n; i++) { out[2 * i] = p.get(i)[0]; out[2 * i + 1] = p.get(i)[1]; }
            return out;
        }
        double[][] h = new double[2 * n][];
        int k = 0;
        for (double[] q : p) {
            while (k >= 2 && cross(h[k - 2], h[k - 1], q) <= 0) k--;
            h[k++] = q;
        }
        for (int i = n - 2, t = k + 1; i >= 0; i--) {
            while (k >= t && cross(h[k - 2], h[k - 1], p.get(i)) <= 0) k--;
            h[k++] = p.get(i);
        }
        double[] out = new double[(k - 1) * 2];
        for (int i = 0; i < k - 1; i++) { out[2 * i] = h[i][0]; out[2 * i + 1] = h[i][1]; }
        return out;
    }

    private static double cross(double[] o, double[] a, double[] b) {
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
    }

    /** Distance to the hull, 0 inside; infinite if there is none. */
    double distance(double x, double z) {
        int n = hull.length / 2;
        if (n == 0) return Double.POSITIVE_INFINITY;
        boolean inside = n >= 3;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ax = hull[2 * i], az = hull[2 * i + 1], bx = hull[2 * j], bz = hull[2 * j + 1], dx = bx - ax, dz = bz - az;
            if (dx * (z - az) - dz * (x - ax) < 0) inside = false;
            double len = dx * dx + dz * dz, t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (z - az) * dz) / len));
            best = Math.min(best, Math.hypot(x - ax - t * dx, z - az - t * dz));
        }
        return inside ? 0 : best;
    }

    public boolean contains(double x, double y, double z, double margin) {
        if (y < minY) return false;
        if (distance(x, z) <= margin) return true;
        for (Rect r : outside) {
            double dx = Math.max(0, Math.max(r.minX() - x, x - r.maxX() - 1)), dz = Math.max(0, Math.max(r.minZ() - z, z - r.maxZ() - 1));
            if (Math.hypot(dx, dz) <= margin) return true;
        }
        return false;
    }
}
