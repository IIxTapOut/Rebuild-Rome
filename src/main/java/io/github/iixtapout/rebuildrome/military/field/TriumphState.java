package io.github.iixtapout.rebuildrome.military.field;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Victories that still await their triumph, per player. */
public final class TriumphState extends SavedData {
    private static final String NAME = "rebuildrome_triumphs";
    private final Map<UUID, List<String>> pending = new HashMap<>();
    private final Map<UUID, Integer> held = new HashMap<>();
    /** Victories Rome itself still has to celebrate (rome/life/TriumphShow). */
    private final Map<UUID, List<String>> rome = new HashMap<>();

    public static TriumphState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(TriumphState::new, TriumphState::load, null), NAME);
    }

    public List<String> pending(UUID p) { return pending.getOrDefault(p, List.of()); }
    public void earn(UUID p, String victory) { pending.computeIfAbsent(p, k -> new ArrayList<>()).add(victory); setDirty(); }
    public List<String> take(UUID p) { var l = pending.remove(p); held.merge(p, 1, Integer::sum); setDirty(); return l == null ? List.of() : l; }
    public List<String> owed(UUID p) { return rome.getOrDefault(p, List.of()); }
    public void owe(UUID p, String victory) { rome.computeIfAbsent(p, k -> new ArrayList<>()).add(victory); setDirty(); }
    public List<String> celebrate(UUID p) { var l = rome.remove(p); setDirty(); return l == null ? List.of() : l; }
    public int held(UUID p) { return held.getOrDefault(p, 0); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag p = new CompoundTag();
        pending.forEach((k, v) -> { ListTag l = new ListTag(); v.forEach(s -> l.add(StringTag.valueOf(s))); p.put(k.toString(), l); });
        tag.put("pending", p);
        CompoundTag r = new CompoundTag();
        rome.forEach((k, v) -> { ListTag l = new ListTag(); v.forEach(s -> l.add(StringTag.valueOf(s))); r.put(k.toString(), l); });
        tag.put("rome", r);
        CompoundTag h = new CompoundTag();
        held.forEach((k, v) -> h.putInt(k.toString(), v));
        tag.put("held", h);
        return tag;
    }

    private static TriumphState load(CompoundTag tag, HolderLookup.Provider registries) {
        TriumphState s = new TriumphState();
        CompoundTag p = tag.getCompound("pending");
        for (String k : p.getAllKeys()) {
            List<String> l = new ArrayList<>();
            for (Tag e : p.getList(k, Tag.TAG_STRING)) l.add(e.getAsString());
            s.pending.put(UUID.fromString(k), l);
        }
        CompoundTag r = tag.getCompound("rome");
        for (String k : r.getAllKeys()) {
            List<String> l = new ArrayList<>();
            for (Tag e : r.getList(k, Tag.TAG_STRING)) l.add(e.getAsString());
            s.rome.put(UUID.fromString(k), l);
        }
        CompoundTag h = tag.getCompound("held");
        for (String k : h.getAllKeys()) s.held.put(UUID.fromString(k), h.getInt(k));
        return s;
    }
}
