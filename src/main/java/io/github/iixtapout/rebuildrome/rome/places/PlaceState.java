package io.github.iixtapout.rebuildrome.rome.places;

import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.God;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Scroll;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What every player has done at the places of Rome: scrolls he has read, the god who is with him, whom he has spoken to and what he knows of them. */
public final class PlaceState extends SavedData {
    private static final String NAME = "rebuildrome_places";

    public static final class Guest {
        /** Days on which he bathed, sacrificed, paid a round, played and heard the rumours last. */
        public long bath = -99, sacrifice = -99, round = -99, played = -99, heard = -99;
        public int games;
        public God god;
        /** Until this time of the world ({@code getDayTime}) the god is with him. */
        public long until;
        public final Set<Scroll> read = EnumSet.noneOf(Scroll.class);
        /** Scrolls that are being copied for him, and when they are ready. */
        public final Map<Scroll, Long> copies = new EnumMap<>(Scroll.class);
        /** {@code figure} → the day he spoke with him in the baths. */
        public final Map<String, Long> talked = new HashMap<>();
        /** {@code figure:topic} he knows the taste of. */
        public final Set<String> tastes = new HashSet<>();
        /** Rumours he has paid for today. */
        public final Set<String> rumours = new HashSet<>();
    }

    private final Map<UUID, Guest> guests = new HashMap<>();

    public static PlaceState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(PlaceState::new, PlaceState::load, null), NAME);
    }

    public Guest of(UUID player) { return guests.computeIfAbsent(player, k -> new Guest()); }

    public Map<UUID, Guest> guests() { return guests; }

    private static ListTag strings(Iterable<String> all) {
        ListTag l = new ListTag();
        all.forEach(s -> l.add(StringTag.valueOf(s)));
        return l;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        guests.forEach((id, g) -> {
            CompoundTag t = new CompoundTag(), copies = new CompoundTag(), talked = new CompoundTag();
            t.putLongArray("days", new long[]{g.bath, g.sacrifice, g.round, g.played, g.heard});
            t.putInt("games", g.games);
            if (g.god != null) { t.putString("god", g.god.id()); t.putLong("until", g.until); }
            t.put("read", strings(g.read.stream().map(Scroll::id).toList()));
            g.copies.forEach((s, at) -> copies.putLong(s.id(), at));
            t.put("copies", copies);
            g.talked.forEach(talked::putLong);
            t.put("talked", talked);
            t.put("tastes", strings(g.tastes));
            t.put("rumours", strings(g.rumours));
            all.put(id.toString(), t);
        });
        tag.put("guests", all);
        return tag;
    }

    public static PlaceState load(CompoundTag tag, HolderLookup.Provider registries) {
        PlaceState s = new PlaceState();
        CompoundTag all = tag.getCompound("guests");
        for (String id : all.getAllKeys()) {
            CompoundTag t = all.getCompound(id), copies = t.getCompound("copies"), talked = t.getCompound("talked");
            Guest g = s.of(UUID.fromString(id));
            long[] d = t.getLongArray("days");
            if (d.length >= 5) { g.bath = d[0]; g.sacrifice = d[1]; g.round = d[2]; g.played = d[3]; g.heard = d[4]; }
            g.games = t.getInt("games");
            g.god = God.of(t.getString("god"));
            g.until = t.getLong("until");
            for (Tag e : t.getList("read", Tag.TAG_STRING)) if (Scroll.of(e.getAsString()) != null) g.read.add(Scroll.of(e.getAsString()));
            for (String k : copies.getAllKeys()) if (Scroll.of(k) != null) g.copies.put(Scroll.of(k), copies.getLong(k));
            for (String k : talked.getAllKeys()) g.talked.put(k, talked.getLong(k));
            for (Tag e : t.getList("tastes", Tag.TAG_STRING)) g.tastes.add(e.getAsString());
            for (Tag e : t.getList("rumours", Tag.TAG_STRING)) g.rumours.add(e.getAsString());
        }
        return s;
    }
}
