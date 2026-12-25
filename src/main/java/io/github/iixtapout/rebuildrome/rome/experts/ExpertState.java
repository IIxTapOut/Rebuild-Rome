package io.github.iixtapout.rebuildrome.rome.experts;

import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Mission;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Trait;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Who works for whom, who looks for work, and where the spies are. */
public final class ExpertState extends SavedData {
    private static final String NAME = "rebuildrome_experts";

    public static final class Expert {
        public final int id, face;
        public final Craft craft;
        public final Trait trait;
        public final String name;
        public int level, unpaid;
        /** Days of work since he learnt something last. */
        public double worked;
        /** What the spy is about: until when ({@code getDayTime}), where; he hides if there is no mission. */
        public Mission mission;
        public long back;
        public UUID target;
        public String where = "";

        public Expert(int id, Craft craft, Trait trait, String name, int level, int face) {
            this.id = id; this.craft = craft; this.trait = trait; this.name = name; this.level = level; this.face = face;
        }

        public boolean away() { return back > 0; }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putString("craft", craft.id());
            t.putString("trait", trait.id());
            t.putString("name", name);
            t.putInt("level", level);
            t.putInt("face", face);
            t.putInt("unpaid", unpaid);
            t.putDouble("worked", worked);
            t.putLong("back", back);
            t.putString("where", where);
            if (mission != null) t.putString("mission", mission.id());
            if (target != null) t.putUUID("target", target);
            return t;
        }

        static Expert load(CompoundTag t) {
            Craft c = Craft.of(t.getString("craft"));
            if (c == null) return null;
            Expert e = new Expert(t.getInt("id"), c, Trait.of(t.getString("trait")), t.getString("name"), ExpertRules.clamp(t.getInt("level")), t.getInt("face"));
            e.unpaid = t.getInt("unpaid");
            e.worked = t.getDouble("worked");
            e.back = t.getLong("back");
            e.where = t.getString("where");
            e.mission = Mission.of(t.getString("mission"));
            if (t.hasUUID("target")) e.target = t.getUUID("target");
            return e;
        }
    }

    public static final class Employer {
        public final List<Expert> staff = new ArrayList<>(), offers = new ArrayList<>();
        public long offered = -99;
        /** Cities he belongs to; kept because he is not always there to be asked. */
        public int[] colonies = {};

        public Expert of(Craft c) { return staff.stream().filter(e -> e.craft == c).findFirst().orElse(null); }
    }

    private final Map<UUID, Employer> employers = new HashMap<>();
    int next = 1;

    public static ExpertState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ExpertState::new, ExpertState::load, null), NAME);
    }

    public Employer of(UUID player) { return employers.computeIfAbsent(player, k -> new Employer()); }

    public Map<UUID, Employer> employers() { return employers; }

    private static ListTag list(List<Expert> all) {
        ListTag l = new ListTag();
        all.forEach(e -> l.add(e.save()));
        return l;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        employers.forEach((id, e) -> {
            CompoundTag t = new CompoundTag();
            t.put("staff", list(e.staff));
            t.put("offers", list(e.offers));
            t.putLong("offered", e.offered);
            t.putIntArray("colonies", e.colonies);
            all.put(id.toString(), t);
        });
        tag.put("employers", all);
        tag.putInt("next", next);
        return tag;
    }

    public static ExpertState load(CompoundTag tag, HolderLookup.Provider registries) {
        ExpertState s = new ExpertState();
        CompoundTag all = tag.getCompound("employers");
        for (String id : all.getAllKeys()) {
            CompoundTag t = all.getCompound(id);
            Employer e = s.of(UUID.fromString(id));
            for (Tag x : t.getList("staff", Tag.TAG_COMPOUND)) if (Expert.load((CompoundTag) x) instanceof Expert m) e.staff.add(m);
            for (Tag x : t.getList("offers", Tag.TAG_COMPOUND)) if (Expert.load((CompoundTag) x) instanceof Expert m) e.offers.add(m);
            e.offered = t.getLong("offered");
            e.colonies = t.getIntArray("colonies");
        }
        s.next = Math.max(1, tag.getInt("next"));
        return s;
    }
}
