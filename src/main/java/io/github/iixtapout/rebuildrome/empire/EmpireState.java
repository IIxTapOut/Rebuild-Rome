package io.github.iixtapout.rebuildrome.empire;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Per player colony (per level): reached city tier and the soldiers recruited there. */
public final class EmpireState extends SavedData {
    private static final String NAME = "rebuildrome_empire";

    private final Map<Integer, Integer> tierOrder = new HashMap<>();
    private final Map<Integer, Set<UUID>> army = new HashMap<>();

    public static EmpireState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(EmpireState::new, EmpireState::load, null), NAME);
    }

    /** −1 if the colony was never evaluated. */
    public int tierOrder(int colonyId) {
        return tierOrder.getOrDefault(colonyId, -1);
    }

    public void setTierOrder(int colonyId, int order) {
        if (!Integer.valueOf(order).equals(tierOrder.put(colonyId, order))) setDirty();
    }

    public Set<UUID> army(int colonyId) {
        return java.util.Collections.unmodifiableSet(army.getOrDefault(colonyId, Set.of()));
    }

    public void addSoldier(int colonyId, UUID soldier) {
        if (army.computeIfAbsent(colonyId, k -> new LinkedHashSet<>()).add(soldier)) setDirty();
    }

    public void removeSoldier(int colonyId, UUID soldier) {
        Set<UUID> s = army.get(colonyId);
        if (s != null && s.remove(soldier)) setDirty();
    }

    public Set<Integer> colonyIds() {
        Set<Integer> ids = new java.util.HashSet<>(tierOrder.keySet());
        ids.addAll(army.keySet());
        return ids;
    }

    /** Drops everything about a colony (deleted colony; tests). */
    public void forgetColony(int colonyId) {
        boolean changed = tierOrder.remove(colonyId) != null;
        changed |= army.remove(colonyId) != null;
        if (changed) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        Set<Integer> ids = new java.util.TreeSet<>(tierOrder.keySet());
        ids.addAll(army.keySet());
        for (int id : ids) {
            CompoundTag c = new CompoundTag();
            c.putInt("colony", id);
            c.putInt("tier", tierOrder(id));
            ListTag soldiers = new ListTag();
            for (UUID u : army.getOrDefault(id, Set.of())) soldiers.add(NbtUtils.createUUID(u));
            c.put("army", soldiers);
            list.add(c);
        }
        tag.put("colonies", list);
        return tag;
    }

    public static EmpireState load(CompoundTag tag, HolderLookup.Provider registries) {
        EmpireState s = new EmpireState();
        ListTag list = tag.getList("colonies", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            int id = c.getInt("colony");
            if (c.getInt("tier") >= 0) s.tierOrder.put(id, c.getInt("tier"));
            Set<UUID> soldiers = new LinkedHashSet<>();
            for (Tag t : c.getList("army", Tag.TAG_INT_ARRAY)) soldiers.add(NbtUtils.loadUUID(t));
            if (!soldiers.isEmpty()) s.army.put(id, soldiers);
        }
        return s;
    }
}
