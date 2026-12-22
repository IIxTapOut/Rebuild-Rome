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
import java.util.Set;

/** Roman town houses of the player colonies: what stands, and what the builders are working on. */
public final class HouseState extends SavedData {
    private static final String NAME = "rebuildrome_houses";

    /** A house at the position of its build order. {@code level} = level that stands (0 = none yet), {@code ordered} = level being built (0 = none). */
    public record Entry(BlockPos pos, String kind, int level, int ordered, String pack, int orientation) {
        Entry with(int level, int ordered) { return new Entry(pos, kind, level, ordered, pack, orientation); }
    }

    private final Map<Integer, Map<BlockPos, Entry>> houses = new HashMap<>();
    private final Map<BlockPos, Baseline> baselines = new HashMap<>();
    private long lastVerifyDay = -1;

    public static HouseState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HouseState::new, HouseState::load, null), NAME);
    }

    public List<Entry> of(int colony) { return List.copyOf(houses.getOrDefault(colony, Map.of()).values()); }

    public Entry at(int colony, BlockPos pos) { return houses.getOrDefault(colony, Map.of()).get(pos); }

    public Set<Integer> colonies() { return Set.copyOf(houses.keySet()); }

    public void put(int colony, Entry e) {
        if (!e.equals(houses.computeIfAbsent(colony, k -> new HashMap<>()).put(e.pos(), e))) setDirty();
    }

    public Baseline baseline(BlockPos pos) { return baselines.get(pos); }

    /** {@code null} forgets the value, e.g. when the house was rebuilt to another level. */
    public void setBaseline(BlockPos pos, Baseline b) {
        if (!java.util.Objects.equals(b, b == null ? baselines.remove(pos) : baselines.put(pos, b))) setDirty();
    }

    public void remove(int colony, BlockPos pos) {
        baselines.remove(pos);
        if (houses.getOrDefault(colony, new HashMap<>()).remove(pos) != null) setDirty();
    }

    public void forgetColony(int colony) { if (houses.remove(colony) != null) setDirty(); }

    public long lastVerifyDay() { return lastVerifyDay; }

    public void setLastVerifyDay(long day) { lastVerifyDay = day; setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        houses.forEach((colony, m) -> m.values().forEach(e -> {
            CompoundTag t = new CompoundTag();
            t.putInt("colony", colony);
            t.putLong("pos", e.pos().asLong());
            t.putString("kind", e.kind());
            t.putInt("level", e.level());
            t.putInt("ordered", e.ordered());
            t.putString("pack", e.pack());
            t.putInt("orientation", e.orientation());
            if (baselines.containsKey(e.pos())) baselines.get(e.pos()).save(t);
            l.add(t);
        }));
        tag.put("houses", l);
        tag.putLong("lastVerifyDay", lastVerifyDay);
        return tag;
    }

    private static HouseState load(CompoundTag tag, HolderLookup.Provider registries) {
        HouseState s = new HouseState();
        for (Tag x : tag.getList("houses", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            BlockPos pos = BlockPos.of(t.getLong("pos"));
            Baseline b = Baseline.load(t);
            if (b != null) s.baselines.put(pos, b);
            s.houses.computeIfAbsent(t.getInt("colony"), k -> new HashMap<>()).put(pos,
                    new Entry(pos, t.getString("kind"), t.getInt("level"), t.getInt("ordered"), t.getString("pack"), t.getInt("orientation")));
        }
        s.lastVerifyDay = tag.getLong("lastVerifyDay");
        return s;
    }
}
