package io.github.iixtapout.rebuildrome.wild;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The small places of a world, and which parts of it have been looked at (stored with the overworld). */
public final class WildState extends SavedData {
    private static final String NAME = "rebuildrome_wild";

    public record Place(String type, BlockPos at) {}

    private final List<Place> places = new ArrayList<>();
    private final Set<Long> cells = new HashSet<>();

    public static WildState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(WildState::new, WildState::load, null), NAME);
    }

    public List<Place> places() { return places; }
    void add(Place p) { places.add(p); setDirty(); }
    boolean processed(long cell) { return cells.contains(cell); }
    void mark(long cell) { if (cells.add(cell)) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Place p : places) {
            CompoundTag t = new CompoundTag();
            t.putString("type", p.type);
            t.putLong("at", p.at.asLong());
            l.add(t);
        }
        tag.put("places", l);
        tag.put("cells", new LongArrayTag(cells.stream().mapToLong(Long::longValue).toArray()));
        return tag;
    }

    private static WildState load(CompoundTag tag, HolderLookup.Provider registries) {
        WildState s = new WildState();
        for (Tag e : tag.getList("places", Tag.TAG_COMPOUND)) s.places.add(new Place(((CompoundTag) e).getString("type"), BlockPos.of(((CompoundTag) e).getLong("at"))));
        for (long c : tag.getLongArray("cells")) s.cells.add(c);
        return s;
    }
}
