package io.github.iixtapout.rebuildrome.retinue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bodyguards and horse of every player. They live here and not in the entity: the body is a snapshot that can be set
 * down anywhere again, and {@link Companion#generation} tells the one valid entity from copies left in unloaded chunks.
 */
public final class RetinueState extends SavedData {
    private static final String NAME = "rebuildrome_retinue";

    public static final class Companion {
        public final UUID owner;
        public final String id;
        public String name = "", color = "purple";
        /** Who he is ({@link Legend}); a gladiator's name before he was free, or "oath" for a guard who was won over in Rome; his face if it is his own. */
        public String legend = "", past = "", face = "";
        public double xp;
        public final Map<String, Integer> ranks = new HashMap<>();
        /** The entity as last seen (with gear and pack). */
        public CompoundTag body = new CompoundTag();
        public int generation;
        /** The entity in the world, or null while he is put away. */
        public UUID live;
        /** Guards: the horse under him, and from when on he can have another one. */
        public UUID mount;
        public long mountAt;
        /** Guards: keeps to the player (else he holds his post). */
        public boolean follow = true;
        /** Game time of the wound and of the recovery; healedAt 0 = well. */
        public long woundedAt, healedAt;
        /** Where he recovers; null = nowhere in particular. */
        public BlockPos place;
        public String placeName = "";
        /** Mounts: the breed under the saddle ("" = the animal he tamed himself), and all in the stable with coat and marks. */
        public String breed = "";
        public CompoundTag stable = new CompoundTag();
        /** Game time he last called or rode it: the whistle calls the latest. */
        public long used;

        Companion(UUID owner, String id) {
            this.owner = owner;
            this.id = id;
        }

        public boolean wounded() { return healedAt > 0; }

        public int level() { return RetinueRules.level(xp); }

        public RetinueDefinition def() { return RetinueRegistry.INSTANCE.byId(id); }

        /** What he has from training and, a mount, from its breed; 0 if neither. */
        public double trait(String t) {
            var b = breed();
            double born = b == null ? 0 : b.bonus().getOrDefault(t, 0.0);
            int r = ranks.getOrDefault(t, 0);
            if (r == 0) return born;
            var d = def();
            var x = d == null ? null : d.trait(t);
            return born + (x == null ? 0 : Math.min(r, x.ranks()) * x.amount());
        }

        /** The bought breed under the saddle, or null. */
        public MountBreed breed() { return breed.isEmpty() ? null : MountBreed.Registry.INSTANCE.byId(breed); }

        public boolean owns(String breed) { return stable.contains(breed.isEmpty() ? "own" : breed); }
    }

    private final Map<UUID, Map<String, Companion>> all = new HashMap<>();

    public static RetinueState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RetinueState::new, RetinueState::load, null), NAME);
    }

    public Collection<Companion> of(UUID owner) { return List.copyOf(all.getOrDefault(owner, Map.of()).values()); }

    public Companion of(UUID owner, String id) { return all.getOrDefault(owner, Map.of()).get(id); }

    public List<Companion> everybody() { return all.values().stream().flatMap(m -> m.values().stream()).toList(); }

    public Companion add(UUID owner, String id) {
        Companion c = new Companion(owner, id);
        all.computeIfAbsent(owner, k -> new LinkedHashMap<>()).put(id, c);
        setDirty();
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Companion c : everybody()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("owner", c.owner);
            t.putString("id", c.id);
            t.putString("name", c.name);
            t.putString("color", c.color);
            if (!c.legend.isEmpty()) t.putString("legend", c.legend);
            if (!c.past.isEmpty()) t.putString("past", c.past);
            if (!c.face.isEmpty()) t.putString("face", c.face);
            t.putDouble("xp", c.xp);
            CompoundTag r = new CompoundTag();
            c.ranks.forEach(r::putInt);
            t.put("ranks", r);
            t.put("body", c.body);
            t.putInt("generation", c.generation);
            if (c.live != null) t.putUUID("live", c.live);
            if (c.mount != null) t.putUUID("mount", c.mount);
            t.putBoolean("follow", c.follow);
            t.putLong("wounded", c.woundedAt);
            t.putLong("healed", c.healedAt);
            if (c.place != null) t.putLong("place", c.place.asLong());
            t.putString("placeName", c.placeName);
            if (!c.breed.isEmpty()) t.putString("breed", c.breed);
            if (!c.stable.isEmpty()) t.put("stable", c.stable);
            if (c.used > 0) t.putLong("used", c.used);
            l.add(t);
        }
        tag.put("companions", l);
        return tag;
    }

    private static RetinueState load(CompoundTag tag, HolderLookup.Provider registries) {
        RetinueState s = new RetinueState();
        for (Tag e : tag.getList("companions", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Companion c = s.add(t.getUUID("owner"), t.getString("id"));
            c.name = t.getString("name");
            c.color = t.getString("color");
            c.legend = t.getString("legend");
            c.past = t.getString("past");
            c.face = t.getString("face");
            c.xp = t.getDouble("xp");
            CompoundTag r = t.getCompound("ranks");
            for (String k : r.getAllKeys()) c.ranks.put(k, r.getInt(k));
            c.body = t.getCompound("body");
            c.generation = t.getInt("generation");
            c.live = t.hasUUID("live") ? t.getUUID("live") : null;
            c.mount = t.hasUUID("mount") ? t.getUUID("mount") : null;
            c.follow = t.getBoolean("follow");
            c.woundedAt = t.getLong("wounded");
            c.healedAt = t.getLong("healed");
            c.place = t.contains("place") ? BlockPos.of(t.getLong("place")) : null;
            c.placeName = t.getString("placeName");
            c.breed = t.getString("breed");
            c.stable = t.getCompound("stable");
            c.used = t.getLong("used");
        }
        s.setDirty(false);
        return s;
    }
}
