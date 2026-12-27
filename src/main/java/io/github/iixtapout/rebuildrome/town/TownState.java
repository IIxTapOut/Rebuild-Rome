package io.github.iixtapout.rebuildrome.town;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The towns of the players in a level: who lives there, what stands and what is being built. Their goods lie in the storehouse ({@code industry/}). */
public final class TownState extends SavedData {
    private static final String NAME = "rebuildrome_towns";

    /** A building that stands. {@code path} = blueprint in the pack without level; {@code folder} = the pack below {@code blueprints/}. */
    public static final class House {
        public String folder, path;
        /** 1 for buildings without levels. */
        public int level;
        public boolean leveled;
        public final BlockPos anchor;
        public int turns;
        /** Corners of its ground, {@code low.getY()} = its floor. */
        public BlockPos low, high;

        public House(String folder, String path, int level, boolean leveled, BlockPos anchor, int turns, BlockPos low, BlockPos high) {
            this.folder = folder;
            this.path = path;
            this.level = level;
            this.leveled = leveled;
            this.anchor = anchor;
            this.turns = turns;
            this.low = low;
            this.high = high;
        }

        public TownBuilding kind() { return TownBuilding.Registry.INSTANCE.of(path); }

        /** What other systems call it: its role, or the last part of its path. */
        public String role() { return kind().role().isEmpty() ? path.substring(path.lastIndexOf('/') + 1) : kind().role(); }

        /** Blueprint below {@code blueprints/} without its ending. */
        public String blueprint(int lv) { return folder + "/" + path + (leveled ? lv : ""); }
    }

    /** A building site: a new house, or the next level of one that stands. */
    public static final class Site {
        public final House house;
        /** Level it will have. */
        public final int level;
        /** Seconds it takes, and seconds worked. */
        public double needs, done;
        public TownRules.Cost paid = TownRules.Cost.FREE;
        /** Coins given for goods that were missing. */
        public int bought;
        /** What grew here has been cleared away. */
        boolean cleared;
        /** Its ground still has to be levelled (buildings set by hand). */
        public boolean rough;
        io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.Ticket earth;
        /** Cells of the blueprint set so far. */
        int cursor;
        /** Runs while the game does, not saved. */
        Construction work;

        public Site(House house, int level, double needs) {
            this.house = house;
            this.level = level;
            this.needs = needs;
        }

        public boolean upgrade() { return house.level > 0; }
    }

    public static final class Town {
        public final int id;
        public String name;
        public UUID owner;
        public final Set<UUID> friends = new HashSet<>();
        public BlockPos center;
        /** Land that belongs to it, in blocks. */
        public int x0, z0, x1, z1;
        public double people;
        /** Until this day everybody is in a festive mood. */
        public long festive = -1;
        /** Day the last taxes were paid. */
        public long taxed = -1;
        /** Better builders, taught by a master (0–1). */
        public double lessons;
        public final List<House> houses = new ArrayList<>();
        public final List<Site> sites = new ArrayList<>();

        public Town(int id, String name, UUID owner, BlockPos center, int radius) {
            this.id = id;
            this.name = name;
            this.owner = owner;
            this.center = center;
            x0 = center.getX() - radius;
            z0 = center.getZ() - radius;
            x1 = center.getX() + radius;
            z1 = center.getZ() + radius;
        }

        public boolean contains(BlockPos p) { return p.getX() >= x0 && p.getX() <= x1 && p.getZ() >= z0 && p.getZ() <= z1; }

        public void include(int ax, int az, int bx, int bz) {
            x0 = Math.min(x0, ax);
            z0 = Math.min(z0, az);
            x1 = Math.max(x1, bx);
            z1 = Math.max(z1, bz);
        }

        public House at(BlockPos anchor) { return houses.stream().filter(h -> h.anchor.equals(anchor)).findFirst().orElse(null); }

        public Site site(BlockPos anchor) { return sites.stream().filter(s -> s.house.anchor.equals(anchor)).findFirst().orElse(null); }

        /** Highest level of a building with this role, 0 = none. */
        public int level(String role) { return houses.stream().filter(h -> h.role().equals(role)).mapToInt(h -> h.level).max().orElse(0); }
    }

    private final List<Town> towns = new ArrayList<>();
    private int last;

    public static TownState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(TownState::new, TownState::load, null), NAME);
    }

    public List<Town> towns() { return towns; }

    public Town of(int id) { return towns.stream().filter(t -> t.id == id).findFirst().orElse(null); }

    public Town add(String name, UUID owner, BlockPos center, int radius) {
        Town t = new Town(++last, name, owner, center, radius);
        towns.add(t);
        setDirty();
        return t;
    }

    /** What would be read from the disk. */
    public static TownState copyForTest(TownState s, HolderLookup.Provider registries) { return load(s.save(new CompoundTag(), registries), registries); }

    public void remove(int id) { if (towns.removeIf(t -> t.id == id)) setDirty(); }

    private static CompoundTag write(House h) {
        CompoundTag t = new CompoundTag();
        t.putString("folder", h.folder);
        t.putString("path", h.path);
        t.putInt("level", h.level);
        t.putBoolean("leveled", h.leveled);
        t.putLong("anchor", h.anchor.asLong());
        t.putInt("turns", h.turns);
        t.putLong("low", h.low.asLong());
        t.putLong("high", h.high.asLong());
        return t;
    }

    private static House house(CompoundTag t) {
        return new House(t.getString("folder"), t.getString("path"), t.getInt("level"), t.getBoolean("leveled"), BlockPos.of(t.getLong("anchor")), t.getInt("turns"),
                BlockPos.of(t.getLong("low")), BlockPos.of(t.getLong("high")));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Town t : towns) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", t.id);
            c.putString("name", t.name);
            if (t.owner != null) c.putUUID("owner", t.owner);
            ListTag f = new ListTag();
            t.friends.forEach(u -> f.add(net.minecraft.nbt.NbtUtils.createUUID(u)));
            c.put("friends", f);
            c.putLong("center", t.center.asLong());
            c.putIntArray("land", new int[]{t.x0, t.z0, t.x1, t.z1});
            c.putDouble("people", t.people);
            c.putLong("festive", t.festive);
            c.putLong("taxed", t.taxed);
            c.putDouble("lessons", t.lessons);
            ListTag h = new ListTag(), s = new ListTag();
            t.houses.forEach(x -> h.add(write(x)));
            for (Site x : t.sites) {
                CompoundTag n = x.upgrade() ? new CompoundTag() : write(x.house);
                n.putLong("at", x.house.anchor.asLong());
                n.putInt("to", x.level);
                n.putDouble("needs", x.needs);
                n.putDouble("done", x.done);
                n.putInt("cursor", x.cursor);
                n.putIntArray("paid", new int[]{x.paid.wood(), x.paid.stone(), x.paid.brick(), x.paid.marble(), x.paid.coins(), x.paid.blocks()});
                n.putInt("bought", x.bought);
                n.putBoolean("rough", x.rough);
                s.add(n);
            }
            c.put("houses", h);
            c.put("sites", s);
            l.add(c);
        }
        tag.put("towns", l);
        tag.putInt("last", last);
        return tag;
    }

    private static TownState load(CompoundTag tag, HolderLookup.Provider registries) {
        TownState st = new TownState();
        st.last = tag.getInt("last");
        for (Tag e : tag.getList("towns", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            Town t = new Town(c.getInt("id"), c.getString("name"), c.hasUUID("owner") ? c.getUUID("owner") : null, BlockPos.of(c.getLong("center")), 0);
            for (Tag u : c.getList("friends", Tag.TAG_INT_ARRAY)) t.friends.add(net.minecraft.nbt.NbtUtils.loadUUID(u));
            int[] land = c.getIntArray("land");
            if (land.length == 4) { t.x0 = land[0]; t.z0 = land[1]; t.x1 = land[2]; t.z1 = land[3]; }
            t.people = c.getDouble("people");
            t.festive = c.getLong("festive");
            t.taxed = c.getLong("taxed");
            t.lessons = c.getDouble("lessons");
            for (Tag h : c.getList("houses", Tag.TAG_COMPOUND)) t.houses.add(house((CompoundTag) h));
            for (Tag q : c.getList("sites", Tag.TAG_COMPOUND)) {
                CompoundTag n = (CompoundTag) q;
                House h = t.at(BlockPos.of(n.getLong("at")));
                if (h == null && n.contains("path")) h = house(n);
                if (h == null) continue;
                Site s = new Site(h, n.getInt("to"), n.getDouble("needs"));
                s.done = n.getDouble("done");
                s.cursor = n.getInt("cursor");
                int[] p = n.getIntArray("paid");
                if (p.length == 6) s.paid = new TownRules.Cost(p[0], p[1], p[2], p[3], p[4], p[5]);
                s.bought = n.getInt("bought");
                s.rough = n.getBoolean("rough");
                t.sites.add(s);
            }
            st.towns.add(t);
        }
        return st;
    }
}
