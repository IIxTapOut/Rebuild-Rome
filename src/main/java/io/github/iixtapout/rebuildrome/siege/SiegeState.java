package io.github.iixtapout.rebuildrome.siege;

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

/** Gates that have seen an enemy, and the ladders that lean against walls. */
public final class SiegeState extends SavedData {
    private static final String NAME = "rebuildrome_siege";

    private final List<TownGate> gates = new ArrayList<>();
    private final Map<BlockPos, TownGate> cells = new HashMap<>();
    /** Not saved: a ladder is gone with the next start, its blocks crumble by themselves. */
    final List<Scaling.Ladder> ladders = new ArrayList<>();
    /** Not saved: who has been told that the gates of a place are shut, and until when it is quiet about it. */
    final Map<String, Long> told = new HashMap<>();
    /** Not saved: when an army before a gate last built a ram, or set up ladders. */
    final Map<BlockPos, Long> works = new HashMap<>();

    public static SiegeState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SiegeState::new, SiegeState::load, null), NAME);
    }

    public List<TownGate> gates() { return gates; }

    public TownGate at(BlockPos cell) { return cells.get(cell); }

    /** The gate of a place whose foot is right here. */
    TownGate near(BlockPos p) {
        for (TownGate g : gates) if (Math.abs(g.foot.getX() - p.getX()) <= 4 && Math.abs(g.foot.getZ() - p.getZ()) <= 4) return g;
        return null;
    }

    void add(TownGate g) {
        gates.add(g);
        g.cells.forEach(c -> cells.put(c, g));
        setDirty();
    }

    public void remove(TownGate g) {
        gates.remove(g);
        g.cells.forEach(cells::remove);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        gates.forEach(g -> l.add(g.save()));
        tag.put("gates", l);
        return tag;
    }

    static SiegeState load(CompoundTag tag, HolderLookup.Provider registries) {
        SiegeState s = new SiegeState();
        for (Tag t : tag.getList("gates", Tag.TAG_COMPOUND)) s.add(TownGate.load((CompoundTag) t));
        s.setDirty(false);
        return s;
    }
}
