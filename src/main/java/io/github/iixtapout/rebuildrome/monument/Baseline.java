package io.github.iixtapout.rebuildrome.monument;

import net.minecraft.nbt.CompoundTag;

/**
 * How well a building fitted its blueprint when it was last measured, and which version of the blueprint that was. A new
 * version of the mod may redraw a building; what the player has already built then fits badly without being damaged.
 * So a building is only lost when it falls well below its own earlier value.
 */
public record Baseline(int print, double share) {
    /** Share of the earlier value that has to remain, and what a redrawn building must show at least to be one. */
    static final double REMAINS = 0.6, TRACE = 0.15;

    /** Compares today's measurement with the last one ({@code last} may be null). Returns the new baseline, or null if the building is gone. */
    public static Baseline check(Baseline last, int print, double share) {
        if (last == null || last.print != print) return share < TRACE ? null : new Baseline(print, share);
        if (share < last.share * REMAINS) return null;
        return share > last.share ? new Baseline(print, share) : last;
    }

    CompoundTag save(CompoundTag t) {
        t.putInt("print", print);
        t.putDouble("share", share);
        return t;
    }

    static Baseline load(CompoundTag t) {
        return t.contains("share") ? new Baseline(t.getInt("print"), t.getDouble("share")) : null;
    }
}
