package io.github.iixtapout.rebuildrome.military.field;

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

/** Field camps (castra aestiva) the players have pitched (stored with the overworld). */
public final class CastraState extends SavedData {
    private static final String NAME = "rebuildrome_castra";

    public record Camp(UUID id, UUID owner, String name, BlockPos center, long day) {}

    private final List<Camp> camps = new ArrayList<>();
    private int counter;

    public static CastraState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CastraState::new, CastraState::load, null), NAME);
    }

    public List<Camp> camps() { return camps; }

    public List<Camp> of(UUID owner) { return camps.stream().filter(c -> c.owner.equals(owner)).toList(); }

    public int nextNumber() { setDirty(); return ++counter; }

    public void add(Camp c) { camps.add(c); setDirty(); }

    public void remove(Camp c) { if (camps.remove(c)) setDirty(); }

    /** The camp whose rampart encloses {@code pos}. */
    public java.util.Optional<Camp> at(BlockPos pos) {
        return camps.stream().filter(c -> Math.abs(c.center.getX() - pos.getX()) <= CastraRules.RADIUS
                && Math.abs(c.center.getZ() - pos.getZ()) <= CastraRules.RADIUS && Math.abs(c.center.getY() - pos.getY()) < 12).findFirst();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Camp c : camps) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putUUID("owner", c.owner);
            t.putString("name", c.name);
            t.putLong("center", c.center.asLong());
            t.putLong("day", c.day);
            l.add(t);
        }
        tag.put("camps", l);
        tag.putInt("counter", counter);
        return tag;
    }

    private static CastraState load(CompoundTag tag, HolderLookup.Provider registries) {
        CastraState s = new CastraState();
        for (Tag e : tag.getList("camps", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            s.camps.add(new Camp(t.getUUID("id"), t.getUUID("owner"), t.getString("name"), BlockPos.of(t.getLong("center")), t.getLong("day")));
        }
        s.counter = tag.getInt("counter");
        return s;
    }
}
