package io.github.iixtapout.rebuildrome.captive;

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
import java.util.UUID;

/** Captives of every colony (stored with the overworld). */
public final class CaptiveState extends SavedData {
    /** @param faction his people's faction; @param rest day from which he can fight in the arena again */
    public record Captive(UUID id, String name, String culture, String unit, String faction, int ransom, double rest) {
        Captive resting(double until) { return new Captive(id, name, culture, unit, faction, ransom, until); }
    }

    private final Map<Integer, List<Captive>> held = new HashMap<>();

    public static CaptiveState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CaptiveState::new, CaptiveState::load, null), "rebuildrome_captives");
    }

    public List<Captive> of(int colony) { return held.getOrDefault(colony, List.of()); }

    Captive find(int colony, String id) { return of(colony).stream().filter(c -> c.id.toString().equals(id)).findFirst().orElse(null); }

    void add(int colony, Captive c) { held.computeIfAbsent(colony, k -> new ArrayList<>()).add(c); setDirty(); }

    void remove(int colony, Captive c) { if (held.containsKey(colony) && held.get(colony).removeIf(o -> o.id.equals(c.id))) setDirty(); }

    void replace(int colony, Captive c) {
        List<Captive> l = held.get(colony);
        if (l == null) return;
        l.replaceAll(o -> o.id.equals(c.id) ? c : o);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag all = new ListTag();
        held.forEach((colony, l) -> l.forEach(c -> {
            CompoundTag t = new CompoundTag();
            t.putInt("colony", colony);
            t.putUUID("id", c.id);
            t.putString("name", c.name);
            t.putString("culture", c.culture);
            t.putString("unit", c.unit);
            t.putString("faction", c.faction);
            t.putInt("ransom", c.ransom);
            t.putDouble("rest", c.rest);
            all.add(t);
        }));
        tag.put("captives", all);
        return tag;
    }

    private static CaptiveState load(CompoundTag tag, HolderLookup.Provider registries) {
        CaptiveState s = new CaptiveState();
        for (Tag e : tag.getList("captives", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            s.held.computeIfAbsent(t.getInt("colony"), k -> new ArrayList<>()).add(new Captive(t.getUUID("id"), t.getString("name"), t.getString("culture"), t.getString("unit"), t.getString("faction"), t.getInt("ransom"), t.getDouble("rest")));
        }
        return s;
    }
}
