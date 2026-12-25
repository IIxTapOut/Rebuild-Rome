package io.github.iixtapout.rebuildrome.rome.affairs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What every player has on his desk in Rome: the affair that waits for his decision, what he has promised, what is still to come. */
public final class AffairState extends SavedData {
    private static final String NAME = "rebuildrome_affairs";

    /** A deed he has promised, or gladiators he wants to catch: which option of which affair says what comes of it. */
    public static final class Pledge {
        public final Affair of;
        public final String option, deed;
        public final long until;
        /** For a hunt: where they were seen, how many, and who has already been met there. */
        public BlockPos at;
        public int men;
        public final List<UUID> foes = new ArrayList<>();

        Pledge(Affair of, String option, String deed, long until) { this.of = of; this.option = option; this.deed = deed; this.until = until; }
    }

    /** Something that comes by itself on a certain day. */
    public record Later(Affair affair, long day) {}

    public static final class Desk {
        public Affair now;
        /** Last day to decide. */
        public long until;
        /** The other people an affair is about. */
        public UUID realm;
        public String realmName = "";
        /** Day of the next affair; −1 = not planned yet. */
        public long next = -1;
        public final List<Affair> recent = new ArrayList<>();
        public final List<Pledge> pledges = new ArrayList<>();
        public final List<Later> later = new ArrayList<>();
    }

    private final Map<UUID, Desk> desks = new HashMap<>();
    /** Prices of Rome's merchants, in percent more or less, until that day. */
    int percent;
    long prices;

    public static AffairState get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(AffairState::new, AffairState::load, null), NAME);
    }

    public Desk of(UUID player) { return desks.computeIfAbsent(player, k -> new Desk()); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        desks.forEach((id, d) -> {
            CompoundTag t = new CompoundTag();
            if (d.now != null) t.putString("now", d.now.name());
            t.putLong("until", d.until);
            if (d.realm != null) t.putUUID("realm", d.realm);
            t.putString("realmName", d.realmName);
            t.putLong("next", d.next);
            t.putString("recent", String.join(",", d.recent.stream().map(Affair::name).toList()));
            ListTag p = new ListTag();
            for (Pledge q : d.pledges) {
                CompoundTag c = new CompoundTag();
                c.putString("of", q.of.name());
                c.putString("option", q.option);
                c.putString("deed", q.deed);
                c.putLong("until", q.until);
                if (q.at != null) c.putLong("at", q.at.asLong());
                c.putInt("men", q.men);
                ListTag f = new ListTag();
                q.foes.forEach(u -> f.add(NbtUtils.createUUID(u)));
                c.put("foes", f);
                p.add(c);
            }
            t.put("pledges", p);
            ListTag l = new ListTag();
            for (Later q : d.later) {
                CompoundTag c = new CompoundTag();
                c.putString("affair", q.affair.name());
                c.putLong("day", q.day);
                l.add(c);
            }
            t.put("later", l);
            all.put(id.toString(), t);
        });
        tag.put("desks", all);
        tag.putInt("percent", percent);
        tag.putLong("prices", prices);
        return tag;
    }

    private static Affair affair(String name) {
        for (Affair a : Affair.values()) if (a.name().equals(name)) return a;
        return null;
    }

    public static AffairState load(CompoundTag tag, HolderLookup.Provider registries) {
        AffairState s = new AffairState();
        CompoundTag all = tag.getCompound("desks");
        for (String id : all.getAllKeys()) {
            CompoundTag t = all.getCompound(id);
            Desk d = s.of(UUID.fromString(id));
            d.now = affair(t.getString("now"));
            d.until = t.getLong("until");
            d.realm = t.hasUUID("realm") ? t.getUUID("realm") : null;
            d.realmName = t.getString("realmName");
            d.next = t.getLong("next");
            for (String a : t.getString("recent").split(",")) if (affair(a) != null) d.recent.add(affair(a));
            for (Tag e : t.getList("pledges", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) e;
                Affair of = affair(c.getString("of"));
                if (of == null || of.option(c.getString("option")) == null) continue;
                Pledge q = new Pledge(of, c.getString("option"), c.getString("deed"), c.getLong("until"));
                if (c.contains("at")) q.at = BlockPos.of(c.getLong("at"));
                q.men = c.getInt("men");
                for (Tag f : c.getList("foes", Tag.TAG_INT_ARRAY)) q.foes.add(NbtUtils.loadUUID(f));
                d.pledges.add(q);
            }
            for (Tag e : t.getList("later", Tag.TAG_COMPOUND)) {
                Affair a = affair(((CompoundTag) e).getString("affair"));
                if (a != null) d.later.add(new Later(a, ((CompoundTag) e).getLong("day")));
            }
        }
        s.percent = tag.getInt("percent");
        s.prices = tag.getLong("prices");
        return s;
    }
}
