package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** What of Rome's days has to be remembered: which have had their show, who pays for games beyond the calendar, who cheers for which stable. */
public final class RomeDaysState extends SavedData {
    private static final String NAME = "rebuildrome_rome_days";

    /** Day an event was last held in front of a player. */
    final Map<Event, Long> held = new EnumMap<>(Event.class);
    /** Games out of turn: day → who gives them. */
    final TreeMap<Long, String> sponsored = new TreeMap<>();

    /** What a player has to do with the city. */
    public static final class Guest {
        /** Stable of the circus he belongs to, -1 = none; since when; races of it he has seen won. */
        public int stable = -1, wins;
        /** Day of the last senate meeting he took part in, of the last race he drove; races won himself. */
        public long counsel = -1, raced = -1, joined = -99;
        public int races, victories;
    }

    private final Map<UUID, Guest> guests = new HashMap<>();

    public static RomeDaysState get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RomeDaysState::new, RomeDaysState::load, null), NAME);
    }

    public Guest guest(UUID id) { return guests.computeIfAbsent(id, k -> new Guest()); }

    /** What is on that day: games somebody pays for come before the calendar. */
    public Event on(long day) { return sponsored.containsKey(day) ? Event.GAMES : Calendar.of(day); }

    public String sponsor(long day) { return sponsored.getOrDefault(day, ""); }

    public void sponsor(long day, String name) {
        sponsored.put(day, name);
        sponsored.headMap(day - 3).clear();
        held.remove(Event.GAMES);
        setDirty();
    }

    boolean held(Event e, long day) { return held.getOrDefault(e, -1L) == day; }

    void hold(Event e, long day) { held.put(e, day); setDirty(); }

    /** Tests: as if nothing had been. */
    public void clear() { held.clear(); sponsored.clear(); guests.clear(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag h = new CompoundTag(), s = new CompoundTag();
        held.forEach((e, d) -> h.putLong(e.name(), d));
        sponsored.forEach((d, n) -> s.putString(Long.toString(d), n));
        tag.put("held", h);
        tag.put("sponsored", s);
        ListTag l = new ListTag();
        guests.forEach((id, g) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putInt("stable", g.stable);
            t.putInt("wins", g.wins);
            t.putLong("counsel", g.counsel);
            t.putLong("raced", g.raced);
            t.putLong("joined", g.joined);
            t.putInt("races", g.races);
            t.putInt("victories", g.victories);
            l.add(t);
        });
        tag.put("guests", l);
        return tag;
    }

    static RomeDaysState load(CompoundTag tag, HolderLookup.Provider registries) {
        RomeDaysState st = new RomeDaysState();
        CompoundTag h = tag.getCompound("held"), s = tag.getCompound("sponsored");
        for (String k : h.getAllKeys()) try { st.held.put(Event.valueOf(k), h.getLong(k)); } catch (IllegalArgumentException e) { /* an event of an older version */ }
        for (String k : s.getAllKeys()) st.sponsored.put(Long.parseLong(k), s.getString(k));
        for (Tag x : tag.getList("guests", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Guest g = st.guest(t.getUUID("id"));
            g.stable = t.getInt("stable");
            g.wins = t.getInt("wins");
            g.counsel = t.getLong("counsel");
            g.raced = t.getLong("raced");
            g.joined = t.getLong("joined");
            g.races = t.getInt("races");
            g.victories = t.getInt("victories");
        }
        return st;
    }
}
