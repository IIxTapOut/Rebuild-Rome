package io.github.iixtapout.rebuildrome.hunt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Beasts that settlements want to be rid of (stored with the overworld). */
public final class HuntState extends SavedData {
    public static final class Beast {
        public final UUID id;
        public final String kind;
        public final int name;
        public final BlockPos lair;
        /** The living animal once somebody has come near, and since when it could not be found. */
        UUID entity;
        int missing;
        public boolean told;

        Beast(UUID id, String kind, int name, BlockPos lair) {
            this.id = id;
            this.kind = kind;
            this.name = name;
            this.lair = lair;
        }

        public Component title() { return Component.translatable("rebuildrome.beast." + kind + "." + name); }
    }

    private final List<Beast> beasts = new ArrayList<>();

    public static HuntState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(HuntState::new, HuntState::load, null), "rebuildrome_hunt");
    }

    public List<Beast> beasts() { return beasts; }

    public Beast of(UUID id) { return beasts.stream().filter(b -> b.id.equals(id)).findFirst().orElse(null); }

    void add(Beast b) { beasts.add(b); setDirty(); }

    public void remove(UUID id) { if (beasts.removeIf(b -> b.id.equals(id))) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Beast b : beasts) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", b.id);
            t.putString("kind", b.kind);
            t.putInt("name", b.name);
            t.putLong("lair", b.lair.asLong());
            t.putBoolean("told", b.told);
            if (b.entity != null) t.putUUID("entity", b.entity);
            l.add(t);
        }
        tag.put("beasts", l);
        return tag;
    }

    private static HuntState load(CompoundTag tag, HolderLookup.Provider registries) {
        HuntState s = new HuntState();
        for (Tag e : tag.getList("beasts", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Beast b = new Beast(t.getUUID("id"), t.getString("kind"), t.getInt("name"), BlockPos.of(t.getLong("lair")));
            b.told = t.getBoolean("told");
            if (t.hasUUID("entity")) b.entity = t.getUUID("entity");
            s.beasts.add(b);
        }
        return s;
    }
}
