package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * The finished plan: building sites and wall, and for every column of the map what it is used for, how high it has to lie
 * and when its turn comes. All coordinates are map columns, heights are world y of the top ground block. Can be saved.
 */
public final class CityPlan {
    /** An arch over a main street: middle of its passage, the way the street leads on from the crossing, the street's height there. */
    public record Arch(String id, int x, int z, int side, int level) {}

    /** Gates of honour over the main streets (Rome). */
    public List<Arch> arches = List.of();

    /** A broad street: its whole breadth, and how far the roadway reaches from its axis; trees, statues and fountains stand beside that. */
    public record Promenade(Rect rect, boolean alongX, int road) {
        /** Distance of a column from the axis, signed: north or west is negative. */
        public int off(int x, int z) { return alongX ? z - rect.centerZ() : x - rect.centerX(); }
        public boolean contains(int x, int z) { return rect.contains(x, z); }
    }

    /** Broad streets (Rome): the triumphs go along them. */
    public List<Promenade> promenades = List.of();

    /** The one this column belongs to, or null; where two meet, none. */
    public Promenade promenade(int x, int z) {
        Promenade r = null;
        for (Promenade p : promenades) if (p.contains(x, z)) { if (r != null) return null; r = p; }
        return r;
    }

    /** An insula and the tier it opens with. */
    public record Insula(Rect rect, int tier) {}

    public final int w, d, cx, cz;
    /** May be replaced as a whole when the player chooses other buildings. */
    public List<Lot> lots;
    public final List<Insula> insulae;
    public final WallPlan wall;
    /** Given ground height of streets, sites and wall, {@link #FREE} where the ground between them may lie as it likes. */
    public final int[] level;
    /** What a column is used for (constants below). */
    public final byte[] use;
    /** Tier with which a street or site is levelled and paved; {@link #WITH_WALL} = together with the wall. */
    public final byte[] stage;
    /** Kind of street per column (ordinal of {@link Street.Kind}, −1 = none). */
    public final byte[] streetKind;
    /** Columns the wall encloses, its axis included. */
    public final boolean[] inside;

    public static final int FREE = Integer.MIN_VALUE;
    public static final byte WITH_WALL = 100;
    public static final byte NATURAL = Grading.NATURAL, GRADED = Grading.GRADED, STREET = Grading.STREET, SITE = Grading.SITE, WALL = Grading.WALL;

    /** Only right after planning (for the checks and the bench): the finished ground, streets as a net. */
    int[] target;
    byte[] graded;
    StreetNet net;
    int[] sectionLevel;

    /** Swamps are filled up for this city. */
    boolean drained;

    private CityPlan(int w, int d, int cx, int cz, List<Lot> lots, List<Insula> insulae, WallPlan wall, int[] level, byte[] use, byte[] stage,
                     byte[] streetKind, boolean[] inside) {
        this.w = w;
        this.d = d;
        this.cx = cx;
        this.cz = cz;
        this.lots = lots;
        this.insulae = insulae;
        this.wall = wall;
        this.level = level;
        this.use = use;
        this.stage = stage;
        this.streetKind = streetKind;
        this.inside = inside;
    }

    /** The land as this plan sees it: swamps are ground if it drains them. */
    public CityMap land(CityMap survey) { return drained ? survey.drained() : survey; }

    /**
     * Ground of the whole map when everything up to {@code tier} is built, starting from the ground as it is now.
     *
     * @param now    see {@link #land}
     * @param useOut receives what every column is used for then (length w · d)
     */
    public int[] ground(CityMap now, int tier, boolean withWall, byte[] useOut) {
        int[] lv = new int[w * d];
        for (int i = 0; i < lv.length; i++) {
            boolean on = level[i] != FREE && (stage[i] <= tier || withWall && stage[i] == WITH_WALL
                    || withWall && streetKind[i] == Street.Kind.WALL_LANE.ordinal());
            lv[i] = on ? level[i] : FREE;
            useOut[i] = on ? use[i] : NATURAL;
        }
        return Grading.grade(now, lv, useOut);
    }

    /** Ring with which this column is laid out ({@link #WITH_WALL} = with the wall). */
    public int stage(int i) { return stage[i]; }

    /** The market square. */
    public Lot forum() { return lots.getFirst(); }

    static void each(Rect r, int w, int d, IntConsumer f) {
        for (int z = Math.max(0, r.minZ()); z <= Math.min(d - 1, r.maxZ()); z++)
            for (int x = Math.max(0, r.minX()); x <= Math.min(w - 1, r.maxX()); x++) f.accept(z * w + x);
    }

    /** Share of the insulae, nearest first, that open with tier 0, 1, 2 …. */
    private static final double[] RINGS = {0.22, 0.38, 0.55, 0.72, 0.88, 1};

    static CityPlan assemble(CityMap map, int cx, int cz, List<Street> streets, List<Lot> town, List<Rect> blocks, List<Integer> blockOf,
                             List<Outline.Side> sides, List<WallPlan.Gate> gates, Outline outline, List<CityWish> wishes, CityPlanner.Params p, List<Arch> arches, List<Promenade> promenades) {
        int w = map.w, d = map.d;
        // rings: every building opens with the city tier it is meant for and brings its whole insula along; what holds
        // nothing urgent follows by distance
        List<Insula> insulae = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            double share = (i + 1.0) / blocks.size();
            int t = 0;
            while (share > RINGS[t] + 1e-9) t++;
            for (int k = 0; k < town.size(); k++) if (blockOf.get(k) == i && town.get(k).wish().site() != CityWish.Site.FILLER) t = Math.min(t, town.get(k).tier());
            insulae.add(new Insula(blocks.get(i), t));
        }
        for (int k = 0; k < town.size(); k++)                            // a garden comes with its insula, it does not bring it along
            if (town.get(k).wish().site() == CityWish.Site.FILLER) town.set(k, town.get(k).withTier(Math.max(town.get(k).tier(), insulae.get(blockOf.get(k)).tier())));
        List<Lot> lots = new ArrayList<>();
        lots.addAll(town);

        // before the walls
        List<Rect> squares = new ArrayList<>(), roads = new ArrayList<>();
        for (WallPlan.Gate g : gates) squares.add(passage(g));
        for (Arch a : arches) squares.add(new Rect(a.x() - 3, a.z() - 3, a.x() + 3, a.z() + 3));
        for (Street s : streets) if (s.kind() == Street.Kind.OUTSIDE) roads.add(s.rect());
        Outskirts out = null;
        if (p.outside() && !roads.isEmpty()) {
            boolean[] taken = new boolean[w * d];
            for (Outline.Side s : sides) {                              // wall, towers and a free strip in front
                each(s.alongX() ? new Rect(s.lo() - 12, s.line() - 12, s.hi() + 12, s.line() + 12) : new Rect(s.line() - 12, s.lo() - 12, s.line() + 12, s.hi() + 12), w, d, i -> taken[i] = true);
            }
            for (int i = 0; i < w * d; i++) if (outline.in[i]) taken[i] = true;
            for (Rect r : roads) each(r, w, d, i -> taken[i] = false);
            out = new Outskirts(map, taken, roads, cx, cz);
            for (CityWish wish : wishes) if (wish.site().outside()) out.place(wish);
            lots.addAll(out.lots);
        }

        StreetNet net = new StreetNet(map, streets, squares);
        int roadSections = net.count;
        for (int k = town.size() - 1; k > 0; k--)                        // a garden whose street ends before it reaches it is left out
            if (town.get(k).wish().site() == CityWish.Site.FILLER && LevelSolver.section(map, net, town.get(k)) < 0) { town.remove(k); lots.remove(k); blockOf.remove(k); }
        if (out != null) for (var path : out.paths) net.path(path, 1, map.water);
        LevelSolver levels = new LevelSolver(map, net, lots, 0);
        for (int i = 0; i < lots.size(); i++) lots.set(i, lots.get(i).withLevel(levels.site[i]));

        int[] level = new int[w * d];
        byte[] use = new byte[w * d];
        Arrays.fill(level, Integer.MIN_VALUE);
        for (Lot l : lots) {
            each(l.rect().expand(BlockPacker.SETBACK), w, d, i -> { if (net.at[i] < 0 && use[i] != SITE && !map.water[i] && !map.fixed[i]) level[i] = l.level(); });
            each(l.rect(), w, d, i -> { level[i] = l.level(); use[i] = SITE; });
        }
        for (int i = 0; i < w * d; i++) if (net.at[i] >= 0) { level[i] = levels.street[net.at[i]]; use[i] = STREET; }
        WallPlan wall = WallPlan.NONE;
        if (p.wall()) {
            List<WallPlan.Gate> g2 = new ArrayList<>();
            for (WallPlan.Gate g : gates) g2.add(new WallPlan.Gate(g.x(), g.z(), g.side(), levels.street[net.at[g.z() * w + g.x()]]));
            wall = WallPlan.of(map, sides, g2);
            for (WallPlan.Curtain c : wall.curtains())
                each(c.alongX() ? new Rect(c.from(), c.line() - 2, c.to(), c.line() + 2) : new Rect(c.line() - 2, c.from(), c.line() + 2, c.to()), w, d, i -> { if (!map.fixed[i]) { level[i] = c.level(); use[i] = WALL; } });
            for (WallPlan.Tower t : wall.towers())
                each(new Rect(t.x() - 6, t.z() - 6, t.x() + 6, t.z() + 6), w, d, i -> { if (!map.fixed[i]) { level[i] = t.level(); use[i] = WALL; } });
            for (WallPlan.Gate g : wall.gates()) each(house(g), w, d, i -> { if (net.at[i] < 0 && !map.fixed[i]) { level[i] = g.level(); use[i] = WALL; } });
        }
        byte[] tier = new byte[net.count];
        Arrays.fill(tier, WITH_WALL);
        for (int s = 0; s < net.count; s++) if (net.kind.get(s) == Street.Kind.MAIN || net.kind.get(s) == Street.Kind.OUTSIDE && s < roadSections) tier[s] = 0;
        for (Insula b : insulae) each(b.rect().expand(CityPlanner.SIDE), w, d, i -> { if (net.at[i] >= 0) tier[net.at[i]] = (byte) Math.min(tier[net.at[i]], b.tier()); });
        // side streets that only lead on to the wall lane
        for (int s = 0; s < net.count; s++) if (tier[s] == WITH_WALL && net.kind.get(s) == Street.Kind.SIDE) tier[s] = 5;
        if (out != null) for (int k = 0; k < out.paths.size(); k++) {
            byte t = (byte) out.lots.get(k).tier();
            for (int[] c : out.paths.get(k)) { int s = net.at[c[1] * w + c[0]]; if (s >= 0) tier[s] = (byte) Math.min(tier[s], t); }
        }
        // and the whole way there from the main streets, over the paths of others if need be
        int[] back = net.towards(Street.Kind.MAIN);
        for (Lot l : lots)
            for (int s = LevelSolver.section(map, net, l); s >= 0 && net.kind.get(s) != Street.Kind.MAIN; s = back[s]) {
                tier[s] = (byte) Math.min(tier[s], l.tier());
                if (net.kind.get(s) == Street.Kind.OUTSIDE)            // the bends of a path are ragged: its edges come along
                    for (int o : net.around(s)) if (net.kind.get(o) == Street.Kind.OUTSIDE) tier[o] = (byte) Math.min(tier[o], l.tier());
            }
        byte[] stage = new byte[w * d], kind = new byte[w * d];
        for (int i = 0; i < w * d; i++) {
            stage[i] = net.at[i] >= 0 ? tier[net.at[i]] : WITH_WALL;
            kind[i] = (byte) (net.at[i] < 0 ? -1 : net.kind.get(net.at[i]).ordinal());
        }
        for (int k = 0; k < lots.size(); k++) {
            Lot l = lots.get(k);                                     // a whole insula is levelled at once, reserved sites included
            byte t = (byte) (k < town.size() ? insulae.get(blockOf.get(k)).tier() : l.tier());
            each(l.rect().expand(BlockPacker.SETBACK), w, d, i -> { if (net.at[i] < 0 && use[i] != WALL && level[i] != FREE) stage[i] = (byte) Math.min(stage[i], t); });
        }
        CityPlan plan = new CityPlan(w, d, cx, cz, List.copyOf(lots), insulae, wall, level, use.clone(), stage, kind, outline.in);
        plan.target = Grading.grade(map, level, use);
        plan.graded = use;
        plan.net = net;
        plan.sectionLevel = levels.street;
        plan.promenades = promenades;
        plan.arches = arches.stream().map(a -> new Arch(a.id(), a.x(), a.z(), a.side(), level[a.z() * w + a.x()])).toList();
        return plan;
    }

    /** The level stretch of street in and right before a gate. */
    private static Rect passage(WallPlan.Gate g) {
        int dx = Lot.DX[g.side()], dz = Lot.DZ[g.side()], h = CityPlanner.MAIN / 2, a = -5, b = WallPlan.GATE_OUT;
        return new Rect(Math.min(g.x() + dx * a, g.x() + dx * b) - Math.abs(dz) * h, Math.min(g.z() + dz * a, g.z() + dz * b) - Math.abs(dx) * h,
                Math.max(g.x() + dx * a, g.x() + dx * b) + Math.abs(dz) * h, Math.max(g.z() + dz * a, g.z() + dz * b) + Math.abs(dx) * h);
    }

    /** Ground covered by a gatehouse. */
    static Rect house(WallPlan.Gate g) {
        int dx = Lot.DX[g.side()], dz = Lot.DZ[g.side()], h = WallPlan.GATE_HALF, a = -4, b = WallPlan.GATE_OUT - 2;
        return new Rect(Math.min(g.x() + dx * a, g.x() + dx * b) - Math.abs(dz) * h, Math.min(g.z() + dz * a, g.z() + dz * b) - Math.abs(dx) * h,
                Math.max(g.x() + dx * a, g.x() + dx * b) + Math.abs(dz) * h, Math.max(g.z() + dz * a, g.z() + dz * b) + Math.abs(dx) * h);
    }

    // ------------------------------------------------------------------ saving

    private static final int FORMAT = 4;

    public void write(java.io.DataOutput o) throws java.io.IOException {
        o.writeInt(FORMAT);
        o.writeBoolean(drained);
        for (int v : new int[]{w, d, cx, cz}) o.writeInt(v);
        o.writeInt(lots.size());
        for (Lot l : lots) {
            CityWish c = l.wish();
            o.writeUTF(c.id());
            for (int v : new int[]{c.site().ordinal(), c.sizeX(), c.sizeZ(), c.side(), c.door(), c.tier(), c.near(), l.side(), l.level(), l.tier()}) o.writeInt(v);
            rect(o, l.site());
        }
        o.writeInt(insulae.size());
        for (Insula i : insulae) { rect(o, i.rect()); o.writeInt(i.tier()); }
        o.writeInt(wall.towers().size());
        for (WallPlan.Tower t : wall.towers()) {
            for (int v : new int[]{t.x(), t.z(), t.side(), t.corner(), t.level()}) o.writeInt(v);
            o.writeBoolean(t.inner());
        }
        o.writeInt(wall.gates().size());
        for (WallPlan.Gate g : wall.gates()) for (int v : new int[]{g.x(), g.z(), g.side(), g.level()}) o.writeInt(v);
        o.writeInt(wall.curtains().size());
        for (WallPlan.Curtain c : wall.curtains()) {
            o.writeBoolean(c.alongX());
            for (int v : new int[]{c.line(), c.from(), c.to(), c.out(), c.level()}) o.writeInt(v);
        }
        for (int v : level) o.writeShort(v == FREE ? Short.MIN_VALUE : v);
        o.write(use);
        o.write(stage);
        o.write(streetKind);
        for (boolean b : inside) o.writeBoolean(b);
        o.writeInt(arches.size());
        for (Arch a : arches) { o.writeUTF(a.id()); for (int v : new int[]{a.x(), a.z(), a.side(), a.level()}) o.writeInt(v); }
        o.writeInt(promenades.size());
        for (Promenade q : promenades) { rect(o, q.rect()); o.writeBoolean(q.alongX()); o.writeInt(q.road()); }
    }

    public static CityPlan read(java.io.DataInput in) throws java.io.IOException {
        int format = in.readInt();
        if (format != FORMAT && format != 2 && format != 3) throw new java.io.IOException("unknown city plan format");
        boolean drained = in.readBoolean();
        int w = in.readInt(), d = in.readInt(), cx = in.readInt(), cz = in.readInt();
        List<Lot> lots = new ArrayList<>();
        for (int n = in.readInt(); n > 0; n--) {
            String id = in.readUTF();
            int[] v = ints(in, 10), r = ints(in, 4);
            CityWish c = new CityWish(id, CityWish.Site.values()[v[0]], v[1], v[2], v[3], v[4], v[5], v[6]);
            lots.add(Lot.restore(c, new Rect(r[0], r[1], r[2], r[3]), v[7], v[8], v[9]));
        }
        List<Insula> insulae = new ArrayList<>();
        for (int n = in.readInt(); n > 0; n--) { int[] v = ints(in, 5); insulae.add(new Insula(new Rect(v[0], v[1], v[2], v[3]), v[4])); }
        List<WallPlan.Tower> towers = new ArrayList<>();
        for (int n = in.readInt(); n > 0; n--) { int[] v = ints(in, 5); towers.add(new WallPlan.Tower(v[0], v[1], v[2], v[3], in.readBoolean(), v[4])); }
        List<WallPlan.Gate> gates = new ArrayList<>();
        for (int n = in.readInt(); n > 0; n--) { int[] v = ints(in, 4); gates.add(new WallPlan.Gate(v[0], v[1], v[2], v[3])); }
        List<WallPlan.Curtain> curtains = new ArrayList<>();
        for (int n = in.readInt(); n > 0; n--) { boolean along = in.readBoolean(); int[] v = ints(in, 5); curtains.add(new WallPlan.Curtain(along, v[0], v[1], v[2], v[3], v[4])); }
        int[] level = new int[w * d];
        for (int i = 0; i < level.length; i++) { short v = in.readShort(); level[i] = v == Short.MIN_VALUE ? FREE : v; }
        byte[] use = new byte[w * d], stage = new byte[w * d], kind = new byte[w * d];
        in.readFully(use);
        in.readFully(stage);
        in.readFully(kind);
        boolean[] inside = new boolean[w * d];
        for (int i = 0; i < inside.length; i++) inside[i] = in.readBoolean();
        CityPlan p = new CityPlan(w, d, cx, cz, List.copyOf(lots), insulae, new WallPlan(towers, gates, curtains), level, use, stage, kind, inside);
        p.drained = drained;
        if (format >= 3) {
            List<Arch> arches = new ArrayList<>();
            for (int n = in.readInt(); n > 0; n--) { String id = in.readUTF(); int[] v = ints(in, 4); arches.add(new Arch(id, v[0], v[1], v[2], v[3])); }
            p.arches = arches;
        }
        if (format >= 4) {
            List<Promenade> l = new ArrayList<>();
            for (int n = in.readInt(); n > 0; n--) { int[] r = ints(in, 4); l.add(new Promenade(new Rect(r[0], r[1], r[2], r[3]), in.readBoolean(), in.readInt())); }
            p.promenades = l;
        }
        return p;
    }

    private static int[] ints(java.io.DataInput in, int n) throws java.io.IOException {
        int[] v = new int[n];
        for (int i = 0; i < n; i++) v[i] = in.readInt();
        return v;
    }

    private static void rect(java.io.DataOutput o, Rect r) throws java.io.IOException {
        for (int v : new int[]{r.minX(), r.minZ(), r.maxX(), r.maxZ()}) o.writeInt(v);
    }
}
