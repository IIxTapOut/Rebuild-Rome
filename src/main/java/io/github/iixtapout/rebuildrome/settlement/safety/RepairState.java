package io.github.iixtapout.rebuildrome.settlement.safety;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Per level: blocks that explosions tore out of foreign settlements and that their people have to put back. */
public final class RepairState extends SavedData {
    private static final String NAME = "rebuildrome_repairs";
    /** Enough for a few creepers; a village that is shelled for hours is not restored endlessly. */
    private static final int MOST = 6000;

    public record Damage(BlockPos pos, BlockState state, CompoundTag tile) {
        /** Ground and walls first, from below; torches, doors and carpets when there is something to hold them. */
        int order() { return (state.canOcclude() ? 0 : state.blocksMotion() ? 4096 : 8192) + pos.getY(); }
    }

    static final class Site {
        final List<Damage> damage = new ArrayList<>();
        /** Game time from which work may go on. */
        long from;
        /** Not saved: the man at work and until when he is waited for. */
        UUID worker;
        long patience;
    }

    private final Map<UUID, Site> sites = new HashMap<>();

    public static RepairState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(RepairState::new, RepairState::load, null), NAME);
    }

    Set<UUID> settlements() { return Set.copyOf(sites.keySet()); }

    Site site(UUID settlement) { return sites.get(settlement); }

    public int open(UUID settlement) { return sites.containsKey(settlement) ? sites.get(settlement).damage.size() : 0; }

    void add(UUID settlement, List<Damage> more, long from) {
        Site s = sites.computeIfAbsent(settlement, k -> new Site());
        for (Damage d : more) if (s.damage.size() < MOST && s.damage.stream().noneMatch(o -> o.pos().equals(d.pos()))) s.damage.add(d);
        s.damage.sort(Comparator.comparingInt(Damage::order));
        s.from = Math.max(s.from, from);
        setDirty();
    }

    void done(UUID settlement, Damage d) {
        Site s = sites.get(settlement);
        if (s == null) return;
        s.damage.remove(d);
        if (s.damage.isEmpty()) sites.remove(settlement);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        sites.forEach((id, s) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putLong("from", s.from);
            ListTag b = new ListTag();
            for (Damage d : s.damage) {
                CompoundTag x = new CompoundTag();
                x.putLong("p", d.pos.asLong());
                x.put("s", NbtUtils.writeBlockState(d.state));
                if (d.tile != null) x.put("t", d.tile);
                b.add(x);
            }
            t.put("blocks", b);
            l.add(t);
        });
        tag.put("sites", l);
        return tag;
    }

    private static RepairState load(CompoundTag tag, HolderLookup.Provider registries) {
        RepairState r = new RepairState();
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag x : tag.getList("sites", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Site s = new Site();
            s.from = t.getLong("from");
            for (Tag y : t.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag b = (CompoundTag) y;
                s.damage.add(new Damage(BlockPos.of(b.getLong("p")), NbtUtils.readBlockState(blocks, b.getCompound("s")), b.contains("t") ? b.getCompound("t") : null));
            }
            r.sites.put(t.getUUID("id"), s);
        }
        return r;
    }
}
