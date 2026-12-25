package io.github.iixtapout.rebuildrome.arena;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** The games of every colony: how far the player has come in the arena and what the crowd thinks of him. */
public final class ArenaState extends SavedData {
    private static final String NAME = "rebuildrome_arena";

    public static final class Record {
        /** Bouts of the career won; victories in all; victories in a row in the challenge, and the best row. */
        int stage, wins, row, best;
        double favour, day;
        /** Day of the last great games. */
        long games = Long.MIN_VALUE;
        /** Pairs shown so far: decides who fights next. */
        int pair;

        double favour(double today) { return ArenaRules.faded(favour, today - day); }

        void cheer(double by, double today) {
            favour = Math.min(100, favour(today) + by);
            day = today;
        }
    }

    private final Map<Integer, Record> colonies = new HashMap<>();

    public static ArenaState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(ArenaState::new, ArenaState::load, null), NAME);
    }

    /** There is one career: whoever fights in the Colosseum has the fame he won at home, and the other way round. */
    public Record of(int colony) {
        if (colony == ArenaService.ROME) return colonies.entrySet().stream().filter(e -> e.getKey() >= 0).map(Map.Entry::getValue).max(java.util.Comparator.comparingInt(r -> r.stage * 1000 + r.wins)).orElseGet(() -> colonies.computeIfAbsent(ArenaService.ROME, c -> new Record()));
        if (colony >= 0 && !colonies.containsKey(colony) && colonies.containsKey(ArenaService.ROME)) colonies.put(colony, colonies.remove(ArenaService.ROME));
        return colonies.computeIfAbsent(colony, c -> new Record());
    }

    /** Tests: colony numbers are used again. */
    public void forget(int colony) { colonies.remove(colony); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        colonies.forEach((id, r) -> {
            CompoundTag c = new CompoundTag();
            c.putInt("colony", id);
            c.putInt("stage", r.stage);
            c.putInt("wins", r.wins);
            c.putInt("row", r.row);
            c.putInt("best", r.best);
            c.putDouble("favour", r.favour);
            c.putDouble("day", r.day);
            c.putLong("games", r.games);
            c.putInt("pair", r.pair);
            l.add(c);
        });
        tag.put("colonies", l);
        return tag;
    }

    static ArenaState load(CompoundTag tag, HolderLookup.Provider registries) {
        ArenaState s = new ArenaState();
        for (Tag t : tag.getList("colonies", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Record r = new Record();
            r.stage = c.getInt("stage");
            r.wins = c.getInt("wins");
            r.row = c.getInt("row");
            r.best = c.getInt("best");
            r.favour = c.getDouble("favour");
            r.day = c.getDouble("day");
            r.games = c.getLong("games");
            r.pair = c.getInt("pair");
            s.colonies.put(c.getInt("colony"), r);
        }
        return s;
    }
}
