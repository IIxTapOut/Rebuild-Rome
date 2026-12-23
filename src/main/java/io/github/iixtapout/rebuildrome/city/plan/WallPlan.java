package io.github.iixtapout.rebuildrome.city.plan;

import java.util.ArrayList;
import java.util.List;

/**
 * The city wall: corner towers, gates on the main streets, towers in between and level stretches of curtain. The height
 * changes at towers and gates only; the wall stands on a footing that reaches down to the ground.
 */
public record WallPlan(List<Tower> towers, List<Gate> gates, List<Curtain> curtains) {
    /** Half the width of a tower and of a gatehouse along the wall. */
    public static final int TOWER_HALF = 6, GATE_HALF = 12;
    /** How far a gatehouse stands out in front of the axis and reaches behind it. */
    public static final int GATE_OUT = 12, GATE_IN = 6;
    /** Half the thickness of the curtain. */
    public static final int THICK = 2;
    private static final int LONGEST = 34, SHORTEST = 7;

    /** @param side world side the gate looks to; {@code level} = y of the ground in the passage */
    public record Gate(int x, int z, int side, int level) {}

    /**
     * @param corner −1 for a tower within a straight side, otherwise the world side (0–3) such that the wall runs from the
     *               tower towards {@code corner} and towards the next side clockwise; {@code inner} = the corner points into the city
     */
    public record Tower(int x, int z, int side, int corner, boolean inner, int level) {}

    /** A stretch of wall from {@code from} to {@code to} (inclusive, from ≤ to) along x or z; {@code out} = side it looks to. */
    public record Curtain(boolean alongX, int line, int from, int to, int out, int level) {
        public int length() { return to - from + 1; }
    }

    static final WallPlan NONE = new WallPlan(List.of(), List.of(), List.of());

    static WallPlan of(CityMap map, List<Outline.Side> sides, List<Gate> gates) {
        List<Tower> towers = new ArrayList<>();
        List<Curtain> curtains = new ArrayList<>();
        int n = sides.size();
        for (int i = 0; i < n; i++) {
            Outline.Side s = sides.get(i);
            // fixed points in rising order: {position, half width, gate level or MIN}
            List<int[]> fixed = new ArrayList<>();
            fixed.add(new int[]{s.lo(), TOWER_HALF, Integer.MIN_VALUE});
            for (Gate g : gates)
                if (g.side() == s.out() && (s.alongX() ? g.z() : g.x()) == s.line() && inside(s, s.alongX() ? g.x() : g.z()))
                    fixed.add(new int[]{s.alongX() ? g.x() : g.z(), GATE_HALF, g.level()});
            fixed.add(new int[]{s.hi(), TOWER_HALF, Integer.MIN_VALUE});
            for (int k = 0; k + 1 < fixed.size(); k++) {
                int a = fixed.get(k)[0] + fixed.get(k)[1] + 1, b = fixed.get(k + 1)[0] - fixed.get(k + 1)[1] - 1;
                if (b < a) continue;
                int count = towersBetween(map, s, a, b);
                double free = (b - a + 1 - count * (2.0 * TOWER_HALF + 1)) / (count + 1);
                int from = a;
                for (int t = 0; t <= count; t++) {
                    int to = t == count ? b : (int) Math.round(a + (t + 1) * free + t * (2 * TOWER_HALF + 1)) - 1;
                    curtains.add(new Curtain(s.alongX(), s.line(), from, to, s.out(), level(map, s, from, to)));
                    if (t < count) {
                        int c = to + 1 + TOWER_HALF;
                        towers.add(new Tower(s.x(c, 0), s.z(c, 0), s.out(), -1, false, 0));
                    }
                    from = to + 2 * TOWER_HALF + 2;
                }
            }
            // the tower at the end of this side (walking clockwise)
            Outline.Side next = sides.get((i + 1) % n);
            boolean inner = Math.floorMod(next.out() - s.out(), 4) == 3;
            int back = s.alongX() ? (s.to() > s.from() ? 3 : 1) : (s.to() > s.from() ? 0 : 2);      // towards this side
            int on = next.alongX() ? (next.to() > next.from() ? 1 : 3) : (next.to() > next.from() ? 2 : 0);
            towers.add(new Tower(s.x(s.to(), 0), s.z(s.to(), 0), s.out(), Math.floorMod(on - back, 4) == 1 ? back : on, inner, 0));
        }
        // towers stand as high as the higher wall beside them
        List<Tower> level = new ArrayList<>();
        for (Tower t : towers) {
            int y = Integer.MIN_VALUE;
            for (Curtain c : curtains) if (touches(c, t.x(), t.z(), TOWER_HALF)) y = Math.max(y, c.level());
            for (Gate g : gates) if (Math.abs(g.x() - t.x()) + Math.abs(g.z() - t.z()) <= GATE_HALF + TOWER_HALF + 1) y = Math.max(y, g.level());
            if (y == Integer.MIN_VALUE) y = (int) Math.round(map.mean(new io.github.iixtapout.rebuildrome.settlement.plan.Rect(t.x() - 5, t.z() - 5, t.x() + 5, t.z() + 5)));
            level.add(new Tower(t.x(), t.z(), t.side(), t.corner(), t.inner(), y));
        }
        return new WallPlan(level, gates, curtains);
    }

    private static boolean inside(Outline.Side s, int at) { return at > s.lo() && at < s.hi(); }

    static boolean touches(Curtain c, int x, int z, int half) {
        int along = c.alongX() ? x : z, across = c.alongX() ? z : x;
        return across == c.line() && (c.from() == along + half + 1 || c.to() == along - half - 1);
    }

    /** As few towers as possible, more where the ground rises quickly: every stretch is level. */
    private static int towersBetween(CityMap map, Outline.Side s, int a, int b) {
        int len = b - a + 1, size = 2 * TOWER_HALF + 1;
        for (int k = 0; ; k++) {
            double free = (len - k * (double) size) / (k + 1);
            if ((len - (k + 1.0) * size) / (k + 2) < SHORTEST) return k;                 // no room for another one
            if (free > LONGEST) continue;
            int worst = 0;
            for (int t = 0; t <= k; t++) {
                int from = (int) Math.round(a + t * (free + size)), to = (int) Math.round(from + free) - 1, lo = 999, hi = -999;
                for (int i = from; i <= to; i++) { int g = ground(map, s, i); lo = Math.min(lo, g); hi = Math.max(hi, g); }
                worst = Math.max(worst, hi - lo);
            }
            if (worst <= 6) return k;
        }
    }

    private static int ground(CityMap map, Outline.Side s, int at) {
        int hi = -999;
        for (int k = -THICK; k <= THICK; k++) {
            int x = s.x(at, k), z = s.z(at, k);
            if (map.in(x, z)) hi = Math.max(hi, Math.max(map.g(x, z), map.waterTop[z * map.w + x]));
        }
        return hi;
    }

    /** Most of the stretch stands on the ground, single bumps are dug off. */
    private static int level(CityMap map, Outline.Side s, int from, int to) {
        int[] h = new int[to - from + 1];
        for (int i = from; i <= to; i++) h[i - from] = ground(map, s, i);
        java.util.Arrays.sort(h);
        return h[Math.min(h.length - 1, (int) (h.length * 0.85))];
    }
}
