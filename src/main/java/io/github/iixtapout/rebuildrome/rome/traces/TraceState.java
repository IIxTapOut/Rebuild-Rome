package io.github.iixtapout.rebuildrome.rome.traces;

import io.github.iixtapout.rebuildrome.rome.traces.TraceRules.Work;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What players have left behind in Rome: monuments beside the streets, names on arches, trophies on the Capitol. */
public final class TraceState extends SavedData {
    private static final String NAME = "rebuildrome_traces";

    /** A monument beside a street. {@code at}: its column in the plan of the city (z · width + x). */
    public static final class Trace {
        public UUID owner;
        public String name = "";
        public Work work = Work.STATUE;
        public int at, turns;
        /** Piece of the avenue it takes the place of. */
        public String instead = "";
        public List<String> lines = List.of();
        /** Day on which the masons are done; it stands; he has seen it. */
        public long ready;
        public boolean built, seen;
    }

    /** A name on an arch over a street. */
    public record Honour(UUID owner, String name, int arch, List<String> lines) {}

    /** Arms of a people somebody has beaten, on the Capitol. */
    public record Trophy(UUID owner, String name, String people, long day) {}

    public final List<Trace> traces = new ArrayList<>();
    public final List<Honour> honours = new ArrayList<>();
    public final List<Trophy> trophies = new ArrayList<>();

    public static TraceState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(TraceState::new, TraceState::load, null), NAME);
    }

    public Trace at(int column) { return traces.stream().filter(t -> t.at == column).findFirst().orElse(null); }

    private static ListTag strings(List<String> l) {
        ListTag t = new ListTag();
        l.forEach(s -> t.add(StringTag.valueOf(s)));
        return t;
    }

    private static List<String> strings(CompoundTag t, String key) { return t.getList(key, Tag.TAG_STRING).stream().map(Tag::getAsString).toList(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag a = new ListTag(), b = new ListTag(), c = new ListTag();
        for (Trace t : traces) {
            CompoundTag x = new CompoundTag();
            x.putUUID("owner", t.owner);
            x.putString("name", t.name);
            x.putString("work", t.work.id());
            x.putIntArray("at", new int[]{t.at, t.turns});
            x.putString("instead", t.instead);
            x.put("lines", strings(t.lines));
            x.putLong("ready", t.ready);
            x.putBoolean("built", t.built);
            x.putBoolean("seen", t.seen);
            a.add(x);
        }
        for (Honour h : honours) {
            CompoundTag x = new CompoundTag();
            x.putUUID("owner", h.owner);
            x.putString("name", h.name);
            x.putInt("arch", h.arch);
            x.put("lines", strings(h.lines));
            b.add(x);
        }
        for (Trophy t : trophies) {
            CompoundTag x = new CompoundTag();
            x.putUUID("owner", t.owner);
            x.putString("name", t.name);
            x.putString("people", t.people);
            x.putLong("day", t.day);
            c.add(x);
        }
        tag.put("traces", a);
        tag.put("honours", b);
        tag.put("trophies", c);
        return tag;
    }

    public static TraceState load(CompoundTag tag, HolderLookup.Provider registries) {
        TraceState s = new TraceState();
        for (Tag e : tag.getList("traces", Tag.TAG_COMPOUND)) {
            CompoundTag x = (CompoundTag) e;
            Trace t = new Trace();
            t.owner = x.getUUID("owner");
            t.name = x.getString("name");
            Work w = Work.of(x.getString("work"));
            if (w == null) continue;
            t.work = w;
            int[] at = x.getIntArray("at");
            t.at = at[0];
            t.turns = at[1];
            t.instead = x.getString("instead");
            t.lines = strings(x, "lines");
            t.ready = x.getLong("ready");
            t.built = x.getBoolean("built");
            t.seen = x.getBoolean("seen");
            s.traces.add(t);
        }
        for (Tag e : tag.getList("honours", Tag.TAG_COMPOUND)) { CompoundTag x = (CompoundTag) e; s.honours.add(new Honour(x.getUUID("owner"), x.getString("name"), x.getInt("arch"), strings(x, "lines"))); }
        for (Tag e : tag.getList("trophies", Tag.TAG_COMPOUND)) { CompoundTag x = (CompoundTag) e; s.trophies.add(new Trophy(x.getUUID("owner"), x.getString("name"), x.getString("people"), x.getLong("day"))); }
        return s;
    }
}
