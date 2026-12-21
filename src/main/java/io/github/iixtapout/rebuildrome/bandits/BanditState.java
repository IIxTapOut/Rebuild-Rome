package io.github.iixtapout.rebuildrome.bandits;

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
import java.util.UUID;

/** Bandit camps of the world (stored with the overworld). */
public final class BanditState extends SavedData {
    private static final String NAME = "rebuildrome_bandits";

    public static final class Camp {
        public final UUID id;
        public final BlockPos center;
        public boolean discovered, cleared;
        public final long foundedDay;

        public Camp(UUID id, BlockPos center, long foundedDay) {
            this.id = id;
            this.center = center;
            this.foundedDay = foundedDay;
        }
    }

    private final List<Camp> camps = new ArrayList<>();
    private final Set<Long> processedCells = new HashSet<>();

    public static BanditState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(BanditState::new, BanditState::load, null), NAME);
    }

    public List<Camp> camps() { return camps; }

    public void add(Camp c) { camps.add(c); setDirty(); }

    public void remove(UUID id) { if (camps.removeIf(c -> c.id.equals(id))) setDirty(); }

    public boolean isCellProcessed(long key) { return processedCells.contains(key); }

    public void markCellProcessed(long key) { if (processedCells.add(key)) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Camp c : camps) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putLong("center", c.center.asLong());
            t.putBoolean("discovered", c.discovered);
            t.putBoolean("cleared", c.cleared);
            t.putLong("day", c.foundedDay);
            l.add(t);
        }
        tag.put("camps", l);
        tag.put("cells", new LongArrayTag(processedCells.stream().mapToLong(Long::longValue).toArray()));
        return tag;
    }

    private static BanditState load(CompoundTag tag, HolderLookup.Provider registries) {
        BanditState s = new BanditState();
        for (Tag e : tag.getList("camps", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Camp c = new Camp(t.getUUID("id"), BlockPos.of(t.getLong("center")), t.getLong("day"));
            c.discovered = t.getBoolean("discovered");
            c.cleared = t.getBoolean("cleared");
            s.camps.add(c);
        }
        for (long k : tag.getLongArray("cells")) s.processedCells.add(k);
        return s;
    }
}
