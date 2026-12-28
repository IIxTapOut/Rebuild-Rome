package io.github.iixtapout.rebuildrome.road;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The road network (stored with the overworld). */
public final class RoadState extends SavedData {
    private static final String NAME = "rebuildrome_roads";

    /** Node keys: {@code s:<settlement uuid>} or {@code c:<colony id>}. */
    public static String settlementNode(UUID id) { return "s:" + id; }
    public static String colonyNode(int id) { return "c:" + id; }
    /** A capital that is not built yet: its place is known from the beginning. */
    public static String capitalNode(String culture) { return "k:" + culture; }
    /** A place on another road where this one branches off. */
    public static String junction(UUID road, int x, int z) { return "j:" + road + ":" + x + ":" + z; }

    public static final class Road {
        /** Points per stretch that is laid at once (with the real terrain once its chunks are loaded). */
        public static final int SEG = 32;

        public final UUID id;
        public final String a, b, style;
        /** Built by/for the player: laid over time ({@link #progress}); AI roads exist from the start. */
        public final boolean player;
        /** Centre line, one point per block, in eighths of a block (smooth curves and diagonals). */
        public final int[] fx, fz;
        /** The block each point lies in (derived from {@link #fx}/{@link #fz}). */
        public final int[] px, pz;
        /** Surface height in half blocks per point once its stretch is laid ({@link Integer#MIN_VALUE} before). */
        public final int[] ph;
        /** Stretches already laid. */
        public final BitSet built;
        /** Its bridges in order of the points; measured once their land is there. */
        public List<BridgeRules.Span> spans = List.of();
        public int progress;
        public boolean announced;
        public long planned;

        public Road(UUID id, String a, String b, String style, boolean player, int[] fx, int[] fz, int[] ph,
                    BitSet built, int progress, boolean announced, long planned) {
            this.id = id; this.a = a; this.b = b; this.style = style; this.player = player;
            this.fx = fx; this.fz = fz; this.ph = ph; this.built = built;
            this.px = new int[fx.length];
            this.pz = new int[fz.length];
            for (int k = 0; k < fx.length; k++) { px[k] = Math.floorDiv(fx[k], 8); pz[k] = Math.floorDiv(fz[k], 8); }
            this.progress = progress; this.announced = announced; this.planned = planned;
        }

        public int points() { return px.length; }
        public double x(int k) { return fx[k] / 8.0; }
        public double z(int k) { return fz[k] / 8.0; }
        public int segments() { return (px.length + SEG - 1) / SEG; }
        /** Debug: pretend the builders started long ago. */
        public void finishNow(long now) { planned = now - (long) points() * 24000 / RoadRules.BUILD_PER_DAY - 24000; }

        public boolean connects(String x, String y) { return (a.equals(x) && b.equals(y)) || (a.equals(y) && b.equals(x)); }
        public boolean touches(String x) { return a.equals(x) || b.equals(x); }
        public boolean complete() { return built.cardinality() >= segments(); }
    }

    private final List<Road> roads = new ArrayList<>();
    /** Nodes whose network links were already planned once (settlements on founding). */
    private final Set<String> linked = new HashSet<>();
    /** Pairs that could not be connected (no route): never retried. */
    private final Set<String> failed = new HashSet<>();

    public static RoadState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RoadState::new, RoadState::load, null), NAME);
    }

    public List<Road> roads() { return roads; }
    public void add(Road r) { roads.add(r); setDirty(); }
    /** An end of the net has a new name (a capital has been built). */
    public void rename(String was, String now) {
        for (int k = 0; k < roads.size(); k++) {
            Road r = roads.get(k);
            if (r.touches(was)) {
                Road n = new Road(r.id, r.a.equals(was) ? now : r.a, r.b.equals(was) ? now : r.b, r.style, r.player, r.fx, r.fz, r.ph, r.built, r.progress, r.announced, r.planned);
                n.spans = r.spans;
                roads.set(k, n);
            }
        }
        for (String f : List.copyOf(failed)) if (f.contains(was)) failed.remove(f);          // now there are gates to start from: worth another try
        setDirty();
    }

    public boolean linked(String node) { return linked.contains(node); }
    public void markLinked(String node) { if (linked.add(node)) setDirty(); }
    public boolean failed(String a, String b) { return failed.contains(pair(a, b)); }
    public void markFailed(String a, String b) { if (failed.add(pair(a, b))) setDirty(); }

    public java.util.Optional<Road> between(String a, String b) {
        return roads.stream().filter(r -> r.connects(a, b)).findFirst();
    }

    private static String pair(String a, String b) { return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Road r : roads) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", r.id);
            t.putString("a", r.a);
            t.putString("b", r.b);
            t.putString("style", r.style);
            t.putBoolean("player", r.player);
            t.putIntArray("fx", r.fx);
            t.putIntArray("fz", r.fz);
            t.putIntArray("ph", r.ph);
            t.putLongArray("built", r.built.toLongArray());
            t.putIntArray("spans", r.spans.stream().flatMapToInt(s -> java.util.stream.IntStream.of(s.k0(), s.k1(), s.water(), (s.measured() ? 1 : 0) | s.lift() << 1 | (int) (2 * s.mid()) << 5)).toArray());
            t.putInt("progress", r.progress);
            t.putBoolean("announced", r.announced);
            t.putLong("planned", r.planned);
            l.add(t);
        }
        tag.put("roads", l);
        ListTag ln = new ListTag();
        linked.forEach(s -> ln.add(net.minecraft.nbt.StringTag.valueOf(s)));
        tag.put("linked", ln);
        ListTag lf = new ListTag();
        failed.forEach(s -> lf.add(net.minecraft.nbt.StringTag.valueOf(s)));
        tag.put("failed", lf);
        return tag;
    }

    /** Fine centre line; saves from before 21.12. evening stored whole blocks. */
    private static int[] fine(CompoundTag t, String key, String old) {
        if (t.contains(key)) return t.getIntArray(key);
        int[] a = t.getIntArray(old).clone();
        for (int k = 0; k < a.length; k++) a[k] = a[k] * 8 + 4;
        return a;
    }

    private static RoadState load(CompoundTag tag, HolderLookup.Provider registries) {
        RoadState s = new RoadState();
        for (Tag e : tag.getList("roads", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Road r = new Road(t.getUUID("id"), t.getString("a"), t.getString("b"), t.getString("style"), t.getBoolean("player"),
                    fine(t, "fx", "px"), fine(t, "fz", "pz"), t.getIntArray("ph"),
                    BitSet.valueOf(t.getLongArray("built")), t.getInt("progress"), t.getBoolean("announced"), t.getLong("planned"));
            int[] over = t.getIntArray("spans");
            List<BridgeRules.Span> spans = new ArrayList<>();
            for (int k = 0; k + 3 < over.length; k += 4) spans.add(new BridgeRules.Span(over[k], over[k + 1], over[k + 2], (over[k + 3] & 1) == 1, over[k + 3] >> 1 & 15, over[k + 3] >> 5 > 0 ? (over[k + 3] >> 5) / 2.0 : (over[k + 1] - over[k] + 1) / 2.0));
            r.spans = spans;
            s.roads.add(r);
        }
        for (Tag e : tag.getList("linked", Tag.TAG_STRING)) s.linked.add(e.getAsString());
        for (Tag e : tag.getList("failed", Tag.TAG_STRING)) s.failed.add(e.getAsString());
        return s;
    }
}
