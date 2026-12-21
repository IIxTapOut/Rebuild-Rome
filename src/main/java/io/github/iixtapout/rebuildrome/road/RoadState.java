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
            s.roads.add(new Road(t.getUUID("id"), t.getString("a"), t.getString("b"), t.getString("style"), t.getBoolean("player"),
                    fine(t, "fx", "px"), fine(t, "fz", "pz"), t.getIntArray("ph"),
                    BitSet.valueOf(t.getLongArray("built")), t.getInt("progress"), t.getBoolean("announced"), t.getLong("planned")));
        }
        for (Tag e : tag.getList("linked", Tag.TAG_STRING)) s.linked.add(e.getAsString());
        for (Tag e : tag.getList("failed", Tag.TAG_STRING)) s.failed.add(e.getAsString());
        return s;
    }
}
