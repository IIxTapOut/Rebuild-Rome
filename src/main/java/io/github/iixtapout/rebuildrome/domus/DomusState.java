package io.github.iixtapout.rebuildrome.domus;

import io.github.iixtapout.rebuildrome.domus.DomusRules.Piece;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Slot;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** The house on the Palatine: whose it is and what stands of it. There is one piece of ground in Rome, so there is one house in a world. */
public final class DomusState extends SavedData {
    private static final String NAME = "rebuildrome_domus";

    public UUID owner;
    public String ownerName = "";
    public final Map<Slot, Piece> stands = new EnumMap<>(Slot.class);
    public final Map<Slot, Integer> levels = new EnumMap<>(Slot.class);
    /** Parts that are being built; {@code raising} = by this session. What is only in the first was broken off when the world was left. */
    public final java.util.Set<Slot> unfinished = java.util.EnumSet.noneOf(Slot.class), raising = java.util.EnumSet.noneOf(Slot.class);
    /** Day somebody last slept well there. */
    public long slept = -1;

    public static DomusState get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(DomusState::new, DomusState::load, null), NAME);
    }

    /** Level of a piece, 0 = there is none. */
    public int level(Piece p) {
        for (var e : stands.entrySet()) if (e.getValue() == p) return levels.getOrDefault(e.getKey(), 1);
        return 0;
    }

    public void put(Slot s, Piece p, int level) {
        if (p == null) { stands.remove(s); levels.remove(s); }
        else { stands.put(s, p); levels.put(s, level); }
        setDirty();
    }

    public void clear() {
        owner = null;
        ownerName = "";
        stands.clear();
        levels.clear();
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("name", ownerName);
        CompoundTag s = new CompoundTag();
        stands.forEach((k, v) -> s.putString(k.name(), v.name() + ":" + levels.getOrDefault(k, 1)));
        tag.put("stands", s);
        tag.putLong("slept", slept);
        tag.putString("unfinished", String.join(",", unfinished.stream().map(Enum::name).toList()));
        return tag;
    }

    public static DomusState load(CompoundTag tag, HolderLookup.Provider registries) {
        DomusState st = new DomusState();
        if (tag.hasUUID("owner")) st.owner = tag.getUUID("owner");
        st.ownerName = tag.getString("name");
        CompoundTag s = tag.getCompound("stands");
        for (String k : s.getAllKeys()) {
            String[] v = s.getString(k).split(":");
            st.stands.put(Slot.valueOf(k), Piece.valueOf(v[0]));
            st.levels.put(Slot.valueOf(k), Integer.parseInt(v[1]));
        }
        for (String k : tag.getString("unfinished").split(",")) if (!k.isEmpty()) st.unfinished.add(Slot.valueOf(k));
        st.slept = tag.contains("slept") ? tag.getLong("slept") : -1;
        return st;
    }
}
