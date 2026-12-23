package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fills one insula, the block between two side streets, with buildings: a row along each of the two streets, at main
 * streets and at the forum also a head that faces those. The length of the block follows from the buildings that suit
 * the place, not the other way round. Beam search over the order of buildings; every site is judged by where the
 * building wants to be and by the earth that would have to be moved.
 */
final class BlockPacker {
    /** Between a building and the street, between neighbours, and between the backs of two rows. */
    static final int SETBACK = 1, GAP = 1;
    /** Deepest cut or highest fill at any corner of a building site. */
    static final int MAX_EARTH = 6;
    private static final int BEAM = 36, CHOICES = 9, MIN_LENGTH = 30, MAX_LENGTH = 74, SKIP = 4;

    /** @param length blocks along the strip, without the cross street behind it; {@code used} = wish indices */
    record Block(int u0, int length, List<Lot> lots, List<Integer> used, double score) {}

    private record State(int uA, int uB, List<Lot> lots, List<Integer> used, double sum, double rank) {}

    private final CityMap map;
    private final Rect forum;
    private final List<CityWish> wishes;
    private final int variant;
    private final Map<Long, double[]> judged = new HashMap<>();

    BlockPacker(CityMap map, Rect forum, List<CityWish> wishes, int variant) {
        this.map = map;
        this.forum = forum;
        this.wishes = wishes;
        this.variant = variant;
    }

    /**
     * @param open indices of the wishes not placed yet
     * @param head the start of the block lies at a main street or at the forum: buildings may face that way
     * @param uMax end of the usable ground along the strip
     */
    Block pack(Frame f, int v0, int depth, int u0, int uMax, boolean head, List<Integer> open) {
        Map<String, List<Integer>> kinds = new LinkedHashMap<>();
        for (int i : open) {
            CityWish w = wishes.get(i);
            if (w.site() != CityWish.Site.TOWN && w.site() != CityWish.Site.AT_FORUM) continue;
            if (w.depth() + 2 * SETBACK > depth) continue;
            kinds.computeIfAbsent(w.id(), k -> new ArrayList<>()).add(i);
        }
        List<List<Integer>> types = new ArrayList<>(kinds.values());
        List<State> beam = new ArrayList<>();
        beam.add(new State(u0 + SETBACK, u0 + SETBACK, List.of(), List.of(), 0, 0));
        if (head) heads(f, v0, depth, u0, uMax, types, beam);
        Block best = null;
        for (int step = 0; step < 24 && !beam.isEmpty(); step++) {
            List<State> next = new ArrayList<>();
            for (State s : beam) {
                int end = Math.max(s.uA, s.uB) - GAP, len = end - u0 + SETBACK;
                if (len >= MIN_LENGTH && len <= MAX_LENGTH && !s.lots.isEmpty()
                        && map.blocked(f.rect(u0 + len, v0, u0 + len + CityPlanner.SIDE - 1, v0 + depth - 1)) == 0) {
                    double score = s.sum / ((double) depth * (len + CityPlanner.SIDE)) - 0.0015 * Math.abs(len - 48);
                    if (best == null || score > best.score) best = new Block(u0, len, s.lots, s.used, score);
                }
                boolean rowA = s.uA <= s.uB;
                int u = rowA ? s.uA : s.uB;
                if (u - u0 > MAX_LENGTH - 10) continue;
                List<State> grown = new ArrayList<>();
                for (List<Integer> type : types) {
                    int idx = first(type, s.used);
                    if (idx < 0) continue;
                    CityWish w = wishes.get(idx);
                    if (u + w.front() - 1 + SETBACK > uMax) continue;
                    int a = rowA ? v0 + SETBACK : v0 + depth - SETBACK - w.depth();
                    Lot lot = Lot.of(w, f.rect(u, a, u + w.front() - 1, a + w.depth() - 1), f.side(rowA ? Frame.V_LOW : Frame.V_HIGH), w.tier());
                    double v = value(lot, s.lots);
                    if (Double.isNaN(v)) continue;
                    int after = u + w.front() + GAP, uA = rowA ? after : s.uA, uB = rowA ? s.uB : after;
                    // hardly any depth left behind a deep building: the other row starts again beside it
                    if (depth - w.depth() - 2 * SETBACK - GAP < 11) { if (rowA) uB = Math.max(uB, after); else uA = Math.max(uA, after); }
                    grown.add(add(s, lot, idx, uA, uB, v, depth, u0));
                }
                grown.sort((p, q) -> Double.compare(q.rank, p.rank));
                next.addAll(grown.subList(0, Math.min(CHOICES, grown.size())));
                int skipped = u + SKIP;                              // nothing suits here (slope, water): leave it green
                if (skipped - u0 <= MAX_LENGTH && skipped <= uMax)
                    next.add(rank(new State(rowA ? skipped : s.uA, rowA ? s.uB : skipped, s.lots, s.used, s.sum, 0), depth, u0));
            }
            next.sort((p, q) -> Double.compare(q.rank, p.rank));
            beam = new ArrayList<>(next.subList(0, Math.min(BEAM, next.size())));
        }
        return best;
    }

    /** Heads: one building across the start of the block, or two side by side. */
    private void heads(Frame f, int v0, int depth, int u0, int uMax, List<List<Integer>> types, List<State> out) {
        State empty = out.getFirst();
        List<State> single = new ArrayList<>();
        for (List<Integer> type : types) {
            CityWish w = wishes.get(type.getFirst());
            int room = depth - 2 * SETBACK;
            if (w.front() > room || u0 + SETBACK + w.depth() > uMax) continue;
            for (int at : w.front() > room - 12 ? new int[]{v0 + SETBACK + (room - w.front()) / 2} : new int[]{v0 + SETBACK, v0 + depth - SETBACK - w.front()}) {
                Lot lot = Lot.of(w, f.rect(u0 + SETBACK, at, u0 + w.depth(), at + w.front() - 1), f.side(Frame.U_LOW), w.tier());
                double v = value(lot, List.of());
                if (Double.isNaN(v)) continue;
                int after = u0 + SETBACK + w.depth() + GAP;
                boolean low = at - v0 < depth / 2, whole = w.front() > room - 12;
                single.add(add(empty, lot, type.getFirst(), whole || low ? after : empty.uA, whole || !low ? after : empty.uB, v, depth, u0));
            }
        }
        single.sort((p, q) -> Double.compare(q.rank, p.rank));
        single = new ArrayList<>(single.subList(0, Math.min(14, single.size())));
        out.addAll(single);
        for (State s : single) {
            if (s.uA > empty.uA && s.uB > empty.uB || s.uA == empty.uA) continue;          // takes the whole width, or the upper place
            for (List<Integer> type : types) {
                int idx = first(type, s.used);
                if (idx < 0) continue;
                CityWish w = wishes.get(idx);
                int at = v0 + depth - SETBACK - w.front();
                if (at < v0 + SETBACK || u0 + SETBACK + w.depth() > uMax) continue;
                Lot lot = Lot.of(w, f.rect(u0 + SETBACK, at, u0 + w.depth(), at + w.front() - 1), f.side(Frame.U_LOW), w.tier());
                double v = value(lot, s.lots);
                if (!Double.isNaN(v)) out.add(add(s, lot, idx, s.uA, u0 + SETBACK + w.depth() + GAP, v, depth, u0));
            }
        }
    }

    private int first(List<Integer> type, List<Integer> used) {
        for (int i : type) if (!used.contains(i)) return i;
        return -1;
    }

    private State add(State s, Lot lot, int idx, int uA, int uB, double value, int depth, int u0) {
        List<Lot> lots = new ArrayList<>(s.lots);
        lots.add(lot);
        List<Integer> used = new ArrayList<>(s.used);
        used.add(idx);
        return rank(new State(uA, uB, lots, used, s.sum + value, 0), depth, u0);
    }

    /** Worth of what stands so far, compared with the ground used up for it. */
    private State rank(State s, int depth, int u0) {
        double ground = (s.uA - u0 + s.uB - u0) * depth / 2.0;
        return new State(s.uA, s.uB, s.lots, s.used, s.sum, s.sum - 0.62 * ground);
    }

    /** Worth of a building at a place: its area, more where it wants to be, less for earthworks; NaN = impossible. */
    double value(Lot lot, List<Lot> others) {
        Rect r = lot.rect(), m = r.expand(GAP);
        for (Lot o : others) if (o.rect().intersects(m)) return Double.NaN;
        double[] j = judged(r);
        if (Double.isNaN(j[0])) return Double.NaN;
        double fit = fit(lot);
        // the entrance lies at street level: a street far above or below the middle of the site means steps or cuts
        int fx = lot.doorX() + Lot.DX[lot.side()] * 3, fz = lot.doorZ() + Lot.DZ[lot.side()] * 3;
        double door = map.in(fx, fz) ? Math.abs(map.smooth[fz * map.w + fx] - j[1]) : 9;
        if (door > MAX_EARTH) return Double.NaN;
        double area = (double) r.sizeX() * r.sizeZ();
        double taste = variant == 0 ? 0 : Math.floorMod(lot.wish().id().hashCode() * 31 + variant * 7717, 100) * 0.0025;
        double twin = others.stream().anyMatch(o -> o.wish().id().equals(lot.wish().id())) ? 0.04 : 0;
        return area * (1 + fit - j[0] - 0.03 * door - twin + taste);
    }

    /** Earth to be moved for a building of its own insula, with the climb to its door; infinite if the ground does not allow it. */
    double earth(Lot lot, int most) {
        Rect r = lot.rect();
        if (!map.in(r.expand(2)) || map.blocked(r.expand(GAP)) > 0 || map.shore(r) < CityPlanner.SHORE - 3) return Double.POSITIVE_INFINITY;
        double h = map.mean(r);
        double[] e = map.earthwork(r, h);
        int fx = lot.doorX() + Lot.DX[lot.side()] * 3, fz = lot.doorZ() + Lot.DZ[lot.side()] * 3;
        double worst = Math.max(e[1], e[2]), door = map.in(fx, fz) ? Math.abs(map.smooth[fz * map.w + fx] - h) : 9;
        return worst > most || door > MAX_EARTH ? Double.POSITIVE_INFINITY : e[0] + 0.3 * door + Math.max(0, worst - 4) * 0.4;
    }

    /** Smaller squares and gardens in what an insula leaves free: near where they are wanted, on even ground, not two alike side by side; NaN = impossible. */
    double filler(Lot lot, List<Lot> others) {
        Rect m = lot.rect().expand(GAP);
        double alike = 0;
        for (Lot o : others) {
            if (o.rect().intersects(m)) return Double.NaN;
            double far = Math.hypot(o.rect().centerX() - lot.rect().centerX(), o.rect().centerZ() - lot.rect().centerZ());
            if (o.wish().id().equals(lot.wish().id())) alike = Math.max(alike, 1 - far / 90);
            else if (o.wish().site() == CityWish.Site.FILLER) alike = Math.max(alike, 0.6 - far / 60);
        }
        double[] j = judged(lot.rect());
        if (Double.isNaN(j[0])) return Double.NaN;
        int fx = lot.doorX() + Lot.DX[lot.side()] * 3, fz = lot.doorZ() + Lot.DZ[lot.side()] * 3;
        double door = map.in(fx, fz) ? Math.abs(map.smooth[fz * map.w + fx] - j[1]) : 9;
        if (door > 3) return Double.NaN;
        return 1 - Math.abs(fit(lot)) * 0.8 - 1.5 * alike - j[0] - 0.08 * door;
    }

    private double[] judged(Rect r) {
        return judged.computeIfAbsent(((long) r.minX() << 48) ^ ((long) r.minZ() << 32) ^ ((long) r.sizeX() << 16) ^ r.sizeZ(), k -> judge(r));
    }

    private double[] judge(Rect r) {
        if (!map.in(r.expand(2)) || map.blocked(r.expand(GAP)) > 0 || map.shore(r) < CityPlanner.SHORE - 3) return new double[]{Double.NaN, 0};
        double h = map.mean(r);
        double[] e = map.earthwork(r, h);
        double worst = Math.max(e[1], e[2]);
        if (worst > MAX_EARTH) return new double[]{Double.NaN, 0};
        return new double[]{e[0] / 4.5 + Math.max(0, worst - 3) * 0.08, h};
    }

    /** How well the place suits the building (0 = as wished). */
    private double fit(Lot lot) {
        Rect r = lot.rect();
        double dist = Math.hypot(r.centerX() - (forum.minX() + forum.maxX()) / 2.0, r.centerZ() - (forum.minZ() + forum.maxZ()) / 2.0) - forum.sizeX() / 2.0;
        double off = dist - lot.wish().near();
        // the town grows outwards: whoever should have come nearer to the forum is overdue, whoever comes too early waits
        double fit = off > 0 ? Math.min(0.55, off / 70) : Math.max(-0.7, off / 80);
        fit += (2 - Math.min(4, lot.wish().tier())) * 0.06;
        boolean front = facesForum(lot);
        if (lot.wish().site() == CityWish.Site.AT_FORUM) fit += front ? 1.1 : 0;
        else if (front) fit -= 0.45;
        return fit;
    }

    boolean facesForum(Lot lot) {
        Rect r = lot.rect();
        int reach = CityPlanner.MAIN + 2, dx = Lot.DX[lot.side()], dz = Lot.DZ[lot.side()];
        Rect front = new Rect(dx > 0 ? r.maxX() : dx < 0 ? r.minX() - reach : lot.doorX(), dz > 0 ? r.maxZ() : dz < 0 ? r.minZ() - reach : lot.doorZ(),
                dx < 0 ? r.minX() : dx > 0 ? r.maxX() + reach : lot.doorX(), dz < 0 ? r.minZ() : dz > 0 ? r.maxZ() + reach : lot.doorZ());
        return front.intersects(forum);
    }
}
