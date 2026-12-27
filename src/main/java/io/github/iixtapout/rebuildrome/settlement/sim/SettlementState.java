package io.github.iixtapout.rebuildrome.settlement.sim;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Persistent state of one settlement (AI or later also player provinces).
 * The masterplan is stored as plot rectangles (not block lists) to keep SavedData small (ADR-0004).
 */
public final class SettlementState {

    /**
     * A reserved plot of the masterplan. builtLevel 0 = not built yet; ring = growth tier of its position;
     * floor = world y of the building's ground layer ({@link #UNKNOWN_FLOOR} until built), needed for upgrades.
     */
    public record PlotState(Rect footprint, String blueprintId, int rotation, int builtLevel, boolean landmark, int ring, int floor) {
        public static final int UNKNOWN_FLOOR = Integer.MIN_VALUE;

        public PlotState(Rect footprint, String blueprintId, int rotation, int builtLevel, boolean landmark, int ring) {
            this(footprint, blueprintId, rotation, builtLevel, landmark, ring, UNKNOWN_FLOOR);
        }

        public PlotState withBuilt(int rotation, int level, int floor) {
            return new PlotState(footprint, blueprintId, rotation, level, landmark, ring, floor);
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("r", new int[]{footprint.minX(), footprint.minZ(), footprint.maxX(), footprint.maxZ()});
            t.putString("bp", blueprintId);
            t.putInt("rot", rotation);
            t.putInt("lvl", builtLevel);
            t.putBoolean("lm", landmark);
            t.putInt("ring", ring);
            if (floor != UNKNOWN_FLOOR) t.putInt("floor", floor);
            return t;
        }

        static PlotState load(CompoundTag t) {
            int[] r = t.getIntArray("r");
            return new PlotState(new Rect(r[0], r[1], r[2], r[3]), t.getString("bp"), t.getInt("rot"), t.getInt("lvl"), t.getBoolean("lm"),
                    t.contains("ring") ? t.getInt("ring") : 1, t.contains("floor") ? t.getInt("floor") : UNKNOWN_FLOOR);
        }
    }

    /** 2: building work that was under way when the world was left is written down ({@link Works}). */
    public static final int DATA_VERSION = 2;

    /**
     * Building work under way: what has not been finished yet, so that it goes on where it stopped when the world is
     * left in the middle of it. Written by the building jobs, null when everything stands.
     */
    public static final class Works {
        /** The settlement is being founded (else: it grows). */
        public final boolean founding;
        /** What the garrison was drawn with. */
        public final long seed;
        /** Plots that are not finished, with the floor their house was begun on ({@link PlotState#UNKNOWN_FLOOR} = not begun). */
        public final java.util.TreeMap<Integer, Integer> open = new java.util.TreeMap<>();
        /** Steps after the houses that are done: streets, banks, walls, gates … */
        public int step;
        public int plaza = PlotState.UNKNOWN_FLOOR;
        public boolean paved;
        /** From a world that knew nothing of this yet: what stands has to be looked for first. */
        public boolean unsure;
        /** Somebody works on it in this session. */
        public transient boolean running;
        transient SettlementState owner;

        public Works(boolean founding, long seed) {
            this.founding = founding;
            this.seed = seed;
        }

        /** House {@code plot} stands. */
        public void finished(int plot, int rotation, int level, int floor) {
            open.remove(plot);
            if (owner != null && plot >= 0 && plot < owner.plots.size()) owner.plots.set(plot, owner.plots.get(plot).withBuilt(rotation, Math.max(1, level), floor));
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putBoolean("founding", founding);
            t.putLong("seed", seed);
            t.putIntArray("open", open.keySet().stream().toList());
            t.putIntArray("floors", open.values().stream().toList());
            t.putInt("step", step);
            t.putInt("plaza", plaza);
            t.putBoolean("paved", paved);
            t.putBoolean("unsure", unsure);
            return t;
        }

        static Works load(CompoundTag t) {
            Works w = new Works(t.getBoolean("founding"), t.getLong("seed"));
            int[] o = t.getIntArray("open"), f = t.getIntArray("floors");
            for (int i = 0; i < Math.min(o.length, f.length); i++) w.open.put(o[i], f[i]);
            w.step = t.getInt("step");
            w.plaza = t.getInt("plaza");
            w.paved = t.getBoolean("paved");
            w.unsure = t.getBoolean("unsure");
            return w;
        }
    }

    private Works works;

    /** Building work that is not finished; null = everything stands. */
    public Works works() { return works; }

    public void setWorks(Works w) {
        works = w;
        if (w != null) w.owner = this;
    }

    private final UUID id;
    private final String culture;
    private final String name;
    private final BlockPos center;
    /** World position of grid cell (0,0) of the masterplan (plot rectangles are relative to it). */
    private final BlockPos planOrigin;
    private int tier;
    private String factionId;
    private final long foundedGameTime;
    private final List<PlotState> plots = new ArrayList<>();
    /** Growth: prosperity towards the next tier, last time growth was evaluated, tier the buildings are built for. */
    private double prosperity;
    private long lastGrowthTick = -1;
    private int builtTier;
    /** Day of the last battle lost at home (−1 = never or long healed), last time the garrison was filled up. */
    private long lastDefeat = -1, lastMuster = -1;
    /** Street mask of the masterplan (grid w × d), needed to re-level streets after an expansion; null for old saves. */
    private int gridWidth, gridDepth;
    private java.util.BitSet roads;
    /** The seat of its people's king: a planned city (see package capital), stronger than any other town. */
    private boolean capital;
    /** Plaza / village green of the masterplan (grid coordinates); null for old saves (= default agora square). */
    private Rect plaza;

    public SettlementState(UUID id, String culture, String name, BlockPos center, BlockPos planOrigin, int tier,
                           String factionId, long foundedGameTime) {
        this.id = id;
        this.culture = culture;
        this.name = name;
        this.center = center;
        this.planOrigin = planOrigin;
        this.tier = tier;
        this.factionId = factionId;
        this.foundedGameTime = foundedGameTime;
        this.builtTier = tier;
    }

    public UUID id() { return id; }
    public String culture() { return culture; }
    public String name() { return name; }
    public BlockPos center() { return center; }
    public BlockPos planOrigin() { return planOrigin; }
    public int tier() { return tier; }
    public void setTier(int tier) { this.tier = tier; }
    public String factionId() { return factionId; }
    public void setFactionId(String factionId) { this.factionId = factionId; }
    public long foundedGameTime() { return foundedGameTime; }
    public List<PlotState> plots() { return plots; }
    public double prosperity() { return prosperity; }
    public void setProsperity(double p) { this.prosperity = p; }
    public long lastGrowthTick() { return lastGrowthTick; }
    public void setLastGrowthTick(long t) { this.lastGrowthTick = t; }
    public int builtTier() { return builtTier; }
    public void setBuiltTier(int t) { this.builtTier = t; }
    public long lastDefeat() { return lastDefeat; }
    public void setLastDefeat(long day) { this.lastDefeat = day; }
    public long lastMuster() { return lastMuster; }
    public void setLastMuster(long t) { this.lastMuster = t; }
    public boolean capital() { return capital; }
    public void setCapital(boolean c) { this.capital = c; }
    /** A lesser city of the drawn world, planned like a capital. */
    private boolean town;
    public boolean town() { return town; }
    public void setTown(boolean t) { this.town = t; }
    /** Laid out by the city planner, complete from the beginning: it does not grow. */
    public boolean planned() { return capital || town; }
    /** What counts for soldiers, armies, spoils and tribute: the tier, and for a capital one more than the largest town has. */
    public int rank() { return capital ? io.github.iixtapout.rebuildrome.capital.CapitalRules.RANK : tier; }
    public Rect plaza() { return plaza; }
    public void setPlaza(Rect r) { this.plaza = r; }
    public int gridWidth() { return gridWidth; }
    public int gridDepth() { return gridDepth; }
    public java.util.BitSet roads() { return roads; }

    public void setRoads(int width, int depth, boolean[] mask) {
        gridWidth = width;
        gridDepth = depth;
        roads = new java.util.BitSet(mask.length);
        for (int i = 0; i < mask.length; i++) if (mask[i]) roads.set(i);
    }

    public boolean[] roadMask() {
        boolean[] m = new boolean[gridWidth * gridDepth];
        if (roads != null) for (int i = roads.nextSetBit(0); i >= 0; i = roads.nextSetBit(i + 1)) m[i] = true;
        return m;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("v", DATA_VERSION);
        t.putUUID("id", id);
        t.putString("culture", culture);
        t.putString("name", name);
        t.put("center", NbtUtils.writeBlockPos(center));
        t.put("origin", NbtUtils.writeBlockPos(planOrigin));
        t.putInt("tier", tier);
        if (factionId != null) t.putString("faction", factionId);
        t.putLong("founded", foundedGameTime);
        ListTag list = new ListTag();
        for (PlotState p : plots) list.add(p.save());
        t.put("plots", list);
        t.putDouble("prosperity", prosperity);
        t.putLong("lastGrowth", lastGrowthTick);
        if (lastDefeat >= 0) t.putLong("lastDefeat", lastDefeat);
        if (lastMuster >= 0) t.putLong("lastMuster", lastMuster);
        t.putInt("builtTier", builtTier);
        if (capital) t.putBoolean("capital", true);
        if (town) t.putBoolean("town", true);
        if (works != null) t.put("works", works.save());
        if (plaza != null) t.putIntArray("plaza", new int[]{plaza.minX(), plaza.minZ(), plaza.maxX(), plaza.maxZ()});
        if (roads != null) {
            t.putInt("gw", gridWidth);
            t.putInt("gd", gridDepth);
            t.putLongArray("roads", roads.toLongArray());
        }
        return t;
    }

    public static SettlementState load(CompoundTag t) {
        SettlementState s = new SettlementState(t.getUUID("id"), t.getString("culture"), t.getString("name"),
                NbtUtils.readBlockPos(t, "center").orElse(BlockPos.ZERO), NbtUtils.readBlockPos(t, "origin").orElse(BlockPos.ZERO),
                t.getInt("tier"), t.contains("faction") ? t.getString("faction") : null, t.getLong("founded"));
        ListTag list = t.getList("plots", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) s.plots.add(PlotState.load(list.getCompound(i)));
        s.prosperity = t.getDouble("prosperity");
        s.lastGrowthTick = t.contains("lastGrowth") ? t.getLong("lastGrowth") : -1;
        if (t.contains("lastDefeat")) s.lastDefeat = t.getLong("lastDefeat");
        if (t.contains("lastMuster")) s.lastMuster = t.getLong("lastMuster");
        s.capital = t.getBoolean("capital");
        s.town = t.getBoolean("town");
        s.builtTier = t.contains("builtTier") ? t.getInt("builtTier") : s.tier;
        if (t.contains("plaza")) {
            int[] r = t.getIntArray("plaza");
            s.plaza = new Rect(r[0], r[1], r[2], r[3]);
        }
        if (t.contains("roads")) {
            s.gridWidth = t.getInt("gw");
            s.gridDepth = t.getInt("gd");
            s.roads = java.util.BitSet.valueOf(t.getLongArray("roads"));
        }
        if (t.contains("works")) s.setWorks(Works.load(t.getCompound("works")));
        else if (t.getInt("v") < 2 && s.roads != null) s.setWorks(s.leftBehind());
        return s;
    }

    /** Worlds before version 2: floors are written down when the last block is laid, so a house without one was never finished. */
    private Works leftBehind() {
        if (planned()) return null;
        Works w = new Works(plots.stream().allMatch(p -> p.builtLevel() == 0 || p.floor() == PlotState.UNKNOWN_FLOOR), id.getLeastSignificantBits());
        for (int i = 0; i < plots.size(); i++)
            if (plots.get(i).builtLevel() > 0 && plots.get(i).floor() == PlotState.UNKNOWN_FLOOR) w.open.put(i, PlotState.UNKNOWN_FLOOR);
        w.unsure = true;
        return w.open.isEmpty() ? null : w;
    }
}
