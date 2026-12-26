package io.github.iixtapout.rebuildrome.rome.figures;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the people of Rome remember of every player, and who has become his rival. */
public final class FigureState extends SavedData {
    private static final String NAME = "rebuildrome_figures";
    private static final int MEMORIES = 4;

    /** Something somebody has not forgotten. */
    public record Memory(long day, String key, List<String> args, int by) {}

    public static final class Tie {
        public int regard;
        public boolean met;
        /** Days on which something was done last. */
        public long gift = -99, talk = -99, dinner = -99, favour = -99;
        public final List<Memory> memories = new ArrayList<>();

        void remember(Memory m) {
            memories.addFirst(m);
            while (memories.size() > MEMORIES) memories.removeLast();
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("regard", regard);
            t.putBoolean("met", met);
            t.putLongArray("days", new long[]{gift, talk, dinner, favour});
            ListTag l = new ListTag();
            for (Memory m : memories) {
                CompoundTag c = new CompoundTag();
                c.putLong("day", m.day);
                c.putString("key", m.key);
                c.putInt("by", m.by);
                ListTag a = new ListTag();
                m.args.forEach(s -> a.add(StringTag.valueOf(s)));
                c.put("args", a);
                l.add(c);
            }
            t.put("memories", l);
            return t;
        }

        static Tie load(CompoundTag t) {
            Tie r = new Tie();
            r.regard = t.getInt("regard");
            r.met = t.getBoolean("met");
            long[] d = t.getLongArray("days");
            if (d.length >= 4) { r.gift = d[0]; r.talk = d[1]; r.dinner = d[2]; r.favour = d[3]; }
            for (Tag e : t.getList("memories", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) e;
                r.memories.add(new Memory(c.getLong("day"), c.getString("key"), c.getList("args", Tag.TAG_STRING).stream().map(Tag::getAsString).toList(), c.getInt("by")));
            }
            return r;
        }
    }

    /** One player among them. */
    public static final class Guest {
        public final Map<Figure, Tie> ties = new EnumMap<>(Figure.class);
        public Figure rival;
        /** The rival's office ({@code SenateRules.Office}), how strong he is, and since when he has that office. */
        public int office, power = 25;
        public long since;
        /** The rival does not stand in the next election. */
        public boolean steps;
        /** Who has given his word to vote for the player's next matter with all his friends. */
        public final java.util.Set<Figure> sworn = java.util.EnumSet.noneOf(Figure.class);
        /** Whose tastes the player has heard of. */
        public final java.util.Set<Figure> known = java.util.EnumSet.noneOf(Figure.class);
        /** Votes a speech written by Naso brings for the next matter. */
        public int speech;
        /** Denarii owed to Corvus, and the day they are due. */
        public int debt;
        public long due;
        /** How far he has got with the men who may become his bodyguards ({@link Oaths}); lost bouts against Dentatus, and the day of the last one. */
        public final Map<Figure, Integer> oath = new EnumMap<>(Figure.class);
        public int tries;
        public long duel = -99;

        public Tie tie(Figure f) { return ties.computeIfAbsent(f, k -> new Tie()); }
    }

    private final Map<UUID, Guest> guests = new HashMap<>();

    public static FigureState get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(FigureState::new, FigureState::load, null), NAME);
    }

    public Guest of(UUID player) { return guests.computeIfAbsent(player, k -> new Guest()); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        guests.forEach((id, g) -> {
            CompoundTag t = new CompoundTag(), ties = new CompoundTag();
            g.ties.forEach((f, r) -> ties.put(f.id(), r.save()));
            t.put("ties", ties);
            if (g.rival != null) t.putString("rival", g.rival.id());
            t.putInt("office", g.office);
            t.putInt("power", g.power);
            t.putLong("since", g.since);
            t.putBoolean("steps", g.steps);
            t.putString("sworn", String.join(",", g.sworn.stream().map(Figure::id).toList()));
            t.putString("known", String.join(",", g.known.stream().map(Figure::id).toList()));
            t.putInt("speech", g.speech);
            t.putInt("debt", g.debt);
            t.putLong("due", g.due);
            CompoundTag oath = new CompoundTag();
            g.oath.forEach((f, n) -> oath.putInt(f.id(), n));
            t.put("oath", oath);
            t.putInt("tries", g.tries);
            t.putLong("duel", g.duel);
            all.put(id.toString(), t);
        });
        tag.put("guests", all);
        return tag;
    }

    public static FigureState load(CompoundTag tag, HolderLookup.Provider registries) {
        FigureState s = new FigureState();
        CompoundTag all = tag.getCompound("guests");
        for (String id : all.getAllKeys()) {
            CompoundTag t = all.getCompound(id), ties = t.getCompound("ties");
            Guest g = s.of(UUID.fromString(id));
            for (Figure f : Figure.values()) if (ties.contains(f.id())) g.ties.put(f, Tie.load(ties.getCompound(f.id())));
            g.rival = Figure.of(t.getString("rival"));
            g.office = t.getInt("office");
            g.power = t.getInt("power");
            g.since = t.getLong("since");
            g.steps = t.getBoolean("steps");
            for (String f : t.getString("sworn").split(",")) if (Figure.of(f) != null) g.sworn.add(Figure.of(f));
            for (String f : t.getString("known").split(",")) if (Figure.of(f) != null) g.known.add(Figure.of(f));
            g.speech = t.getInt("speech");
            g.debt = t.getInt("debt");
            g.due = t.getLong("due");
            for (Figure f : Figure.values()) if (t.getCompound("oath").contains(f.id())) g.oath.put(f, t.getCompound("oath").getInt(f.id()));
            g.tries = t.getInt("tries");
            if (t.contains("duel")) g.duel = t.getLong("duel");
        }
        return s;
    }
}
