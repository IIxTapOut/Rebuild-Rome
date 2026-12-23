package io.github.iixtapout.rebuildrome.tomb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Tombs of the world, legends already found, and what old maps have promised (stored with the overworld). */
public final class TombState extends SavedData {
    private static final String NAME = "rebuildrome_tombs";

    public static final class Tomb {
        public final UUID id;
        public final String type;
        /** Middle of the site on the ground, and the box of everything built. */
        public final BlockPos center, min, max;
        public final List<BlockPos> guards = new ArrayList<>();
        /** On the lid of the sarcophagus. */
        public BlockPos grave;
        public boolean discovered, entered, awake, cleared;

        Tomb(UUID id, String type, BlockPos center, BlockPos min, BlockPos max) {
            this.id = id;
            this.type = type;
            this.center = center;
            this.min = min;
            this.max = max;
        }

        public boolean contains(BlockPos p, int margin) {
            return p.getX() >= min.getX() - margin && p.getX() <= max.getX() + margin && p.getZ() >= min.getZ() - margin && p.getZ() <= max.getZ() + margin
                    && p.getY() >= min.getY() - margin && p.getY() <= max.getY() + margin;
        }
    }

    private final List<Tomb> tombs = new ArrayList<>();
    private final Set<Long> cells = new HashSet<>();
    /** World cells an old map points to: the tomb there will be built whatever the ground is like. */
    private final Map<Long, UUID> promised = new HashMap<>();
    private final Map<UUID, int[]> marks = new HashMap<>();
    private final Set<String> legends = new HashSet<>();

    public static TombState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(TombState::new, TombState::load, null), NAME);
    }

    public List<Tomb> tombs() { return tombs; }

    void add(Tomb t) { tombs.add(t); setDirty(); }

    void remove(Tomb t) { tombs.remove(t); setDirty(); }

    boolean processed(long cell) { return cells.contains(cell); }

    void mark(long cell) { if (cells.add(cell)) setDirty(); }

    Map<Long, UUID> promised() { return promised; }

    /** Places marked on maps whose tomb has not been seen yet: id → {x, z}. */
    public Map<UUID, int[]> marks() { return marks; }

    public Set<String> legends() { return legends; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Tomb o : tombs) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", o.id);
            t.putString("type", o.type);
            t.putLong("center", o.center.asLong());
            t.putLong("min", o.min.asLong());
            t.putLong("max", o.max.asLong());
            t.put("guards", new LongArrayTag(o.guards.stream().mapToLong(BlockPos::asLong).toArray()));
            if (o.grave != null) t.putLong("grave", o.grave.asLong());
            t.putByte("seen", (byte) ((o.discovered ? 1 : 0) | (o.entered ? 2 : 0) | (o.awake ? 4 : 0) | (o.cleared ? 8 : 0)));
            l.add(t);
        }
        tag.put("tombs", l);
        tag.put("cells", new LongArrayTag(cells.stream().mapToLong(Long::longValue).toArray()));
        ListTag maps = new ListTag();
        promised.forEach((cell, id) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("cell", cell);
            t.putUUID("id", id);
            maps.add(t);
        });
        tag.put("promised", maps);
        ListTag m = new ListTag();
        marks.forEach((id, at) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putIntArray("at", at);
            m.add(t);
        });
        tag.put("marks", m);
        ListTag found = new ListTag();
        legends.forEach(s -> found.add(StringTag.valueOf(s)));
        tag.put("legends", found);
        return tag;
    }

    private static TombState load(CompoundTag tag, HolderLookup.Provider registries) {
        TombState s = new TombState();
        for (Tag e : tag.getList("tombs", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Tomb o = new Tomb(t.getUUID("id"), t.getString("type"), BlockPos.of(t.getLong("center")), BlockPos.of(t.getLong("min")), BlockPos.of(t.getLong("max")));
            for (long g : t.getLongArray("guards")) o.guards.add(BlockPos.of(g));
            if (t.contains("grave")) o.grave = BlockPos.of(t.getLong("grave"));
            int seen = t.getByte("seen");
            o.discovered = (seen & 1) != 0;
            o.entered = (seen & 2) != 0;
            o.awake = (seen & 4) != 0;
            o.cleared = (seen & 8) != 0;
            s.tombs.add(o);
        }
        for (long c : tag.getLongArray("cells")) s.cells.add(c);
        for (Tag e : tag.getList("promised", Tag.TAG_COMPOUND)) s.promised.put(((CompoundTag) e).getLong("cell"), ((CompoundTag) e).getUUID("id"));
        for (Tag e : tag.getList("marks", Tag.TAG_COMPOUND)) s.marks.put(((CompoundTag) e).getUUID("id"), ((CompoundTag) e).getIntArray("at"));
        for (Tag e : tag.getList("legends", Tag.TAG_STRING)) s.legends.add(e.getAsString());
        return s;
    }
}
