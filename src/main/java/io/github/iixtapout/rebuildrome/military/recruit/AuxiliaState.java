package io.github.iixtapout.rebuildrome.military.recruit;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Auxiliaries of all colonies: which soldier comes from which town, and how many men every town has sent lately. */
public final class AuxiliaState extends SavedData {
    private static final String NAME = "rebuildrome_auxilia";

    /** Men sent and not replaced yet, as of a moment (in days). */
    private record Drawn(double men, double day) {}

    private final Map<UUID, UUID> homes = new HashMap<>();
    private final Map<UUID, Drawn> drawn = new HashMap<>();

    public static AuxiliaState get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(AuxiliaState::new, AuxiliaState::load, null), NAME);
    }

    public boolean auxiliary(UUID soldier) { return homes.containsKey(soldier); }

    public UUID home(UUID soldier) { return homes.get(soldier); }

    /** Men a town can send now. */
    int ready(UUID town, int size, double day) {
        Drawn d = drawn.get(town);
        return d == null ? size : (int) Math.floor(size - AuxiliaRules.refill(d.men, size, day - d.day) + 1e-6);
    }

    void sent(UUID soldier, UUID town, int size, double day) {
        Drawn d = drawn.get(town);
        homes.put(soldier, town);
        drawn.put(town, new Drawn((d == null ? 0 : AuxiliaRules.refill(d.men, size, day - d.day)) + 1, day));
        setDirty();
    }

    void left(UUID soldier) { if (homes.remove(soldier) != null) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag h = new ListTag(), d = new ListTag();
        homes.forEach((s, t) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("soldier", s);
            c.putUUID("town", t);
            h.add(c);
        });
        drawn.forEach((t, v) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("town", t);
            c.putDouble("men", v.men);
            c.putDouble("day", v.day);
            d.add(c);
        });
        tag.put("homes", h);
        tag.put("drawn", d);
        return tag;
    }

    static AuxiliaState load(CompoundTag tag, HolderLookup.Provider registries) {
        AuxiliaState s = new AuxiliaState();
        for (Tag t : tag.getList("homes", Tag.TAG_COMPOUND)) s.homes.put(((CompoundTag) t).getUUID("soldier"), ((CompoundTag) t).getUUID("town"));
        for (Tag t : tag.getList("drawn", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            s.drawn.put(c.getUUID("town"), new Drawn(c.getDouble("men"), c.getDouble("day")));
        }
        return s;
    }
}
