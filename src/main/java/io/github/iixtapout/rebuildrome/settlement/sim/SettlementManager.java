package io.github.iixtapout.rebuildrome.settlement.sim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** All settlements of a dimension + which world-generation cells were already examined. */
public final class SettlementManager extends SavedData {
    private static final String NAME = "rebuildrome_settlements";

    private final Map<UUID, SettlementState> settlements = new LinkedHashMap<>();
    private final Set<Long> processedCells = new HashSet<>();

    public static SettlementManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SettlementManager::new, SettlementManager::load, null), NAME);
    }

    public void add(SettlementState state) {
        settlements.put(state.id(), state);
        setDirty();
    }

    /** While somebody builds, there is always something new to write down. */
    @Override
    public boolean isDirty() {
        return super.isDirty() || settlements.values().stream().anyMatch(s -> s.works() != null && s.works().running);
    }

    /** For tests that must not leave a village behind. */
    public void remove(UUID id) {
        settlements.remove(id);
        setDirty();
    }

    public Collection<SettlementState> all() { return settlements.values(); }

    public Optional<SettlementState> get(UUID id) { return Optional.ofNullable(settlements.get(id)); }

    public Optional<SettlementState> nearest(BlockPos pos, double maxDist) {
        SettlementState best = null;
        double bestD = maxDist * maxDist;
        for (SettlementState s : settlements.values()) {
            double d = s.center().distSqr(pos);
            if (d <= bestD) { bestD = d; best = s; }
        }
        return Optional.ofNullable(best);
    }

    public boolean nameInUse(String name) {
        return settlements.values().stream().anyMatch(s -> s.name().equals(name));
    }

    public boolean isCellProcessed(long cell) { return processedCells.contains(cell); }

    public void markCellProcessed(long cell) {
        if (processedCells.add(cell)) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (SettlementState s : settlements.values()) list.add(s.save());
        tag.put("settlements", list);
        tag.putLongArray("cells", processedCells.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }

    public static SettlementManager load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementManager m = new SettlementManager();
        ListTag list = tag.getList("settlements", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            SettlementState s = SettlementState.load(list.getCompound(i));
            m.settlements.put(s.id(), s);
        }
        for (long c : tag.getLongArray("cells")) m.processedCells.add(c);
        return m;
    }
}
