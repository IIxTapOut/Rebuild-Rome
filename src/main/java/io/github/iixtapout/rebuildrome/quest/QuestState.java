package io.github.iixtapout.rebuildrome.quest;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One open request per settlement (stored with the overworld). */
public final class QuestState extends SavedData {
    private static final String NAME = "rebuildrome_quests";

    public enum Type { DELIVER, BANDITS, ESCORT, HUNT }

    /** @param item/count for DELIVER, camp for BANDITS and (the beast) HUNT */
    public record Quest(UUID settlement, Type type, ResourceLocation item, int count, UUID camp, int reward, int reputation, long day) {}

    private final Map<UUID, Quest> quests = new HashMap<>();
    /** "player|settlement|day" – who was told about a request today. */
    private final Set<String> told = new HashSet<>();

    public static QuestState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(QuestState::new, QuestState::load, null), NAME);
    }

    public Map<UUID, Quest> all() { return java.util.Collections.unmodifiableMap(quests); }

    public Quest of(UUID settlement) { return quests.get(settlement); }

    public void put(Quest q) { quests.put(q.settlement(), q); setDirty(); }

    public void remove(UUID settlement) { if (quests.remove(settlement) != null) setDirty(); }

    public boolean tell(UUID player, UUID settlement, long day) {
        boolean first = told.add(player + "|" + settlement + "|" + day);
        if (first) { told.removeIf(k -> !k.endsWith("|" + day)); setDirty(); }
        return first;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Quest q : quests.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("s", q.settlement());
            t.putString("type", q.type().name());
            if (q.item() != null) t.putString("item", q.item().toString());
            t.putInt("count", q.count());
            if (q.camp() != null) t.putUUID("camp", q.camp());
            t.putInt("reward", q.reward());
            t.putInt("rep", q.reputation());
            t.putLong("day", q.day());
            l.add(t);
        }
        tag.put("quests", l);
        return tag;
    }

    private static QuestState load(CompoundTag tag, HolderLookup.Provider registries) {
        QuestState s = new QuestState();
        for (Tag e : tag.getList("quests", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Quest q = new Quest(t.getUUID("s"), Type.valueOf(t.getString("type")), t.contains("item") ? ResourceLocation.parse(t.getString("item")) : null,
                    t.getInt("count"), t.hasUUID("camp") ? t.getUUID("camp") : null, t.getInt("reward"), t.getInt("rep"), t.getLong("day"));
            s.quests.put(q.settlement(), q);
        }
        return s;
    }
}
