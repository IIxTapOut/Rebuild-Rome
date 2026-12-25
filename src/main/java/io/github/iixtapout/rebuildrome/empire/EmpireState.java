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
    private final Map<Integer, Integer> unpaid = new HashMap<>();
    private long lastPayDay = -1;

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

    /** Days in a row the men of the colony have not been paid, see Stipendium. */
    public int unpaidDays(int colonyId) { return unpaid.getOrDefault(colonyId, 0); }

    public void setUnpaidDays(int colonyId, int days) {
        if (days == unpaidDays(colonyId)) return;
        if (days == 0) unpaid.remove(colonyId); else unpaid.put(colonyId, days);
        setDirty();
    }

    /** −1 before the first morning. */
    public long lastPayDay() { return lastPayDay; }

    public void setLastPayDay(long day) {
        if (lastPayDay == day) return;
        lastPayDay = day;
        setDirty();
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
        changed |= unpaid.remove(colonyId) != null;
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
            if (unpaidDays(id) > 0) c.putInt("unpaid", unpaidDays(id));
            list.add(c);
        }
        tag.put("colonies", list);
        tag.putLong("payDay", lastPayDay);
        return tag;
    }

    public static EmpireState load(CompoundTag tag, HolderLookup.Provider registries) {
        EmpireState s = new EmpireState();
        if (tag.contains("payDay")) s.lastPayDay = tag.getLong("payDay");
        ListTag list = tag.getList("colonies", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            int id = c.getInt("colony");
            if (c.getInt("tier") >= 0) s.tierOrder.put(id, c.getInt("tier"));
            Set<UUID> soldiers = new LinkedHashSet<>();
            for (Tag t : c.getList("army", Tag.TAG_INT_ARRAY)) soldiers.add(NbtUtils.loadUUID(t));
            if (!soldiers.isEmpty()) s.army.put(id, soldiers);
            if (c.getInt("unpaid") > 0) s.unpaid.put(id, c.getInt("unpaid"));
        }
        return s;
    }
}
