package io.github.iixtapout.rebuildrome.diplomacy.province;

import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Tax;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Watch;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Work;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** How the towns the players have conquered are governed. */
public final class ProvinceState extends SavedData {
    private static final String NAME = "rebuildrome_provinces";

    public static final class Province {
        /** The realm it belonged to before; what it goes back to if it breaks away. */
        public String former = "";
        public Tax tax = Tax.USUAL;
        public Watch watch = Watch.NONE;
        public Figure governor;
        /** Day the governor came. */
        public long since, conquered;
        public double unrest = ProvinceRules.START, loyalty;
        /** Taxes come as goods of the country into the trading house instead of coins; what is left of a load. */
        public boolean kind;
        public double rest;
        public final Set<Work> works = ProvinceRules.none();
        /** Being built: until which day. */
        public final Map<Work, Long> building = new EnumMap<>(Work.class);
        /** Where the buildings stand; those that are not in here yet are set when somebody comes near. */
        public final Map<Work, BlockPos> stands = new EnumMap<>(Work.class);
        /** Buildings in {@link #stands} that are not finished: quarter turns and floor (MIN_VALUE = not begun); {@code raising} = by this session. */
        public final Map<Work, int[]> half = new EnumMap<>(Work.class);
        public final java.util.Set<Work> raising = java.util.EnumSet.noneOf(Work.class);
        /** The day the last word about it was sent. */
        public long told = -99;

        CompoundTag save() {
            CompoundTag t = new CompoundTag(), b = new CompoundTag(), s = new CompoundTag();
            t.putString("former", former);
            t.putString("tax", tax.id());
            t.putString("watch", watch.id());
            if (governor != null) t.putString("governor", governor.id());
            t.putLong("since", since);
            t.putLong("conquered", conquered);
            t.putDouble("unrest", unrest);
            t.putDouble("loyalty", loyalty);
            t.putBoolean("kind", kind);
            t.putDouble("rest", rest);
            t.putString("works", String.join(",", works.stream().map(Work::id).toList()));
            building.forEach((w, d) -> b.putLong(w.id(), d));
            stands.forEach((w, at) -> s.putLong(w.id(), at.asLong()));
            t.put("building", b);
            t.put("stands", s);
            CompoundTag h = new CompoundTag();
            half.forEach((w, f) -> h.putIntArray(w.id(), f));
            t.put("half", h);
            t.putLong("told", told);
            return t;
        }

        static Province load(CompoundTag t) {
            Province p = new Province();
            p.former = t.getString("former");
            p.tax = Tax.of(t.getString("tax"));
            p.watch = Watch.of(t.getString("watch"));
            p.governor = Figure.of(t.getString("governor"));
            p.since = t.getLong("since");
            p.conquered = t.getLong("conquered");
            p.unrest = t.getDouble("unrest");
            p.loyalty = t.getDouble("loyalty");
            p.kind = t.getBoolean("kind");
            p.rest = t.getDouble("rest");
            for (String w : t.getString("works").split(",")) if (Work.of(w) != null) p.works.add(Work.of(w));
            CompoundTag b = t.getCompound("building"), s = t.getCompound("stands");
            for (String w : b.getAllKeys()) if (Work.of(w) != null) p.building.put(Work.of(w), b.getLong(w));
            for (String w : s.getAllKeys()) if (Work.of(w) != null) p.stands.put(Work.of(w), BlockPos.of(s.getLong(w)));
            CompoundTag h = t.getCompound("half");
            for (String w : h.getAllKeys()) if (Work.of(w) != null && h.getIntArray(w).length == 2) p.half.put(Work.of(w), h.getIntArray(w));
            p.told = t.getLong("told");
            return p;
        }
    }

    private final Map<UUID, Province> provinces = new HashMap<>();

    public static ProvinceState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ProvinceState::new, ProvinceState::load, null), NAME);
    }

    public Province of(UUID town) { return provinces.computeIfAbsent(town, k -> new Province()); }

    public Province known(UUID town) { return provinces.get(town); }

    public void remove(UUID town) { if (provinces.remove(town) != null) setDirty(); }

    public Map<UUID, Province> all() { return provinces; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        provinces.forEach((id, p) -> all.put(id.toString(), p.save()));
        tag.put("provinces", all);
        return tag;
    }

    public static ProvinceState load(CompoundTag tag, HolderLookup.Provider registries) {
        ProvinceState s = new ProvinceState();
        CompoundTag all = tag.getCompound("provinces");
        for (String id : all.getAllKeys()) s.provinces.put(UUID.fromString(id), Province.load(all.getCompound(id)));
        return s;
    }
}
