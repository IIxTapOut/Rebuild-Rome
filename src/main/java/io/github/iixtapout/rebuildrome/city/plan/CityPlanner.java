package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Plans the player's Roman city on real ground (docs/systeme/stadtplaner.md): cardo and decumanus cross at the groma, the
 * forum lies in the flattest corner of the crossing, and in each of the four quarters strips of insulae grow outwards,
 * their streets along the slope. Then the wall is drawn around it, all heights are balanced together
 * ({@link LevelSolver}) and the ground between is graded ({@link Grading}). Pure logic, no world access.
 */
public final class CityPlanner {
    /** Width of the main streets and of all others. */
    public static final int MAIN = 7, SIDE = 3;
    private static final int HALF = MAIN / 2;
    /** Depth of a strip between two side streets. */
    static final int STRIP = 38;
    /** Steepest ground (rise per block, averaged) a street climbs. */
    static final double STEEP_MAIN = 0.8, STEEP_SIDE = 0.95;
    /** Side streets keep this far off the water: there must be room for the lane and the wall. */
    static final int SHORE = Outline.BELT + 2;

    /**
     * @param radius  how far from the crossing the city may reach; {@code outside} = place farms, circus … before the walls
     * @param variant 0 = the best plan, other numbers give other good ones
     * @param core    middle laid down beforehand, or null
     */
    public record Params(int radius, boolean wall, boolean outside, int variant, CityCore core) {
        public Params(int radius, boolean wall, boolean outside, int variant) { this(radius, wall, outside, variant, null); }

        public static Params size(int radius) { return new Params(radius, true, true, 0); }
    }

    /** One strip of a quarter and how far it has been filled. */
    private static final class Strip {
        final Frame f;
        final int index, v0, depth;
        int u, end, limit;
        /** Its neighbours are given, no strip opens behind it. */
        boolean laid;
        final List<BlockPacker.Block> blocks = new ArrayList<>();
        Strip(Frame f, int index, int v0, int depth) { this.f = f; this.index = index; this.v0 = v0; this.depth = depth; }
    }

    private final CityMap map;
    private final Params p;
    private final List<CityWish> wishes;
    private int cx, cz;
    private Rect forum;
    private int forumQuarter;
    private final Frame[] frames = new Frame[4];
    /** How far the main streets are passable: north, east, south, west. */
    private final int[] reach = new int[4];
    private final List<Integer> open = new ArrayList<>();
    private final List<Lot> lots = new ArrayList<>();
    private final List<Integer> blockOf = new ArrayList<>();
    private final List<Rect> blocks = new ArrayList<>();
    private final List<Strip> strips = new ArrayList<>();
    private BlockPacker packer;
    /** Strips that must end earlier than the ground demands (learnt from a wall that ran into the water). */
    private final Map<Integer, Integer> cap;

    private CityPlanner(CityMap map, int cx, int cz, List<CityWish> wishes, Params p, Map<Integer, Integer> cap) {
        this.cap = cap;
        this.map = map;
        this.cx = cx;
        this.cz = cz;
        this.wishes = wishes;
        this.p = p;
    }

    /**
     * Dry land first; where a swamp leaves too little of it the swamp is drained, as the Romans did.
     *
     * @return the plan, or null if there is no room for a forum anywhere near the given crossing
     */
    public static CityPlan plan(CityMap map, int cx, int cz, List<CityWish> wishes, Params p) {
        CityPlan dry = attempt(map, cx, cz, wishes, p);
        if (dry != null && town(dry) > 0.6 * wishes.stream().filter(w -> !w.site().outside()).count()) return dry;
        if (java.util.Arrays.equals(map.water, map.drained().water)) return dry;
        CityPlan drained = attempt(map.drained(), cx, cz, wishes, p);
        if (drained == null || dry != null && town(drained) < 1.4 * town(dry)) return dry;
        drained.drained = true;
        return drained;
    }

    private static long town(CityPlan p) { return p.lots.stream().filter(l -> !l.wish().site().outside()).count(); }

    private static CityPlan attempt(CityMap map, int cx, int cz, List<CityWish> wishes, Params p) {
        Map<Integer, Integer> cap = new HashMap<>();
        for (int attempt = 0; ; attempt++) {
            CityPlanner c = new CityPlanner(map, cx, cz, wishes, p, cap);
            if (!(p.core() == null ? c.crossing() : c.crossingOfCore())) return null;
            c.settle();
            if (c.lots.isEmpty() || c.lots.getFirst().wish().site() != CityWish.Site.FORUM) return null;      // too steep even for the square
            Outline o = c.outline();
            // where the straightened wall runs into the water the strips that stick out there are shortened
            if (attempt < 6 && c.shorten(o)) continue;
            return c.finish(o);
        }
    }

    /** Earth the middle laid down beforehand would need here at the best crossing near the given one; 1000 = there is no room for it. */
    public static double effort(CityMap map, int mid, List<CityWish> wishes, Params p) {
        CityPlanner c = new CityPlanner(map, mid, mid, wishes, p, new HashMap<>());
        return c.crossingOfCore() ? c.coreCost() : 1000;
    }

    private static int key(int quarter, int strip) { return quarter * 100 + strip; }

    private boolean shorten(Outline o) {
        Map<Integer, Integer> least = new HashMap<>();
        for (int q = 0; q < 4; q++) {
            Frame f = frames[q];
            List<Strip> mine = new ArrayList<>();
            for (Strip s : strips) if (s.f == f && !s.blocks.isEmpty()) mine.add(s);
            for (int k = 0; k < mine.size(); k++) {
                Strip s = mine.get(k);
                int wet = 0;
                for (int v = s.v0; v < s.v0 + s.depth; v += 2)
                    for (int u = Math.max(0, s.end - 20); u < s.end + 60; u += 2) {
                        int x = f.x(u, v), z = f.z(u, v);
                        if (o.has(x, z) && map.shore[z * map.w + x] < 3) wet++;
                    }
                if (wet < 6) continue;
                for (int n : new int[]{k - 1, k + 1}) {
                    if (n < 0 || n >= mine.size() || mine.get(n).end <= s.end) continue;
                    int to = Math.max(s.end, s.limit);
                    if (mine.get(n).end > to) least.merge(key(q, mine.get(n).index), to, Math::min);
                    else least.merge(key(q, mine.get(n).index), Math.max(45, mine.get(n).end - 12), Math::min);
                }
            }
        }
        boolean news = false;
        for (var e : least.entrySet()) if (cap.getOrDefault(e.getKey(), 999) > e.getValue()) { cap.put(e.getKey(), e.getValue()); news = true; }
        return news;
    }

    // ------------------------------------------------------------------ crossing and forum

    /** Chooses the corner for the forum and moves the crossing a little if that saves a lot of digging. */
    private boolean crossing() {
        CityWish market = wishes.stream().filter(w -> w.site() == CityWish.Site.FORUM).findFirst().orElseThrow();
        int[] large = wishes.stream().filter(CityPlanner::giant).mapToInt(w -> Math.max(w.sizeX(), w.sizeZ())).sorted().toArray();
        int size = Math.max(market.sizeX(), market.sizeZ()), bx = cx, bz = cz;
        double best = Double.MAX_VALUE;
        for (int dz = -24; dz <= 24; dz += 4)
            for (int dx = -24; dx <= 24; dx += 4) {
                double streets = blockedStreets(bx + dx, bz + dz);
                for (int q = 0; q < 4; q++) {
                    int x = bx + dx, z = bz + dz;
                    Rect f = corner(x, z, q, size);
                    if (!map.in(f.expand(4)) || map.blocked(f.expand(3)) > 0 || map.blocked(new Rect(x - HALF, z - HALF, x + HALF, z + HALF)) > 0) continue;
                    double[] e = map.earthwork(f, map.mean(f));
                    double cost = e[0] * 3 + Math.max(0, Math.max(e[1], e[2]) - 3) + Math.hypot(dx, dz) * 0.06
                            + (p.variant() == 0 ? 0 : new java.util.Random(p.variant() * 7919L + q * 31L + (x / 8) * 131L + (z / 8) * 17L).nextInt(1000) * 0.0016)
                            + Math.max(0, 34 - map.shore(new Rect(x, z, x, z))) * 0.12     // both sides of the main streets should have room
                            + streets + besides(x, z, q, large);
                    if (cost < best) { best = cost; cx = x; cz = z; forumQuarter = q; forum = f; }
                }
            }
        return forum != null;
    }

    /** A pond, an old ruin or a steep step right on the axis cuts a main street short: a few steps aside it may run on to its gate. */
    private double blockedStreets(int x, int z) {
        double cost = 0;
        int far = Math.min(p.radius(), 110);
        for (int s = 0; s < 4; s++) cost += STREET_CUT * (far - reach(new Rect(x, z, x, z), s, HALF, far, STEEP_MAIN, 0)) / far;
        return cost;
    }

    private static final double STREET_CUT = 5;

    // ------------------------------------------------------------------ a middle laid down beforehand

    /** Deepest cut and highest fill under one of its buildings: they carry the hills they stand on with them. */
    private static final int CORE_EARTH = 13;

    private void coreFrames() { for (int q = 0; q < 4; q++) frames[q] = new Frame(cx + qx(q) * (HALF + 1 + across()), cz + qz(q) * (HALF + 1 + along()), qx(q), qz(q), false); }

    /** Width of the promenades beside the main street that runs east and west, and beside the other one. */
    private int along() { return p.core() == null ? 0 : p.core().along(); }
    private int across() { return p.core() == null ? 0 : p.core().across(); }

    /** Streets wider than others, behind these blocks. */
    private final Map<BlockPacker.Block, Integer> broad = new java.util.IdentityHashMap<>();

    private int wish(String id) { return wish(id, java.util.Set.of()); }

    /** The first building of this kind that has no place yet. */
    private int wish(String id, java.util.Set<Integer> placed) {
        for (int i = 0; i < wishes.size(); i++) if (wishes.get(i).id().equals(id) && !placed.contains(i)) return i;
        return -1;
    }

    /** Moves the crossing until the great buildings need the least earth and none of them stands in the water. */
    private boolean crossingOfCore() {
        int bx = cx, bz = cz;
        double best = Double.MAX_VALUE;
        for (int step : new int[]{16, 8, 4}) {
            int ox = best == Double.MAX_VALUE ? bx : cx, oz = best == Double.MAX_VALUE ? bz : cz, reach = step == 16 ? 2 : 1;
            for (int b = -reach; b <= reach; b++)
                for (int a = -reach; a <= reach; a++) {
                    cx = ox + a * step;
                    cz = oz + b * step;
                    double cost = coreCost() + Math.hypot(cx - bx, cz - bz) * 0.02;
                    if (cost < best) { best = cost; forumQuarter = CityCore.FORUM_QUARTER; bestX = cx; bestZ = cz; }
                }
            cx = bestX;
            cz = bestZ;
        }
        if (best == Double.MAX_VALUE) return false;
        coreFrames();
        CityCore.Strip s = p.core().quarters().get(forumQuarter).getFirst();
        CityCore.Block b = s.blocks().getFirst();
        int w = wish(b.lots().getFirst().id());
        if (w < 0) return false;
        forum = CityCore.place(frames[forumQuarter], 0, s.depth(), 0, b.length(), wishes.get(w), b.lots().getFirst());
        return map.in(forum.expand(4)) && map.blocked(forum) == 0;
    }

    private int bestX, bestZ;

    private double coreCost() {
        coreFrames();
        int[] far = new int[4];
        for (int s = 0; s < 4; s++) far[s] = reach(new Rect(cx, cz, cx, cz), s, HALF, p.radius(), STEEP_MAIN, 0);
        double sum = blockedStreets(cx, cz) * 4;
        for (int s = 0; s < 4; s++) sum += map.blocked(paved(s, far[s])) * 0.02;
        for (int q = 0; q < 4; q++) {
            int v0 = 0;
            for (CityCore.Strip s : p.core().quarters().get(q)) {
                int u0 = 0;
                for (CityCore.Block b : s.blocks()) {
                    for (CityCore.Site site : b.lots()) {
                        int w = wish(site.id());
                        if (w < 0) continue;
                        Rect r = CityCore.place(frames[q], v0, s.depth(), u0, b.length(), wishes.get(w), site);
                        if (!map.in(r.expand(4))) return Double.MAX_VALUE;
                        double[] e = map.earthwork(r, map.mean(r));
                        double size = r.sizeX() * r.sizeZ() / 2500.0;
                        if (map.blocked(r.expand(1)) > 0 || Math.max(e[1], e[2]) > CORE_EARTH || beyond(q, v0, r, site.side(), far)) sum += MISSING * (1 + size);
                        sum += size * (e[0] * 3 + Math.max(0, Math.max(e[1], e[2]) - 5) * 1.5) + map.blocked(r.expand(1)) * 0.03;
                    }
                    u0 += b.length() + b.street();
                }
                v0 += s.depth() + SIDE;
            }
        }
        return sum;
    }

    /** What it costs when one of the great buildings finds no place. */
    private static final double MISSING = 8;

    /** The broad main street from the crossing towards a side. */
    private Rect paved(int s, int far) { return s % 2 == 0 ? stretch(false, s == 0 ? -far : 0, s == 0 ? 0 : far, HALF + across()) : stretch(true, s == 3 ? -far : 0, s == 3 ? 0 : far, HALF + along()); }

    /** Would its entrance open onto a main street that has ended before? {@code far} = how far each of the four runs. */
    private boolean beyond(int q, int v0, Rect r, int side, int[] far) {
        int ew = qx(q) > 0 ? 1 : 3, ns = qz(q) > 0 ? 2 : 0;
        if (v0 == 0 && facesMain(q, side)) return Math.abs(r.centerX() - cx) + 4 > far[ew];
        boolean first = Math.min(Math.abs(r.minX() - cx), Math.abs(r.maxX() - cx)) <= HALF + 1 + across() + BlockPacker.SETBACK;
        return first && side == (ew + 2) % 4 && Math.abs(r.centerZ() - cz) + 4 > far[ns];
    }

    /** Puts the strips of the core down; behind them, and beside them where they end early, the city goes on by itself. */
    private void core(PriorityQueue<Strip> frontier) {
        java.util.Set<Integer> placed = new java.util.HashSet<>();
        for (int q = 0; q < 4; q++) {
            Strip before = null;
            for (CityCore.Strip c : p.core().quarters().get(q)) {
                int v0 = before == null ? 0 : before.v0 + before.depth + SIDE;
                Strip s = new Strip(frames[q], before == null ? 0 : before.index + 1, v0, c.depth());
                strips.add(s);
                s.laid = true;
                s.limit = Math.min(p.radius(), Math.min(before == null ? reach[s.f.side(Frame.U_HIGH)] - HALF - 1 : streetReach(s.f, v0 - SIDE), streetReach(s.f, v0 + s.depth)));
                int shore = Math.max(waterReach(s.f, v0 + s.depth), before == null ? 0 : waterReach(s.f, v0 - SIDE));       // nothing on the far side of a river
                for (CityCore.Block b : c.blocks()) {
                    List<Lot> here = new ArrayList<>();
                    List<Integer> used = new ArrayList<>();
                    for (CityCore.Site site : b.lots()) {
                        int i = wish(site.id(), placed);
                        if (i < 0) continue;
                        Rect r = CityCore.place(s.f, v0, s.depth, s.u, b.length(), wishes.get(i), site);
                        double[] e = map.in(r.expand(2)) ? map.earthwork(r, map.mean(r)) : new double[]{99, 99, 99};
                        if (map.blocked(r.expand(1)) > 0 || Math.max(e[1], e[2]) > CORE_EARTH || beyond(q, v0, r, site.side(), reach) || (before != null || !facesMain(q, site.side())) && s.u > shore) continue;
                        here.add(Lot.of(wishes.get(i), r, site.side(), wishes.get(i).tier()));
                        used.add(i);
                        placed.add(i);
                    }
                    if (!here.isEmpty()) {
                        BlockPacker.Block made = new BlockPacker.Block(s.u, b.length(), here, used, 1);
                        s.blocks.add(made);
                        lots.addAll(here);
                        addBlock(s, made);
                        open.removeAll(used);
                        s.end = s.u + b.length();
                        if (b.street() > SIDE) broad.put(made, b.street());
                    }
                    s.u += b.length() + b.street();
                }
                if (s.depth <= STRIP + 14 && distance(s) < p.radius()) frontier.add(s);
                before = s;
            }
            Strip n = strip(frames[q], before, q);
            if (n != null) frontier.add(n);
        }
    }

    // ------------------------------------------------------------------ palaces

    /** Too large for an ordinary insula: palaces and great temples get one of their own beside the forum. */
    private static boolean giant(CityWish w) { return w.site() == CityWish.Site.AT_FORUM && Math.min(w.front(), w.depth()) + 2 * BlockPacker.SETBACK > STRIP + 3; }

    /** Earthworks for the giants (sizes in ascending order) in the quarters beside a forum in quarter q. */
    private double besides(int x, int z, int q, int[] large) {
        double sum = 0;
        for (int k = large.length - 1, n = 0; k >= 0 && n < 2; k--, n++) {
            double least = 60;
            for (int o = 1; o <= 2; o++) {
                Rect r = corner(x, z, q ^ (large.length > 1 && n == 1 ? 3 - o : o), large[k]);
                if (!map.in(r.expand(4)) || map.blocked(r.expand(1)) > 0) continue;
                double[] e = map.earthwork(r, map.mean(r));
                least = Math.min(least, e[0] * 3 + Math.max(0, Math.max(e[1], e[2]) - 5) * 3);
            }
            sum += least;
        }
        return sum;
    }

    /** The insula of a giant: which wish, where it stands and how large the insula is. */
    private record Giant(int wish, Lot lot, int depth, int length) {}

    private final Giant[] giants = new Giant[4];

    /** Every giant gets the first insula of a quarter, facing the forum across the main street if the ground allows it. */
    private void giants() {
        List<Integer> large = new ArrayList<>(open.stream().filter(i -> giant(wishes.get(i))).toList());
        large.sort(Comparator.comparingInt(i -> -wishes.get(i).sizeX() * wishes.get(i).sizeZ()));
        for (int i : large) {
            CityWish w = wishes.get(i);
            Giant best = null;
            int home = -1;
            double least = Double.MAX_VALUE;
            for (int across = 1; across <= 3; across++) {
                int q = forumQuarter ^ across;
                if (giants[q] != null) continue;
                Frame f = frames[q];
                boolean head = across == 3 || (across == 1) != f.swap();       // it looks along the strip or across it
                int in = BlockPacker.SETBACK, front = w.front(), deep = w.depth();
                Lot lot = head ? Lot.of(w, f.rect(in, in, in + deep - 1, in + front - 1), f.side(Frame.U_LOW), w.tier())
                        : Lot.of(w, f.rect(in, in, in + front - 1, in + deep - 1), f.side(Frame.V_LOW), w.tier());
                double cost = packer.earth(lot, GIANT_EARTH) + (across == 3 ? 4 : 0);
                if (cost >= least) continue;
                least = cost;
                home = q;
                best = new Giant(i, lot, (head ? front : deep) + 2 * in, (head ? deep : front) + 2 * in);
            }
            if (best != null) giants[home] = best;
        }
    }

    /** Deepest cut and highest fill under a giant: more than under a house, its terraces are part of the show. */
    private static final int GIANT_EARTH = 10;

    private static int qx(int q) { return q % 2 == 0 ? -1 : 1; }

    private static int qz(int q) { return q < 2 ? -1 : 1; }

    private static Rect corner(int x, int z, int q, int size) {
        int near = HALF + 1 + BlockPacker.SETBACK, far = near + size - 1;
        return new Rect(qx(q) > 0 ? x + near : x - far, qz(q) > 0 ? z + near : z - far, qx(q) > 0 ? x + far : x - near, qz(q) > 0 ? z + far : z - near);
    }

    // ------------------------------------------------------------------ the whole plan

    private boolean[] gate = new boolean[4];
    private List<Outline.Side> sides;

    private void settle() {
        for (int s = 0; s < 4; s++) reach[s] = reach(new Rect(cx, cz, cx, cz), s, HALF, p.radius() + 40, STEEP_MAIN, 0);
        packer = new BlockPacker(map, forum, wishes, p.variant());
        for (int i = 0; i < wishes.size(); i++) if (!wishes.get(i).site().outside() && wishes.get(i).site() != CityWish.Site.FORUM) open.add(i);
        CityWish market = wishes.stream().filter(w -> w.site() == CityWish.Site.FORUM).findFirst().orElseThrow();
        if (p.core() == null) for (int q = 0; q < 4; q++) frames[q] = frame(q);
        else coreFrames();
        if (p.core() == null) giants();
        PriorityQueue<Strip> frontier = new PriorityQueue<>(Comparator.comparingDouble(s -> s.u == 0 && s.index == 0 && s.f == frames[forumQuarter] ? -1 : distance(s) + 0.01 * (List.of(frames).indexOf(s.f) ^ forumQuarter)));       // the square before everything else
        if (p.core() != null) core(frontier);
        else for (int q = 0; q < 4; q++) {
            Strip s = strip(frames[q], null, q);
            if (s != null) frontier.add(s);
        }
        while (!frontier.isEmpty() && open.stream().anyMatch(i -> wishes.get(i).site() != CityWish.Site.FILLER)) {
            Strip s = frontier.poll();
            int q = List.of(frames).indexOf(s.f);
            if (s.u == 0 && !s.laid) {                               // the next strip of the quarter opens behind this one
                Strip n = strip(s.f, s, q);
                if (n != null) frontier.add(n);
            }
            boolean start = s.u == 0;
            if (q == forumQuarter && s.index == 0 && start) {
                lots.add(Lot.of(market, forum, market.side(), 0));
                s.blocks.add(new BlockPacker.Block(0, forum.sizeX() + 2 * BlockPacker.SETBACK, List.of(lots.getLast()), List.of(), 1));
                addBlock(s, s.blocks.getLast());
                s.u = forum.sizeX() + 2 * BlockPacker.SETBACK + SIDE;
                s.end = s.u - SIDE;
            } else if (start && s.index == 0 && giants[q] != null) {
                Giant g = giants[q];
                BlockPacker.Block b = new BlockPacker.Block(0, g.length, List.of(g.lot), List.of(g.wish), 1);
                s.blocks.add(b);
                lots.add(g.lot);
                addBlock(s, b);
                open.removeAll(b.used());
                s.end = g.length;
                s.u = s.end + SIDE;
            } else {
                boolean besideForum = q == forumQuarter && s.index == 0 && s.blocks.size() == 1;
                BlockPacker.Block b = s.limit - s.u < 24 ? null : packer.pack(s.f, s.v0, s.depth, s.u, s.limit, start && (p.core() == null || s.v0 + s.depth <= reach[s.f.side(Frame.V_HIGH)] - HALF) || besideForum, open);
                if (b == null) {                                     // nothing can stand here: a green insula, then try again behind it
                    s.u += 24 + SIDE;
                    if (s.u + 30 > s.limit || distance(s) > p.radius()) continue;
                } else {
                    s.blocks.add(b);
                    lots.addAll(b.lots());
                    addBlock(s, b);
                    open.removeAll(b.used());
                    s.end = b.u0() + b.length();
                    s.u = s.end + SIDE;
                }
            }
            if (distance(s) < p.radius()) frontier.add(s);
        }
        fillers();
    }

    /** Little squares, fountains and gardens where houses have left room beside a street. */
    private void fillers() {
        for (int i : new ArrayList<>(open)) {
            CityWish w = wishes.get(i);
            if (w.site() != CityWish.Site.FILLER) continue;
            Lot best = null;
            int home = -1;
            double most = 0;
            int n = -1;
            for (Rect b : blocks) {
                n++;
                if (n == blockOf.getFirst()) continue;                    // the forum has its insula to itself
                for (int side = 0; side < 4; side++) {
                    boolean along = side % 2 == 0;                          // the street runs along x
                    int front = w.front(), depth = w.depth(), room = (along ? b.sizeX() : b.sizeZ()) - front - 2 * BlockPacker.SETBACK;
                    if (room < 0 || (along ? b.sizeZ() : b.sizeX()) < depth + 2 * BlockPacker.SETBACK) continue;
                    for (int k = 0; k <= room; k++) {
                        int a = (along ? b.minX() : b.minZ()) + BlockPacker.SETBACK + k;
                        int c = switch (side) {
                            case 0 -> b.minZ() + BlockPacker.SETBACK;
                            case 1 -> b.maxX() - BlockPacker.SETBACK - depth + 1;
                            case 2 -> b.maxZ() - BlockPacker.SETBACK - depth + 1;
                            default -> b.minX() + BlockPacker.SETBACK;
                        };
                        Lot lot = Lot.of(w, along ? Rect.ofSize(a, c, front, depth) : Rect.ofSize(c, a, depth, front), side, w.tier());
                        double v = packer.filler(lot, lots);
                        if (Double.isNaN(v) || v <= most) continue;
                        most = v;
                        best = lot;
                        home = n;
                    }
                }
            }
            if (best == null) continue;
            lots.add(best);
            blockOf.add(home);
            open.remove((Integer) i);
        }
    }

    private void addBlock(Strip s, BlockPacker.Block b) {
        blocks.add(s.f.rect(b.u0(), s.v0, b.u0() + b.length() - 1, s.v0 + s.depth - 1));
        while (blockOf.size() < lots.size()) blockOf.add(blocks.size() - 1);
    }

    /** Side streets run along the slope, so that every strip becomes a terrace. */
    private Frame frame(int q) {
        double sx = 0, sz = 0;
        for (int b = 16; b <= 88; b += 8)
            for (int a = 16; a <= 88; a += 8) {
                int x = cx + qx(q) * a, z = cz + qz(q) * b;
                if (!map.in(x - 5, z - 5) || !map.in(x + 5, z + 5) || map.wet(x, z)) continue;
                sx += Math.abs(map.smooth[z * map.w + x + 5] - map.smooth[z * map.w + x - 5]);
                sz += Math.abs(map.smooth[(z + 5) * map.w + x] - map.smooth[(z - 5) * map.w + x]);
            }
        boolean swap = sx > sz * 1.1;
        // the main street at u = 0 must lead on to further strips; if it is blocked, the other one carries them
        int across = reach[swap ? (qx(q) > 0 ? 1 : 3) : (qz(q) > 0 ? 2 : 0)], along = reach[swap ? (qz(q) > 0 ? 2 : 0) : (qx(q) > 0 ? 1 : 3)];
        if (across < 60 && along > across + 30) swap = !swap;
        return new Frame(cx + qx(q) * (HALF + 1), cz + qz(q) * (HALF + 1), qx(q), qz(q), swap);
    }

    /** Mean slope of the ground across the strips behind {@code v}. */
    private double across(Frame f, int v) {
        double sum = 0;
        int n = 0;
        for (int u = 10; u < 100; u += 10) {
            int ax = f.x(u, v), az = f.z(u, v), bx = f.x(u, v + 30), bz = f.z(u, v + 30);
            if (!map.in(bx, bz) || !map.in(ax, az) || map.wet(bx, bz) || map.wet(ax, az)) continue;
            sum += Math.abs(map.smooth[bz * map.w + bx] - map.smooth[az * map.w + ax]) / 30;
            n++;
        }
        return n == 0 ? 0 : sum / n;
    }

    /** Opens the strip behind {@code before} (null = the first one, at the main street). */
    private Strip strip(Frame f, Strip before, int q) {
        int v0 = before == null ? 0 : before.v0 + before.depth + SIDE;
        int depth = STRIP, side = f.side(Frame.V_HIGH);
        if (q == forumQuarter && before == null) depth = forum.sizeZ() + 2 * BlockPacker.SETBACK;
        else if (before == null && giants[q] != null) depth = giants[q].depth;
        else {
            // a steep hillside gets narrow terraces with one row of houses instead of deep ones with two
            double steep = across(f, v0);
            int wish = steep > (before == null ? 0.36 : 0.26) ? 25 : STRIP;
            double best = Double.MAX_VALUE;                          // put the next street where the ground is even
            for (int t = wish - 3; t <= wish + 3; t++) {
                double c = roughness(f, v0 + t) + Math.abs(t - wish) * 0.02;
                if (c < best) { best = c; depth = t; }
            }
        }
        if (v0 + depth + SIDE > reach[side] - HALF || v0 + depth > p.radius()) {
            if (before != null || giants[q] == null) return null;
            giants[q] = null;
            return strip(f, null, q);
        }
        Strip s = new Strip(f, before == null ? 0 : before.index + 1, v0, depth);
        int low = before == null ? reach[f.side(Frame.U_HIGH)] - HALF - 1 : streetReach(f, v0 - SIDE);
        int high = streetReach(f, v0 + depth);
        s.limit = Math.min(Math.min(low, high), Math.min(p.radius(), cap.getOrDefault(key(q, s.index), 999)));
        // the wall has long straight sides: strips that would end almost level end level
        if (before != null && Math.abs(s.limit - before.limit) < Outline.MIN_SIDE) {
            int both = Math.min(s.limit, before.limit);
            if (before.end <= both) before.limit = both;
            s.limit = both;
        }
        if (before == null && giants[q] != null && s.limit < giants[q].length) {        // no room for it here after all
            giants[q] = null;
            return strip(f, null, q);
        }
        if (s.limit < 30) return null;
        strips.add(s);
        return s;
    }

    private double roughness(Frame f, int v) {
        double sum = 0;
        int n = 0;
        for (int u = 0; u < 96; u += 4) {
            Rect r = f.rect(u, v, u + 3, v + SIDE - 1);
            if (!map.in(r)) break;
            sum += Math.abs(map.mean(r) - map.smooth[r.centerZ() * map.w + r.centerX()]) + map.blocked(r) * 0.5;
            n++;
        }
        return n == 0 ? 9 : sum / n;
    }

    private int streetReach(Frame f, int v) {
        Rect start = f.rect(0, v, 0, v + SIDE - 1);
        return reach(start, f.side(Frame.U_HIGH), 0, p.radius() + 30, STEEP_SIDE, SHORE);
    }

    private int waterReach(Frame f, int v) { return reach(f.rect(0, v, 0, v + SIDE - 1), f.side(Frame.U_HIGH), 0, p.radius() + 30, 99, 0); }

    /** Does an entrance on this side of a building in the first strip open onto the main street that runs east and west? */
    private boolean facesMain(int q, int side) { return side == (qz(q) > 0 ? 0 : 2); }

    /** How far a street can run from {@code start} towards a side before water, a building or a cliff stops it. */
    private int reach(Rect start, int side, int half, int max, double steep, int shore) {
        int dx = Lot.DX[side], dz = Lot.DZ[side];
        for (int i = 1; i <= max; i++) {
            Rect r = new Rect(start.minX() + dx * i - Math.abs(dz) * half, start.minZ() + dz * i - Math.abs(dx) * half,
                    start.maxX() + dx * i + Math.abs(dz) * half, start.maxZ() + dz * i + Math.abs(dx) * half);
            if (!map.in(r.expand(5)) || map.blocked(r) > 0 || shore > 0 && map.shore(r) < shore) return i - 1;
            int x = r.centerX(), z = r.centerZ();
            if (i >= 4 && Math.abs(map.smooth[(z + 4 * dz) * map.w + x + 4 * dx] - map.smooth[(z - 4 * dz) * map.w + x - 4 * dx]) > steep * 8) return i - 1;
        }
        return max;
    }

    /** Order of building: from the forum outwards, a round town rather than a long one. */
    private double distance(Strip s) {
        Rect r = s.f.rect(s.u, s.v0, s.u + 24, s.v0 + s.depth);
        double dx = Math.abs(r.centerX() - cx), dz = Math.abs(r.centerZ() - cz);
        return 0.5 * Math.hypot(dx, dz) + 0.5 * Math.max(dx, dz);
    }

    // ------------------------------------------------------------------ streets, wall, heights

    private Outline outline() {
        Outline outline = new Outline(map);
        strips.removeIf(s -> s.blocks.isEmpty());
        for (Strip s : strips) for (var b : s.blocks) outline.fill(s.f.rect(b.u0(), s.v0, b.u0() + b.length() - 1, s.v0 + s.depth - 1).expand(Outline.BELT));
        if (p.core() != null) for (Strip s : strips) {                   // the broad streets between them belong to the town
            int u1 = s.blocks.getLast().u0() + s.blocks.getLast().length() - 1;
            if (s.index == 0) outline.fill(s.f.rect(-MAIN, -MAIN - 2 * along(), u1, -1).expand(Outline.BELT));
            outline.fill(s.f.rect(-MAIN - 2 * across(), s.v0, -1, s.v0 + s.depth - 1).expand(Outline.BELT));
        }
        outline.fill(new Rect(cx - HALF, cz - HALF, cx + HALF, cz + HALF).expand(Outline.BELT));
        List<Rect> standing = map.standing();
        for (int round = 0; round < 6; round++) {
            outline.takeIn(standing, 24);
            sides = outline.straighten();
            boolean changed = false;
            for (int s = 0; s < 4; s++) if (reach[s] >= edge(outline, s) + WallPlan.GATE_OUT + 8) gate[s] = true; else gate[s] = false;
            if (!gate[0] && !gate[1] && !gate[2] && !gate[3]) force(outline, gate);
            for (int s = 0; s < 4; s++) {                            // a gate needs a straight side around the main street
                int edge = edge(outline, s);
                if (gate[s] && !straightAt(sides, s)) {
                    int x = cx + Lot.DX[s] * edge, z = cz + Lot.DZ[s] * edge, half = WallPlan.GATE_HALF + WallPlan.TOWER_HALF + 3;
                    outline.fill(s % 2 == 0 ? new Rect(x - half, Math.min(z, cz), x + half, Math.max(z, cz)) : new Rect(Math.min(x, cx), z - half, Math.max(x, cx), z + half));
                    changed = true;
                }
            }
            if (!changed) break;
        }
        return outline;
    }

    private CityPlan finish(Outline outline) {
        List<Street> streets = streets(outline, sides, gate);
        List<CityWish> all = new ArrayList<>(wishes);
        for (CityWish w : wishes)                                       // a palace that finds no room beside the forum becomes a villa before the gates; barracks and what else a village needs go there too
            if ((giant(w) || p.core() == null && w.tier() == 0 && w.site() == CityWish.Site.TOWN) && lots.stream().noneMatch(l -> l.wish() == w)) all.add(new CityWish(w.id(), CityWish.Site.OUTSIDE, w.sizeX(), w.sizeZ(), w.side(), w.door(), w.tier(), 30));
        List<CityPlan.Arch> arches = new ArrayList<>();
        if (p.core() != null) for (CityCore.Arch a : p.core().arches())
            if (a.at() < edge(outline, a.leg()) - 24) arches.add(new CityPlan.Arch(a.id(), cx + Lot.DX[a.leg()] * a.at(), cz + Lot.DZ[a.leg()] * a.at(), a.leg(), 0));
        return CityPlan.assemble(map, cx, cz, streets, lots, blocks, blockOf, sides, gates(outline, gate), outline, all, p, arches, List.copyOf(promenades));
    }

    /** No main street gets out on gentle ground: the least steep one becomes the gate road, whatever steps it takes. */
    private void force(Outline o, boolean[] gate) {
        for (double steep : new double[]{1.1, 1.5, 2.5, 9}) {
            int best = -1, room = 0;
            for (int s = 0; s < 4; s++) {
                int r = reach(new Rect(cx, cz, cx, cz), s, HALF, p.radius() + 40, steep, 0), left = r - edge(o, s) - WallPlan.GATE_OUT - 8;
                if (left >= 0 && (best < 0 || left > room)) { best = s; room = left; }
            }
            if (best < 0) continue;
            gate[best] = true;
            reach[best] = reach(new Rect(cx, cz, cx, cz), best, HALF, p.radius() + 40, steep, 0);
            return;
        }
    }

    /** Distance from the crossing to the axis of the wall. */
    private int edge(Outline o, int side) {
        int i = 0;
        while (o.has(cx + Lot.DX[side] * (i + 1), cz + Lot.DZ[side] * (i + 1))) i++;
        return i;
    }

    private boolean straightAt(List<Outline.Side> sides, int s) {
        int need = WallPlan.GATE_HALF + WallPlan.TOWER_HALF + 1, at = s % 2 == 0 ? cx : cz;
        for (var e : sides) if (e.out() == s && at - e.lo() >= need && e.hi() - at >= need) return true;
        return false;
    }

    private List<WallPlan.Gate> gates(Outline o, boolean[] gate) {
        List<WallPlan.Gate> out = new ArrayList<>();
        for (int s = 0; s < 4; s++) if (gate[s]) { int e = edge(o, s); out.add(new WallPlan.Gate(cx + Lot.DX[s] * e, cz + Lot.DZ[s] * e, s, 0)); }
        return out;
    }

    private List<Street> streets(Outline o, List<Outline.Side> sides, boolean[] gate) {
        List<Street> out = new ArrayList<>();
        // main streets to their gates and a stretch beyond, where the overland roads join
        int[] end = new int[4];
        for (int s = 0; s < 4; s++) {
            int e = edge(o, s);
            end[s] = gate[s] ? e + WallPlan.GATE_OUT : Math.min(reach[s], e - Outline.LANE_NEAR);
        }
        int[] wide = new int[4];                                         // the promenades end before the gates
        for (int s = 0; s < 4; s++) wide[s] = Math.min(end[s], edge(o, s) - (gate[s] ? 16 : Outline.LANE_NEAR + 4));
        if (p.core() != null) for (int s = 0; s < 4; s++) while (wide[s] > lastHouse(s) && map.blocked(across(s, wide[s])) > 0) wide[s]--;       // nor do they run on into a lake
        arm(out, false, across(), end[0], wide[0], wide[2], end[2]);
        arm(out, true, along(), end[3], wide[3], wide[1], end[1]);
        for (int s = 0; s < 4; s++) if (gate[s]) {
            int a = end[s] + 1, b = Math.min(reach[s], end[s] + 16);
            if (b <= a) continue;
            int x0 = cx + Lot.DX[s] * a, z0 = cz + Lot.DZ[s] * a, x1 = cx + Lot.DX[s] * b, z1 = cz + Lot.DZ[s] * b, h = HALF - 1;
            out.add(new Street(s % 2 == 0 ? new Rect(x0 - h, Math.min(z0, z1), x0 + h, Math.max(z0, z1)) : new Rect(Math.min(x0, x1), z0 - h, Math.max(x0, x1), z0 + h),
                    s % 2 == 1, Street.Kind.OUTSIDE, 0));
        }
        // the lane behind the wall
        int n = sides.size();
        for (int i = 0; i < n; i++) {
            Outline.Side a = sides.get((i + n - 1) % n), b = sides.get(i), c = sides.get((i + 1) % n);
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (var other : List.of(a, c)) for (int k : new int[]{Outline.LANE_NEAR, Outline.LANE_FAR}) {
                int at = other.alongX() ? other.z(0, k) : other.x(0, k);
                lo = Math.min(lo, at);
                hi = Math.max(hi, at);
            }
            int l0 = b.alongX() ? b.z(0, Outline.LANE_NEAR) : b.x(0, Outline.LANE_NEAR), l1 = b.alongX() ? b.z(0, Outline.LANE_FAR) : b.x(0, Outline.LANE_FAR);
            Rect r = b.alongX() ? new Rect(lo, Math.min(l0, l1), hi, Math.max(l0, l1)) : new Rect(Math.min(l0, l1), lo, Math.max(l0, l1), hi);
            out.add(new Street(r, b.alongX(), Street.Kind.WALL_LANE, 0));
        }
        boolean[] lane = new boolean[map.w * map.d];
        for (Street s : out) if (s.kind() == Street.Kind.WALL_LANE) CityPlan.each(s.rect(), map.w, map.d, i -> lane[i] = true);
        // side streets of every strip, out to the lane
        Map<Frame, Map<Integer, Integer>> lines = new HashMap<>();
        for (Strip s : strips) {
            var m = lines.computeIfAbsent(s.f, k -> new java.util.TreeMap<>());
            if (s.index > 0) m.merge(s.v0 - SIDE, s.end, Math::max);
            m.merge(s.v0 + s.depth, s.end, Math::max);
        }
        for (var fe : lines.entrySet()) {
            Frame f = fe.getKey();
            for (var e : fe.getValue().entrySet()) {
                int v = e.getKey(), u = e.getValue() + SIDE - 1, limit = streetReach(f, v);
                int to = toLane(f, v, u, limit, lane);
                out.add(new Street(f.rect(-MAIN - 2 * across(), v, to < 0 ? u : to, v + SIDE - 1), f.alongX(), Street.Kind.SIDE, 0));
            }
        }
        for (Strip s : strips) for (var b : s.blocks) {
            int u = b.u0() + b.length();
            int broadly = broad.getOrDefault(b, SIDE);
            Rect r = s.f.rect(u, s.v0 - (s.index == 0 ? MAIN + 2 * along() : SIDE), u + broadly - 1, s.v0 + s.depth + SIDE - 1);
            out.add(new Street(r, !s.f.alongX(), Street.Kind.SIDE, 0));
            if (broadly > MAIN) promenades.add(new CityPlan.Promenade(s.f.rect(u, 0, u + broadly - 1, s.v0 + s.depth - 1), !s.f.alongX(), HALF));
        }
        return out;
    }

    private final List<CityPlan.Promenade> promenades = new ArrayList<>();

    /** One row of the broad main street, {@code at} blocks from the crossing. */
    private Rect across(int s, int at) {
        int half = HALF + (s % 2 == 0 ? across() : along()), x = cx + Lot.DX[s] * at, z = cz + Lot.DZ[s] * at;
        return s % 2 == 0 ? new Rect(x - half, z, x + half, z) : new Rect(x, z - half, x, z + half);
    }

    /** How far from the crossing the last insula beside a main street ends. */
    private int lastHouse(int side) {
        int far = 0;
        for (Strip s : strips) {
            boolean alongX = side % 2 == 1;
            if (s.blocks.isEmpty() || (alongX ? s.index != 0 : s.blocks.getFirst().u0() > 0)) continue;
            Rect r = s.f.rect(0, s.v0, s.blocks.getLast().u0() + s.blocks.getLast().length() - 1, s.v0 + s.depth - 1);
            far = Math.max(far, switch (side) { case 0 -> cz - r.minZ(); case 1 -> r.maxX() - cx; case 2 -> r.maxZ() - cz; default -> cx - r.minX(); });
        }
        return far;
    }

    /** A main street from one end to the other; between {@code a} and {@code b} it has promenades beside it. */
    private void arm(List<Street> out, boolean alongX, int beside, int from, int a, int b, int to) {
        a = a < 20 ? 0 : a;                                              // a short arm stays narrow
        b = b < 20 ? 0 : b;
        if (beside == 0 || a + b == 0) { out.add(new Street(stretch(alongX, -from, to, HALF), alongX, Street.Kind.MAIN, 0)); return; }
        a = Math.max(a, Math.min(from, HALF));
        b = Math.max(b, Math.min(to, HALF));
        Rect r = stretch(alongX, -a, b, HALF + beside);
        if (a < from) out.add(new Street(stretch(alongX, -from, -a - 1, HALF), alongX, Street.Kind.MAIN, 0));
        out.add(new Street(r, alongX, Street.Kind.MAIN, 0));
        if (b < to) out.add(new Street(stretch(alongX, b + 1, to, HALF), alongX, Street.Kind.MAIN, 0));
        promenades.add(new CityPlan.Promenade(r, alongX, HALF));
    }

    private Rect stretch(boolean alongX, int from, int to, int half) { return alongX ? new Rect(cx + from, cz - half, cx + to, cz + half) : new Rect(cx - half, cz + from, cx + half, cz + to); }

    /** Last position of a side street that runs on from {@code u} to the lane behind the wall; −1 if it does not get there. */
    private int toLane(Frame f, int v, int u, int limit, boolean[] lane) {
        for (int k = u; k <= limit; k++) {
            int x = f.x(k, v + 1), z = f.z(k, v + 1);
            if (!map.in(x, z)) return -1;
            if (lane[z * map.w + x]) return k + SIDE - 1;
        }
        return -1;
    }
}
