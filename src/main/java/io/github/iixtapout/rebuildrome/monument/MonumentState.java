package io.github.iixtapout.rebuildrome.monument;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Per level: Roma build orders seen in player colonies and the prestige buildings that were finished. */
public final class MonumentState extends SavedData {
    private static final String NAME = "rebuildrome_monuments";

    /** A Roma blueprint at a place in a colony (pending order or finished building). */
    public record Site(String path, BlockPos pos) {}

    private final Map<Integer, List<Site>> pending = new HashMap<>();
    private final Map<Integer, List<Site>> built = new HashMap<>();
    private final Map<Integer, List<Site>> walls = new HashMap<>();
    private final Map<Site, Baseline> baselines = new HashMap<>();
    private long lastVerifyDay = -1, lastMintDay = -1;

    public static MonumentState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(MonumentState::new, MonumentState::load, null), NAME);
    }

    public List<Site> pending(int colony) { return List.copyOf(pending.getOrDefault(colony, List.of())); }

    public List<Site> built(int colony) { return List.copyOf(built.getOrDefault(colony, List.of())); }

    public java.util.Set<Integer> colonies() {
        var s = new java.util.HashSet<>(pending.keySet());
        s.addAll(built.keySet());
        return s;
    }

    public void addPending(int colony, Site s) {
        var l = pending.computeIfAbsent(colony, k -> new ArrayList<>());
        if (!l.contains(s)) { l.add(s); setDirty(); }
    }

    public void removePending(int colony, Site s) {
        var l = pending.get(colony);
        if (l != null && l.remove(s)) setDirty();
    }

    public boolean addBuilt(int colony, Site s) {
        var l = built.computeIfAbsent(colony, k -> new ArrayList<>());
        if (l.contains(s)) return false;
        l.add(s);
        setDirty();
        return true;
    }

    /** Finished pieces of the city wall (they give no bonus of their own, but show where the city ends). */
    public List<Site> walls(int colony) { return List.copyOf(walls.getOrDefault(colony, List.of())); }

    public void addWall(int colony, Site s) {
        var l = walls.computeIfAbsent(colony, k -> new ArrayList<>());
        if (!l.contains(s)) { l.add(s); setDirty(); }
    }

    public Baseline baseline(Site s) { return baselines.get(s); }

    public void setBaseline(Site s, Baseline b) {
        if (!b.equals(baselines.put(s, b))) setDirty();
    }

    public void removeBuilt(int colony, Site s) {
        baselines.remove(s);
        var l = built.get(colony);
        if (l != null && l.remove(s)) setDirty();
    }

    public void forgetColony(int colony) {
        if (pending.remove(colony) != null | built.remove(colony) != null | walls.remove(colony) != null) setDirty();
    }

    public long lastVerifyDay() { return lastVerifyDay; }

    public void setLastVerifyDay(long d) { lastVerifyDay = d; setDirty(); }

    public long lastMintDay() { return lastMintDay; }

    public void setLastMintDay(long d) { lastMintDay = d; setDirty(); }

    private ListTag write(List<Site> sites) {
        ListTag l = new ListTag();
        for (Site s : sites) {
            CompoundTag t = new CompoundTag();
            t.putString("path", s.path());
            t.putLong("pos", s.pos().asLong());
            if (baselines.containsKey(s)) baselines.get(s).save(t);
            l.add(t);
        }
        return l;
    }

    private List<Site> read(ListTag l) {
        List<Site> out = new ArrayList<>();
        for (Tag e : l) {
            CompoundTag t = (CompoundTag) e;
            Site s = new Site(t.getString("path"), BlockPos.of(t.getLong("pos")));
            out.add(s);
            Baseline b = Baseline.load(t);
            if (b != null) baselines.put(s, b);
        }
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag p = new CompoundTag(), b = new CompoundTag(), w = new CompoundTag();
        walls.forEach((c, l) -> w.put(Integer.toString(c), write(l)));
        tag.put("walls", w);
        pending.forEach((c, l) -> p.put(Integer.toString(c), write(l)));
        built.forEach((c, l) -> b.put(Integer.toString(c), write(l)));
        tag.put("pending", p);
        tag.put("built", b);
        tag.putLong("lastVerifyDay", lastVerifyDay);
        tag.putLong("lastMintDay", lastMintDay);
        return tag;
    }

    private static MonumentState load(CompoundTag tag, HolderLookup.Provider registries) {
        MonumentState s = new MonumentState();
        CompoundTag p = tag.getCompound("pending"), b = tag.getCompound("built"), w = tag.getCompound("walls");
        for (String k : w.getAllKeys()) s.walls.put(Integer.parseInt(k), s.read(w.getList(k, Tag.TAG_COMPOUND)));
        for (String k : p.getAllKeys()) s.pending.put(Integer.parseInt(k), s.read(p.getList(k, Tag.TAG_COMPOUND)));
        for (String k : b.getAllKeys()) s.built.put(Integer.parseInt(k), s.read(b.getList(k, Tag.TAG_COMPOUND)));
        s.lastVerifyDay = tag.getLong("lastVerifyDay");
        s.lastMintDay = tag.contains("lastMintDay") ? tag.getLong("lastMintDay") : -1;
        return s;
    }
}
