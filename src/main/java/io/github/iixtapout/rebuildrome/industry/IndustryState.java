package io.github.iixtapout.rebuildrome.industry;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** The storehouse of every colony: how much of each good lies there, and until when production was counted. */
public final class IndustryState extends SavedData {
    private static final String NAME = "rebuildrome_industry";

    /** Nothing was counted yet. */
    public static final long NEVER = Long.MIN_VALUE;

    public static final class Store {
        public final Map<String, Double> goods = new HashMap<>();
        public long until = NEVER;
    }

    private final Map<Integer, Store> stores = new HashMap<>();

    public static IndustryState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(IndustryState::new, IndustryState::load, null), NAME);
    }

    public Store of(int colony) { return stores.computeIfAbsent(colony, k -> new Store()); }

    public void forget(int colony) { if (stores.remove(colony) != null) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        stores.forEach((id, s) -> {
            CompoundTag t = new CompoundTag(), g = new CompoundTag();
            s.goods.forEach(g::putDouble);
            t.put("goods", g);
            t.putLong("until", s.until);
            tag.put(Integer.toString(id), t);
        });
        return tag;
    }

    private static IndustryState load(CompoundTag tag, HolderLookup.Provider registries) {
        IndustryState st = new IndustryState();
        for (String k : tag.getAllKeys()) {
            Store s = st.of(Integer.parseInt(k));
            CompoundTag g = tag.getCompound(k).getCompound("goods");
            for (String i : g.getAllKeys()) s.goods.put(i, g.getDouble(i));
            s.until = tag.getCompound(k).getLong("until");
        }
        return st;
    }
}
