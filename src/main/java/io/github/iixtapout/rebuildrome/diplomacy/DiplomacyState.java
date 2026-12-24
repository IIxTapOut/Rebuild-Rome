package io.github.iixtapout.rebuildrome.diplomacy;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * All relations between factions (keyed by the sorted pair of faction ids), the player's faction per player and the
 * chronicle (diplomatic and military news, newest last, capped). Stored with the overworld.
 */
public final class DiplomacyState extends SavedData {
    private static final String NAME = "rebuildrome_diplomacy";
    private static final int CHRONICLE_MAX = 200;

    private final Map<String, Relation> relations = new HashMap<>();
    private final Map<UUID, String> playerFactions = new HashMap<>();
    private final List<ChronicleEntry> chronicle = new ArrayList<>();
    /** Tribute collected from conquered settlements, waiting to be picked up (per player faction). */
    private final Map<String, Integer> tribute = new HashMap<>();
    /** Days a war between two AI realms has lasted: the longer, the more likely they make peace. */
    private final Map<String, Integer> warDays = new HashMap<>();
    private long lastDay = -1;

    /** A chronicle line: translation key + plain string arguments (names), with the in-game day. */
    public record ChronicleEntry(long day, String key, List<String> args) {}

    public static DiplomacyState get(ServerLevel anyLevel) {
        ServerLevel overworld = anyLevel.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(new SavedData.Factory<>(DiplomacyState::new, DiplomacyState::load, null), NAME);
    }

    static String key(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    public Relation relation(String a, String b) {
        return relations.getOrDefault(key(a, b), Relation.NEUTRAL);
    }

    public void setRelation(String a, String b, Relation r) {
        relations.put(key(a, b), r);
        setDirty();
    }

    int warDays(String key) { return warDays.getOrDefault(key, 0); }

    /** @param days negative: the war is over */
    void warDays(String key, int days) {
        if (days < 0) warDays.remove(key); else warDays.put(key, days);
        setDirty();
    }

    public Map<String, Relation> all() {
        return java.util.Collections.unmodifiableMap(relations);
    }

    /** All player factions known to diplomacy. */
    public java.util.Collection<String> playerFactionIds() {
        return java.util.Set.copyOf(playerFactions.values());
    }

    public boolean isPlayerFaction(String faction) { return playerFactions.containsValue(faction); }

    public String playerFaction(UUID player) {
        return playerFactions.get(player);
    }

    public void setPlayerFaction(UUID player, String faction) {
        playerFactions.put(player, faction);
        setDirty();
    }

    public void addChronicle(long day, String key, String... args) {
        chronicle.add(new ChronicleEntry(day, key, List.of(args)));
        while (chronicle.size() > CHRONICLE_MAX) chronicle.remove(0);
        setDirty();
    }

    public List<ChronicleEntry> chronicle() {
        return java.util.Collections.unmodifiableList(chronicle);
    }

    public int tribute(String faction) {
        return tribute.getOrDefault(faction, 0);
    }

    public void addTribute(String faction, int amount) {
        tribute.merge(faction, amount, Integer::sum);
        setDirty();
    }

    public int takeTribute(String faction) {
        Integer t = tribute.remove(faction);
        if (t != null) setDirty();
        return t == null ? 0 : t;
    }

    public long lastDay() { return lastDay; }

    public void setLastDay(long day) { lastDay = day; setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag rel = new CompoundTag();
        relations.forEach((k, r) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("rep", r.reputation());
            t.putBoolean("war", r.war());
            t.putBoolean("trade", r.trade());
            t.putBoolean("ally", r.alliance());
            t.putLong("day", r.day());
            t.putInt("gifts", r.giftsToday());
            t.putInt("traded", r.tradeRepToday());
            rel.put(k, t);
        });
        tag.put("relations", rel);
        CompoundTag pf = new CompoundTag();
        playerFactions.forEach((u, f) -> pf.putString(u.toString(), f));
        tag.put("players", pf);
        ListTag ch = new ListTag();
        for (ChronicleEntry e : chronicle) {
            CompoundTag t = new CompoundTag();
            t.putLong("day", e.day());
            t.putString("key", e.key());
            ListTag args = new ListTag();
            e.args().forEach(a -> args.add(StringTag.valueOf(a)));
            t.put("args", args);
            ch.add(t);
        }
        tag.put("chronicle", ch);
        CompoundTag tr = new CompoundTag();
        tribute.forEach(tr::putInt);
        tag.put("tribute", tr);
        CompoundTag wd = new CompoundTag();
        warDays.forEach(wd::putInt);
        tag.put("warDays", wd);
        tag.putLong("lastDay", lastDay);
        return tag;
    }

    public static DiplomacyState load(CompoundTag tag, HolderLookup.Provider registries) {
        DiplomacyState s = new DiplomacyState();
        CompoundTag rel = tag.getCompound("relations");
        for (String k : rel.getAllKeys()) {
            CompoundTag t = rel.getCompound(k);
            s.relations.put(k, new Relation(t.getInt("rep"), t.getBoolean("war"), t.getBoolean("trade"), t.getBoolean("ally"),
                    t.getLong("day"), t.getInt("gifts"), t.getInt("traded")));
        }
        CompoundTag pf = tag.getCompound("players");
        for (String k : pf.getAllKeys()) s.playerFactions.put(UUID.fromString(k), pf.getString(k));
        for (Tag x : tag.getList("chronicle", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            List<String> args = new ArrayList<>();
            for (Tag a : t.getList("args", Tag.TAG_STRING)) args.add(a.getAsString());
            s.chronicle.add(new ChronicleEntry(t.getLong("day"), t.getString("key"), args));
        }
        CompoundTag tr = tag.getCompound("tribute");
        for (String k : tr.getAllKeys()) s.tribute.put(k, tr.getInt(k));
        CompoundTag wd = tag.getCompound("warDays");
        for (String k : wd.getAllKeys()) s.warDays.put(k, wd.getInt(k));
        s.lastDay = tag.contains("lastDay") ? tag.getLong("lastDay") : -1;
        return s;
    }
}
