package io.github.iixtapout.rebuildrome.military.raid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Raids on player colonies: announced (waiting for a player at home) and running ones. Stored with the overworld. */
public final class RaidState extends SavedData {
    private static final String NAME = "rebuildrome_raids";

    public static final class Raid {
        public final UUID id;
        public final int colony;
        public final UUID attacker;           // settlement id
        public final long announcedDay;
        public boolean started;               // the party has appeared
        public long startTick;                // game time when the party appeared
        public BlockPos origin = BlockPos.ZERO;
        public boolean retreating;
        public long retreatTick = -1;
        /** Size of the party if an army on campaign attacks; 0 = by the tier of the attacker. */
        public int men;

        public Raid(UUID id, int colony, UUID attacker, long announcedDay) {
            this.id = id;
            this.colony = colony;
            this.attacker = attacker;
            this.announcedDay = announcedDay;
        }
    }

    private final List<Raid> raids = new ArrayList<>();

    public static RaidState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RaidState::new, RaidState::load, null), NAME);
    }

    public List<Raid> raids() { return raids; }

    public void add(Raid r) { raids.add(r); setDirty(); }

    public void remove(Raid r) { if (raids.remove(r)) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Raid r : raids) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", r.id);
            t.putInt("colony", r.colony);
            t.putUUID("attacker", r.attacker);
            t.putLong("day", r.announcedDay);
            t.putLong("start", r.startTick);
            t.putBoolean("started", r.started);
            t.putLong("origin", r.origin.asLong());
            t.putBoolean("retreating", r.retreating);
            t.putLong("retreatTick", r.retreatTick);
            t.putInt("men", r.men);
            l.add(t);
        }
        tag.put("raids", l);
        return tag;
    }

    private static RaidState load(CompoundTag tag, HolderLookup.Provider registries) {
        RaidState s = new RaidState();
        for (Tag e : tag.getList("raids", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Raid r = new Raid(t.getUUID("id"), t.getInt("colony"), t.getUUID("attacker"), t.getLong("day"));
            r.startTick = t.getLong("start");
            r.started = t.getBoolean("started");
            r.origin = BlockPos.of(t.getLong("origin"));
            r.retreating = t.getBoolean("retreating");
            r.retreatTick = t.getLong("retreatTick");
            r.men = t.getInt("men");
            s.raids.add(r);
        }
        return s;
    }
}
