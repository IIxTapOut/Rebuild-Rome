package io.github.iixtapout.rebuildrome.road;

import java.util.ArrayList;
import java.util.List;

/**
 * Where and how a road goes over water (docs/systeme/strassen.md): straight across from bank to bank, squarely to the block grid wherever the river lets
 * it, on a deck that rises a little towards the middle. No Minecraft code; the bridge itself is built by {@link BridgeBuilder}.
 */
public final class BridgeRules {
    private BridgeRules() {}

    /**
     * A bridge of a road.
     *
     * @param k0       first and {@code k1} last point over the water, {@code water} = y of its surface
     * @param measured seen on the finished land, not only estimated
     * @param lift     so many blocks higher than usual, for the boats that pass below
     * @param mid      where the middle of the wide opening lies, in blocks from the first point: where the boats pass
     */
    public record Span(int k0, int k1, int water, boolean measured, int lift, double mid) {
        public Span(int k0, int k1, int water, boolean measured) { this(k0, k1, water, measured, 0); }
        public Span(int k0, int k1, int water, boolean measured, int lift) { this(k0, k1, water, measured, lift, (k1 - k0 + 1) / 2.0); }
        public int length() { return k1 - k0 + 1; }
        /** The same bridge on a road that has got more or fewer points before it. */
        Span moved(int by) { return by == 0 ? this : new Span(k0 + by, k1 + by, water, measured, lift, mid); }
        public boolean holds(int k) { return k >= k0 && k <= k1; }
    }

    /** Dry points between two waters that one bridge spans as well: islets. */
    private static final int ISLET = 14;
    /** Blocks before a bridge in which the road swings round to it, and how far it then runs straight on. */
    private static final int SWING = 40, STRAIGHT = 12;
    /** From this length on a bridge is looked for squarely to the grid. */
    private static final int WORTH = 6;

    /** Longest ramp between walls up to a bridge. */
    static final int RAMP = 22;

    /** Blocks between the water and the deck at the ends. */
    static int rise(int length) { return length < 12 ? 3 : length < 34 ? 4 : 5; }

    // ------------------------------------------------------------------ room for the boats

    /** What stands under the deck: arches of stone, ribs of bent beams between piers, or straight beams on piles; how wide an opening is, and how far from its middle a pier reaches. */
    public enum Shape {
        ARCHES(11.5, 1.3), RIBS(13, 1.8), BEAMS(6, 0.6);
        final double wide, pier;
        Shape(double wide, double pier) { this.wide = wide; this.pier = pier; }
        double wide(int length) { return this == ARCHES && length < 30 ? 9 : wide; }
    }

    /** Lowest stone of an arch in a column; {@code middle} = −1…1 across the opening, {@code y} = block of the deck there. */
    static int sole(int y, int water, double middle) { return Math.min(y - 1, (int) Math.ceil(water + (y - 2 - water + 0.6) * Math.sqrt(Math.max(0, 1 - middle * middle)) + 0.3)); }

    /** The bent beam of a rib. */
    static int rib(int y, int water, double middle) { return (int) Math.round(water + 1.2 + (y - 3 - water) * Math.sqrt(Math.max(0, 1 - middle * middle))); }

    /** Free height over the water below point {@code k}; negative where a pier stands. */
    static double free(Span s, int k, Shape shape) {
        if (!s.holds(k)) return -1;
        Bay bay = bay(k - s.k0, s.length(), shape.wide(s.length()), s.mid);
        if (bay.pier() < shape.pier || k == s.k0 || k == s.k1) return -1;
        int y = Math.floorDiv(deck(s, k), 2);
        double u = Math.abs(bay.middle());
        int low = switch (shape) {
            case ARCHES -> sole(y, s.water, u);
            case RIBS -> Math.min(rib(y, s.water, u), rib(y, s.water, Math.min(1, u + 0.16)) + 1);
            case BEAMS -> bay.pier() < 1.6 ? y - 2 : y - 1;
        };
        return low - s.water - 0.9;
    }

    /** Does a boat pass, {@code off} blocks beside the middle of the bridge? {@code outline} = its height over the water for every quarter block away from its middle line. */
    public static boolean passes(Span s, Shape shape, double off, double[] outline) {
        double middle = s.k0 + s.mid + off;
        for (int i = 0; i < outline.length; i++) for (int side = -1; side <= 1; side += 2)
            if (free(s, (int) Math.floor(middle + side * ((i + 1) * 0.25 + 0.3)), shape) < outline[i] + 0.25) return false;
        return true;
    }

    /** How far beside the middle a boat may keep to its right so that another one gets by, whatever the bridge is built of; −1 = it does not pass at all. */
    public static double lane(Span s, double[] outline) {
        for (double off = 3; off >= 0; off -= 0.5) {
            boolean all = true;
            for (Shape shape : Shape.values()) for (int side = -1; side <= 1 && all; side += 2) all = passes(s, shape, side * off, outline);
            if (all) return off;
        }
        return -1;
    }

    /** How much higher than usual a bridge has to be so that all these boats pass, if possible two abreast. */
    public static int lift(int length, double mid, List<double[]> outlines) {
        int one = -1;
        for (int lift = 0; lift < 5; lift++) {
            Span s = new Span(0, length - 1, 0, true, lift, mid);
            double room = 9;
            for (double[] o : outlines) { double lane = lane(s, o); room = Math.min(room, lane < 0 ? -9 : lane - o.length * 0.125 - 0.2); }
            if (room >= 0) return lift;
            if (room > -9) { if (one < 0) one = lift; else return one; }
        }
        return Math.max(0, one);
    }

    /** Height of the deck in half blocks over point {@code k}. */
    public static int deck(Span s, int k) {
        double camber = s.length() < 14 ? 0 : Math.min(4.5, s.length() / 18.0);
        return 2 * (s.water + rise(s.length()) + s.lift) + (int) Math.round(2 * camber * Math.sin(Math.PI * (k - s.k0 + 0.5) / s.length()));
    }

    private static int water(RoadRules.Terrain t, double x, double z) { return t.roughWater((int) Math.floor(x), (int) Math.floor(z)); }

    private static boolean wet(RoadRules.Terrain t, double x, double z) { return water(t, x, z) != Integer.MIN_VALUE; }

    /** Runs of water along the line: first and last point; waters with only an islet between them are one. */
    static List<int[]> runs(RoadRules.Terrain t, List<double[]> line) {
        List<int[]> out = new ArrayList<>();
        for (int k = 0; k < line.size(); k++) {
            if (!wet(t, line.get(k)[0], line.get(k)[1])) continue;
            if (!out.isEmpty() && k - out.getLast()[1] <= ISLET) out.getLast()[1] = k;
            else out.add(new int[]{k, k});
        }
        return out;
    }

    /** The bridges of a line of points one block apart. */
    static List<Span> spans(RoadRules.Terrain t, List<double[]> line) {
        List<Span> out = new ArrayList<>();
        for (int[] r : runs(t, line)) {
            int w = Integer.MIN_VALUE;
            for (int k = r[0]; k <= r[1]; k++) w = Math.max(w, water(t, line.get(k)[0], line.get(k)[1]));
            if (r[1] - r[0] >= 3) out.add(new Span(r[0], r[1], w, false));
        }
        return out;
    }

    /** The same way with straight bridges. {@code line}: points one block apart. */
    static List<double[]> straighten(RoadRules.Terrain t, List<double[]> line) {
        List<double[]> out = new ArrayList<>();
        int done = 0;                                                         // so many points of the old line are taken over or replaced
        List<int[]> runs = runs(t, line);
        for (int n = 0; n < runs.size(); n++) {
            int[] r = runs.get(n);
            if (r[1] - r[0] < WORTH) continue;
            int from = Math.max(done, r[0] - SWING), to = Math.min(line.size() - 1, r[1] + SWING);
            if (n + 1 < runs.size()) to = Math.min(to, (r[1] + runs.get(n + 1)[0]) / 2);
            if (r[0] - from < 10 || to - r[1] < 10) continue;                     // no room to swing round: it goes over as it comes
            double[][] over = square(t, line, r);
            List<double[]> piece = over == null ? null : join(t, line, from, to, over);
            if (piece == null) piece = join(t, line, from, to, new double[][]{line.get(Math.max(from, r[0] - 3)), line.get(Math.min(to, r[1] + 3))});
            if (piece == null) continue;
            out.addAll(line.subList(done, from));
            out.addAll(piece);
            done = to + 1;
        }
        out.addAll(line.subList(done, line.size()));
        return RoadRules.resample(out, 1.0);
    }

    /** The shortest way over this water along one of the two axes, near where the road meets it: a point on either bank, or null. */
    private static double[][] square(RoadRules.Terrain t, List<double[]> line, int[] r) {
        double[] a = line.get(r[0]), b = line.get(r[1]), best = null;
        double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz), least = 1e9;
        double mx = (a[0] + b[0]) / 2, mz = (a[1] + b[1]) / 2;
        for (int axis = 0; axis < 2; axis++) {
            double along = Math.abs(axis == 0 ? dx : dz) / Math.max(1, len);
            if (along < 0.45) continue;                                       // that would be along the river, not across it
            int sign = (axis == 0 ? dx : dz) >= 0 ? 1 : -1;
            for (int shift = -24; shift <= 24; shift += 6) {
                double cx = Math.floor(axis == 0 ? mx : mx + shift), cz = Math.floor(axis == 0 ? mz + shift : mz);
                int[] far = new int[2];
                for (int e = 0; e < 2; e++) {                                      // to both banks: there is land for a while
                    int dir = e == 0 ? -sign : sign, dry = 0, s = 0;
                    for (; s <= RoadRules.MAX_BRIDGE && dry < ISLET; s += 2) dry = wet(t, cx + (axis == 0 ? dir * s : 0), cz + (axis == 1 ? dir * s : 0)) ? 0 : dry + 2;
                    far[e] = s - dry;
                }
                int over = far[0] + far[1];
                if (over > RoadRules.MAX_BRIDGE || over > 1.5 * len + 12 || over < 4) continue;
                double ex = cx - (axis == 0 ? sign * far[0] : 0), ez = cz - (axis == 1 ? sign * far[0] : 0), fx = cx + (axis == 0 ? sign * far[1] : 0), fz = cz + (axis == 1 ? sign * far[1] : 0);
                int w = water(t, cx, cz) == Integer.MIN_VALUE ? water(t, a[0], a[1]) : water(t, cx, cz);
                double step = 0;                                                  // neither against a cliff nor out of a hollow way
                for (int k = 4; k <= 16; k += 6) step += Math.max(0, Math.abs(t.roughGround((int) ex - (axis == 0 ? sign * k : 0), (int) ez - (axis == 1 ? sign * k : 0)) - w - 3) - 4)
                        + Math.max(0, Math.abs(t.roughGround((int) fx + (axis == 0 ? sign * k : 0), (int) fz + (axis == 1 ? sign * k : 0)) - w - 3) - 4);
                double cost = over + 0.35 * Math.abs(shift) + 40 * (1 - along) + 3 * step;
                for (int k = 0; k <= 8; k++) if (t.blocked((int) Math.floor(ex + (fx - ex) * k / 8), (int) Math.floor(ez + (fz - ez) * k / 8))) cost += 30;
                if (cost < least) { least = cost; best = new double[]{ex, ez, fx, fz}; }
            }
        }
        return best == null ? null : new double[][]{{best[0], best[1]}, {best[2], best[3]}};
    }

    /** From point {@code from} of the line in a soft curve to the first bank, straight over, and back to point {@code to}; null if that way is wet or barred. */
    private static List<double[]> join(RoadRules.Terrain t, List<double[]> line, int from, int to, double[][] over) {
        double dx = over[1][0] - over[0][0], dz = over[1][1] - over[0][1], len = Math.hypot(dx, dz);
        if (len < 1) return null;
        dx /= len;
        dz /= len;
        for (int straight = STRAIGHT; straight >= 3; straight -= 3) {
            double[] p = {over[0][0] - dx * straight, over[0][1] - dz * straight}, q = {over[1][0] + dx * straight, over[1][1] + dz * straight};
            List<double[]> out = new ArrayList<>();
            if (!curve(t, out, line.get(from), way(line, from, -1), p, new double[]{dx, dz})) continue;
            out.add(p);
            out.add(q);
            if (curve(t, out, q, new double[]{dx, dz}, line.get(to), way(line, to, 1))) return out;
        }
        return null;
    }

    /** Which way the line runs at a point. */
    private static double[] way(List<double[]> line, int k, int side) {
        double[] a = line.get(Math.max(0, k - (side < 0 ? 6 : 0))), b = line.get(Math.min(line.size() - 1, k + (side > 0 ? 6 : 0)));
        double l = Math.max(1e-6, Math.hypot(b[0] - a[0], b[1] - a[1]));
        return new double[]{(b[0] - a[0]) / l, (b[1] - a[1]) / l};
    }

    /** A cubic curve from a to b with the given directions; false if it leads through water, over barred ground, or back on itself. */
    private static boolean curve(RoadRules.Terrain t, List<double[]> out, double[] a, double[] da, double[] b, double[] db) {
        double far = Math.hypot(b[0] - a[0], b[1] - a[1]);
        if ((b[0] - a[0]) * db[0] + (b[1] - a[1]) * db[1] < -0.2 * far) return false;
        int n = Math.max(2, (int) far);
        for (int k = 0; k <= n; k++) {
            double s = k / (double) n, h0 = 2 * s * s * s - 3 * s * s + 1, h1 = s * s * s - 2 * s * s + s, h2 = 1 - h0, h3 = s * s * s - s * s;
            double x = h0 * a[0] + h1 * far * da[0] + h2 * b[0] + h3 * far * db[0], z = h0 * a[1] + h1 * far * da[1] + h2 * b[1] + h3 * far * db[1];
            if (k % 2 == 0 && k > 1 && k < n - 1 && (wet(t, x, z) || t.blocked((int) Math.floor(x), (int) Math.floor(z)))) return false;
            out.add(new double[]{x, z});
        }
        return true;
    }

    /** Width of the opening in the middle, which is for the boats: a small bridge has only that one. 0 = no boat passes. */
    public static double passage(int length) { return length < 8 ? 0 : length < 14 ? length : Math.min(13, 8.6 + length / 10.0); }

    /** Which part of an arch a column of a bridge belongs to. {@code pier}: distance to the middle of the nearest pier, {@code middle}: −1…1 across the opening. */
    record Bay(double pier, double middle, int number) {}

    /** Where the wide opening can lie so that there is room for a pier on either side of it; to half a block. */
    public static double opening(int length, double wanted) {
        double open = passage(length), least = open / 2 + 2.5;
        if (length < 14 || length - 2 * least <= 0) return length / 2.0;
        return Math.round(2 * Math.clamp(wanted, least, length - least)) / 2.0;
    }

    static Bay bay(int s, int length, double wide) { return bay(s, length, wide, length / 2.0); }

    static Bay bay(int s, int length, double wide, double mid) {
        double open = passage(length);
        if (open > 0) {                                                       // the wide one in the middle, as many as fit on either side
            if (length < 14) return new Bay(Math.min(s + 0.5, length - s - 0.5), (s + 0.5 - length / 2.0) / (length / 2.0), s < length / 2 ? 0 : 1);
            open = Math.max(open, Math.min(wide, 13));
            open = Math.min(open, 2 * Math.min(mid, length - mid) - 2);
            double left = mid - open / 2, right = length - mid - open / 2, at = s + 0.5;
            int nl = Math.max(1, (int) Math.round(left / wide)), nr = Math.max(1, (int) Math.round(right / wide));
            if (at >= left && at <= length - right) {
                double u = at - left;
                return new Bay(Math.min(u, open - u), (u - open / 2) / (open / 2), nl + (int) Math.round(u / open));
            }
            double one = at < left ? left / nl : right / nr, v = at < left ? at : length - at, u = v % one;
            int k = (int) Math.round(v / one);
            return new Bay(Math.min(u, one - u), (u - one / 2) / (one / 2), at < left ? k : nl + nr + 1 - k);
        }
        int n = Math.max(1, (int) Math.round(length / wide));
        double one = length / (double) n, at = s + 0.5, u = at % one;
        double d = Math.min(u, one - u);
        return new Bay(d, (u - one / 2) / (one / 2), (int) Math.round(at / one));
    }
}
