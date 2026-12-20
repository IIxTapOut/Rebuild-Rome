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

    /** A reserved plot of the masterplan. builtLevel 0 = not built yet. */
    public record PlotState(Rect footprint, String blueprintId, int rotation, int builtLevel, boolean landmark) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("r", new int[]{footprint.minX(), footprint.minZ(), footprint.maxX(), footprint.maxZ()});
            t.putString("bp", blueprintId);
            t.putInt("rot", rotation);
            t.putInt("lvl", builtLevel);
            t.putBoolean("lm", landmark);
            return t;
        }

        static PlotState load(CompoundTag t) {
            int[] r = t.getIntArray("r");
            return new PlotState(new Rect(r[0], r[1], r[2], r[3]), t.getString("bp"), t.getInt("rot"), t.getInt("lvl"), t.getBoolean("lm"));
        }
    }

    public static final int DATA_VERSION = 1;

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
        return t;
    }

    public static SettlementState load(CompoundTag t) {
        SettlementState s = new SettlementState(t.getUUID("id"), t.getString("culture"), t.getString("name"),
                NbtUtils.readBlockPos(t, "center").orElse(BlockPos.ZERO), NbtUtils.readBlockPos(t, "origin").orElse(BlockPos.ZERO),
                t.getInt("tier"), t.contains("faction") ? t.getString("faction") : null, t.getLong("founded"));
        ListTag list = t.getList("plots", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) s.plots.add(PlotState.load(list.getCompound(i)));
        return s;
    }
}
