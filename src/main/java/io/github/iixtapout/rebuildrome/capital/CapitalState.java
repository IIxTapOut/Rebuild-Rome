package io.github.iixtapout.rebuildrome.capital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Where the capitals lie and how far they are. */
public final class CapitalState extends SavedData {
    private static final String NAME = "rebuildrome_capitals";

    public enum Phase {
        /** The place is known, nobody has been near. */
        SITE,
        /** Being built. */
        BUILDING,
        STANDING,
        /** There is no land for it in this world. */
        NOWHERE
    }

    public static final class Capital {
        /** Name of its definition; that of a capital is the name of its people. */
        public final String id;
        public final String culture;
        public Phase phase = Phase.SITE;
        /** The crossing of its main streets. */
        public BlockPos site = BlockPos.ZERO;
        public String ruler = "";
        public UUID settlement;
        /** Middle of the wonder on the ground; null as long as it has no place. */
        public BlockPos wonder;
        public boolean wonderBuilt;
        /** Quarter turns of the whole wonder: a harbour looks out to the sea. */
        public int wonderTurns;
        /** While the wonder is built: floor of each piece that was begun (MIN_VALUE = not yet), and how many are finished; the first entry is the levelled land. */
        public int[] pieces = {};
        public int piecesDone;
        /** Day help was sent last, −1 = never. */
        public long helped = -1;
        /** The players have heard of it. */
        public boolean told;

        public Capital(String id) {
            this.id = id;
            CapitalDefinition d = definition();
            culture = d == null ? id : d.culture();
        }

        public CapitalDefinition definition() { return CapitalDefinition.Registry.INSTANCE.of(id); }

        /** A lesser city, not the seat of a king. */
        public boolean town() { return definition() != null && definition().town(); }
    }

    private final Map<String, Capital> all = new LinkedHashMap<>();
    /** The players have been told that the realms stand on their map. */
    private boolean realmsTold;

    public boolean realmsTold() { return realmsTold; }

    public void tellRealms() {
        realmsTold = true;
        setDirty();
    }

    public static CapitalState get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CapitalState::new, CapitalState::load, null), NAME);
    }

    public Collection<Capital> all() { return java.util.List.copyOf(all.values()); }

    public Capital of(String id) { return all.get(id); }

    public Capital of(UUID settlement) {
        for (Capital c : all.values()) if (settlement.equals(c.settlement)) return c;
        return null;
    }

    public void put(Capital c) {
        all.put(c.id, c);
        setDirty();
    }

    public void remove(String id) { if (all.remove(id) != null) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Capital c : all.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("culture", c.id);
            t.putString("phase", c.phase.name());
            t.putLong("site", c.site.asLong());
            t.putString("ruler", c.ruler);
            if (c.settlement != null) t.putUUID("settlement", c.settlement);
            if (c.wonder != null) t.putLong("wonder", c.wonder.asLong());
            t.putBoolean("wonderBuilt", c.wonderBuilt);
            t.putInt("wonderTurns", c.wonderTurns);
            t.putIntArray("pieces", c.pieces);
            t.putInt("piecesDone", c.piecesDone);
            t.putLong("helped", c.helped);
            t.putBoolean("told", c.told);
            l.add(t);
        }
        tag.put("capitals", l);
        tag.putBoolean("realmsTold", realmsTold);
        return tag;
    }

    private static CapitalState load(CompoundTag tag, HolderLookup.Provider registries) {
        CapitalState s = new CapitalState();
        s.realmsTold = tag.getBoolean("realmsTold");
        for (Tag e : tag.getList("capitals", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Capital c = new Capital(t.getString("culture"));
            c.phase = Phase.valueOf(t.getString("phase"));
            c.site = BlockPos.of(t.getLong("site"));
            c.ruler = t.getString("ruler");
            if (t.hasUUID("settlement")) c.settlement = t.getUUID("settlement");
            if (t.contains("wonder")) c.wonder = BlockPos.of(t.getLong("wonder"));
            c.wonderBuilt = t.getBoolean("wonderBuilt");
            c.wonderTurns = t.getInt("wonderTurns");
            c.pieces = t.getIntArray("pieces");
            c.piecesDone = t.getInt("piecesDone");
            c.helped = t.getLong("helped");
            c.told = t.getBoolean("told");
            s.all.put(c.id, c);
        }
        return s;
    }
}
