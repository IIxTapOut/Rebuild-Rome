package io.github.iixtapout.rebuildrome.scout;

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
import java.util.UUID;

/** Scouts on their way, and what they have reported (stored with the overworld). */
public final class ScoutState extends SavedData {
    record Mission(UUID player, UUID town, long due) {}

    /** @param plan 0 = nothing planned, 1 = an army is out, 2 = they prepare for war against the player */
    public record Report(long day, int foot, int riders, int treasury, int plan, String target, int men) {}

    final List<Mission> missions = new ArrayList<>();
    private final Map<UUID, Report> reports = new HashMap<>();

    public static ScoutState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ScoutState::new, ScoutState::load, null), "rebuildrome_scouts");
    }

    public Report report(UUID town) { return reports.get(town); }

    void put(UUID town, Report r) { reports.put(town, r); setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag m = new ListTag(), r = new ListTag();
        for (Mission o : missions) {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", o.player);
            t.putUUID("town", o.town);
            t.putLong("due", o.due);
            m.add(t);
        }
        reports.forEach((town, o) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("town", town);
            t.putLong("day", o.day);
            t.putIntArray("n", new int[]{o.foot, o.riders, o.treasury, o.plan, o.men});
            t.putString("target", o.target);
            r.add(t);
        });
        tag.put("missions", m);
        tag.put("reports", r);
        return tag;
    }

    private static ScoutState load(CompoundTag tag, HolderLookup.Provider registries) {
        ScoutState s = new ScoutState();
        for (Tag e : tag.getList("missions", Tag.TAG_COMPOUND)) { CompoundTag t = (CompoundTag) e; s.missions.add(new Mission(t.getUUID("player"), t.getUUID("town"), t.getLong("due"))); }
        for (Tag e : tag.getList("reports", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            int[] n = t.getIntArray("n");
            if (n.length == 5) s.reports.put(t.getUUID("town"), new Report(t.getLong("day"), n[0], n[1], n[2], n[3], t.getString("target"), n[4]));
        }
        return s;
    }
}
