package io.github.iixtapout.rebuildrome.trade.caravan;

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

/** Caravans on the road (stored with the overworld). Their position is computed from time; entities only near players. */
public final class CaravanState extends SavedData {
    private static final String NAME = "rebuildrome_caravans";

    public static final class Caravan {
        public final UUID id, from;
        /** Destination: a settlement id, or null when it goes to a player colony ({@link #toColony}). */
        public final UUID to;
        public final int toColony;
        public final BlockPos fromPos, toPos;
        public final long start, end;
        public boolean materialized, banditCheckDone;

        public Caravan(UUID id, UUID from, UUID to, int toColony, BlockPos fromPos, BlockPos toPos, long start, long end) {
            this.id = id;
            this.from = from;
            this.to = to;
            this.toColony = toColony;
            this.fromPos = fromPos;
            this.toPos = toPos;
            this.start = start;
            this.end = end;
        }

        public double x(long now) {
            return fromPos.getX() + (toPos.getX() - fromPos.getX()) * CaravanRules.progress(start, end, now);
        }

        public double z(long now) {
            return fromPos.getZ() + (toPos.getZ() - fromPos.getZ()) * CaravanRules.progress(start, end, now);
        }
    }

    private final List<Caravan> caravans = new ArrayList<>();

    public static CaravanState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CaravanState::new, CaravanState::load, null), NAME);
    }

    public List<Caravan> caravans() { return caravans; }

    public void add(Caravan c) { caravans.add(c); setDirty(); }

    public void remove(Caravan c) { if (caravans.remove(c)) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Caravan c : caravans) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putUUID("from", c.from);
            if (c.to != null) t.putUUID("to", c.to);
            t.putInt("toColony", c.toColony);
            t.putLong("fromPos", c.fromPos.asLong());
            t.putLong("toPos", c.toPos.asLong());
            t.putLong("start", c.start);
            t.putLong("end", c.end);
            t.putBoolean("banditCheck", c.banditCheckDone);
            l.add(t);
        }
        tag.put("caravans", l);
        return tag;
    }

    private static CaravanState load(CompoundTag tag, HolderLookup.Provider registries) {
        CaravanState s = new CaravanState();
        for (Tag e : tag.getList("caravans", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Caravan c = new Caravan(t.getUUID("id"), t.getUUID("from"), t.hasUUID("to") ? t.getUUID("to") : null, t.getInt("toColony"),
                    BlockPos.of(t.getLong("fromPos")), BlockPos.of(t.getLong("toPos")), t.getLong("start"), t.getLong("end"));
            c.banditCheckDone = t.getBoolean("banditCheck");
            s.caravans.add(c);   // entities were not saved as "materialized": they are re-created near players
        }
        return s;
    }
}
