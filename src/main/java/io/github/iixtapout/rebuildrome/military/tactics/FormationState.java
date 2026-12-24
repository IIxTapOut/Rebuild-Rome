package io.github.iixtapout.rebuildrome.military.tactics;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** All formations of a dimension. Only the player's are saved; AI commanders form up again when they see an enemy. */
public final class FormationState extends SavedData {
    private static final String NAME = "rebuildrome_formations";
    private final Map<UUID, Formation> formations = new LinkedHashMap<>();
    private final Map<UUID, Formation> byMan = new HashMap<>();

    public static FormationState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(FormationState::new, FormationState::load), NAME);
    }

    public Collection<Formation> all() {
        return List.copyOf(formations.values());
    }

    public Formation of(UUID man) {
        return byMan.get(man);
    }

    /** The formation of the player's foot soldiers, or null. */
    public Formation ownedBy(UUID player) { return ownedBy(player, false); }

    /** The formation of the player's foot soldiers or of his riders, or null. */
    public Formation ownedBy(UUID player, boolean mounted) {
        for (Formation f : formations.values()) if (player.equals(f.owner) && f.mounted == mounted) return f;
        return null;
    }

    void add(Formation f) {
        formations.put(f.id, f);
        for (UUID u : f.men) byMan.put(u, f);
        setDirty();
    }

    void remove(Formation f) {
        formations.remove(f.id);
        for (UUID u : f.men) byMan.remove(u, f);
        setDirty();
    }

    /** A man joins a formation that is already in the field. */
    void addMan(Formation f, UUID man) {
        if (!f.men.contains(man)) f.men.add(man);
        byMan.put(man, f);
        f.dirtyLayout = true;
        setDirty();
    }

    void removeMan(Formation f, UUID man) {
        f.men.remove(man);
        f.support.remove(man);
        f.places.remove(man);
        f.kinds.remove(man);
        byMan.remove(man, f);
        f.dirtyLayout = true;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Formation f : formations.values()) if (f.owner != null) l.add(f.save());
        tag.put("formations", l);
        return tag;
    }

    private static FormationState load(CompoundTag tag, HolderLookup.Provider registries) {
        FormationState s = new FormationState();
        for (Tag t : new ArrayList<>(tag.getList("formations", Tag.TAG_COMPOUND))) s.add(Formation.load((CompoundTag) t));
        return s;
    }
}
