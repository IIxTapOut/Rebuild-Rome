package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** The city plans of a level, one per groma. */
public final class CityState extends SavedData {
    private static final String NAME = "rebuildrome_cities";

    /** What became of a lot. */
    public enum Lot {
        /** Reserved, its tier has not come or nobody ordered it yet. */
        OPEN,
        /** A team is at work on it, or it waits for one. */
        ORDERED,
        BUILT,
        /** The player keeps this place free, or has called off the order. */
        CLOSED,
        /** No longer used (old worlds). */
        WAITING
    }

    public static final class City {
        /** Where the groma stands; the crossing of the main streets lies nearby. */
        public final BlockPos groma;
        /** World column of map column (0,0). */
        public final int x0, z0;
        public CityPlan plan;
        /** Colony the city belongs to, −1 as long as there is none. */
        public int colony = -1;
        public int radius, variant;
        /** Highest tier whose streets and sites are laid out; −1 = the plan is still a proposal. */
        public int opened = -1;
        public boolean wall;
        /** Works under way (repeated after a restart). */
        public boolean working;
        /** The town builds by itself, one lot after the other, then the next levels, as long as its own store is enough. */
        public boolean auto;
        /** The first houses have been ordered. */
        public boolean started;
        /** The land when it was surveyed, for the map (see {@link LandSurvey#picture}). */
        public byte[] ground = new byte[0];
        public final Map<Integer, Lot> lots = new HashMap<>();
        /** Whose city it is: the player's own is Roman, the others are capitals of foreign kings (see {@link #settlement}). */
        public String people = CityCatalog.ROMAN;
        /** The settlement behind a foreign capital, or null. */
        public java.util.UUID settlement;
        /** The wall stands; later rings leave it alone. */
        public boolean walled;
        /** Up to this ring the free ground has been planted. */
        int greened = -1;
        /** Lots that are still free and planted for the time being (see {@link LotGreen}). */
        public final java.util.Set<Integer> green = new java.util.TreeSet<>();
        /** Lots nothing can be planted on; looked at again after a restart. */
        final java.util.Set<Integer> bare = new java.util.HashSet<>();
        /** Ground level of every column the works have shaped ({@link #NONE} elsewhere): how the city knows its own streets again. */
        short[] laid;
        byte[] packed;

        static final short NONE = Short.MIN_VALUE;

        public City(BlockPos groma, int x0, int z0, CityPlan plan) {
            this.groma = groma;
            this.x0 = x0;
            this.z0 = z0;
            this.plan = plan;
        }

        public boolean foreign() { return !people.equals(CityCatalog.ROMAN); }

        public Lot lot(int i) { return lots.getOrDefault(i, Lot.OPEN); }

        public boolean contains(BlockPos p) { return p.getX() >= x0 && p.getZ() >= z0 && p.getX() < x0 + plan.w && p.getZ() < z0 + plan.d; }

        /** Ground of a lot: the block a building's floor replaces. */
        public BlockPos ground(int i) {
            var l = plan.lots.get(i);
            return new BlockPos(x0 + l.rect().minX(), l.level(), z0 + l.rect().minZ());
        }
    }

    private final List<City> cities = new ArrayList<>();

    public static CityState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CityState::new, CityState::load, null), NAME);
    }

    public List<City> cities() { return cities; }

    public City at(BlockPos groma) { return cities.stream().filter(c -> c.groma.equals(groma)).findFirst().orElse(null); }

    public City of(int colony) { return colony < 0 ? null : cities.stream().filter(c -> c.colony == colony && c.opened >= 0).findFirst().orElse(null); }

    /** The city plan of a foreign capital. */
    public City of(java.util.UUID settlement) { return cities.stream().filter(c -> settlement.equals(c.settlement)).findFirst().orElse(null); }

    public void put(City c) {
        cities.removeIf(o -> o.groma.equals(c.groma));
        cities.add(c);
        setDirty();
    }

    public void remove(City c) { if (cities.remove(c)) setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (City c : cities) {
            CompoundTag t = new CompoundTag();
            t.putLong("groma", c.groma.asLong());
            t.putInt("x0", c.x0);
            t.putInt("z0", c.z0);
            t.putInt("colony", c.colony);
            t.putInt("radius", c.radius);
            t.putInt("variant", c.variant);
            t.putInt("opened", c.opened);
            t.putBoolean("wall", c.wall);
            t.putBoolean("working", c.working);
            t.putBoolean("auto", c.auto);
            t.putBoolean("started", c.started);
            t.putByteArray("ground", c.ground);
            t.putBoolean("walled", c.walled);
            if (c.foreign()) t.putString("people", c.people);
            if (c.settlement != null) t.putUUID("settlement", c.settlement);
            t.putInt("greened", c.greened);
            t.putIntArray("green", c.green.stream().mapToInt(Integer::intValue).toArray());
            if (c.laid != null) t.putByteArray("laid", pack(c.laid));
            int[] lots = new int[c.lots.size() * 2];
            int k = 0;
            for (var e : c.lots.entrySet()) { lots[k++] = e.getKey(); lots[k++] = e.getValue().ordinal(); }
            t.putIntArray("lots", lots);
            try {
                if (c.packed == null) c.packed = pack(c.plan);       // plans rarely change, but are large
                t.putByteArray("plan", c.packed);
            } catch (IOException e) {
                RebuildRome.LOGGER.error("City plan could not be saved", e);
            }
            l.add(t);
        }
        tag.put("cities", l);
        return tag;
    }

    /** To be called after a change to the plan itself. */
    public void changed(City c) {
        c.packed = null;
        setDirty();
    }

    private static byte[] pack(short[] v) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(b))) {
            for (short s : v) o.writeShort(s);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return b.toByteArray();
    }

    private static short[] shorts(byte[] b, int n) throws IOException {
        short[] v = new short[n];
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(b)))) { for (int i = 0; i < n; i++) v[i] = in.readShort(); }
        return v;
    }

    static byte[] pack(CityPlan p) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(b))) { p.write(o); }
        return b.toByteArray();
    }

    static CityPlan unpack(byte[] b) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(b)))) { return CityPlan.read(in); }
    }

    static CityState load(CompoundTag tag, HolderLookup.Provider registries) {
        CityState s = new CityState();
        for (Tag e : tag.getList("cities", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            try {
                City c = new City(BlockPos.of(t.getLong("groma")), t.getInt("x0"), t.getInt("z0"), unpack(t.getByteArray("plan")));
                c.colony = t.getInt("colony");
                c.radius = t.getInt("radius");
                c.variant = t.getInt("variant");
                c.opened = t.getInt("opened");
                c.wall = t.getBoolean("wall");
                c.working = t.getBoolean("working");
                c.auto = t.getBoolean("auto");
                c.started = t.getBoolean("started");
                c.ground = t.getByteArray("ground");
                c.walled = t.getBoolean("walled");
                if (t.contains("people")) c.people = t.getString("people");
                if (t.hasUUID("settlement")) c.settlement = t.getUUID("settlement");
                c.greened = t.getInt("greened");
                for (int i : t.getIntArray("green")) c.green.add(i);
                if (t.contains("laid")) c.laid = shorts(t.getByteArray("laid"), c.plan.w * c.plan.d);
                int[] lots = t.getIntArray("lots");
                for (int k = 0; k + 1 < lots.length; k += 2) c.lots.put(lots[k], Lot.values()[lots[k + 1]]);
                s.cities.add(c);
            } catch (IOException | RuntimeException ex) {
                RebuildRome.LOGGER.error("City plan could not be read", ex);
            }
        }
        return s;
    }
}
