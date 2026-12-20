package io.github.iixtapout.rebuildrome.terrain;

/**
 * Result of {@link TerrainFitter}: target ground height and kind of change for every grid column.
 * Applied to the world by TerrainApplier (M2).
 */
public final class TerrainPlan {
    public enum Kind {
        /** Column is left as is. */
        UNCHANGED,
        /** Inside footprint, natural fill (earth/stone) up to the floor. */
        FOUNDATION,
        /** Inside footprint, fill deeper than maxFill → culture podium / retaining wall. */
        PODIUM,
        /** Inside footprint, terrain removed down to the floor. */
        CUT,
        /** Inside footprint, already at floor level. */
        LEVEL,
        /** Transition slope around the footprint. */
        BLEND
    }

    private final HeightGrid original;
    private final int[] target;
    private final Kind[] kinds;
    private final int floorY;
    private final int blendWidth;
    private final boolean blendClamped;

    TerrainPlan(HeightGrid original, int[] target, Kind[] kinds, int floorY, int blendWidth, boolean blendClamped) {
        this.original = original;
        this.target = target;
        this.kinds = kinds;
        this.floorY = floorY;
        this.blendWidth = blendWidth;
        this.blendClamped = blendClamped;
    }

    public int floorY() { return floorY; }
    public int blendWidth() { return blendWidth; }
    /** True if the ideal blend width exceeded the configured maximum (slope may be steeper than wanted). */
    public boolean blendClamped() { return blendClamped; }

    public int targetHeight(int x, int z) { return target[z * original.width() + x]; }
    public Kind kind(int x, int z) { return kinds[z * original.width() + x]; }
    public HeightGrid original() { return original; }

    /** Blocks to add (sum over all columns). */
    public int fillVolume() {
        int v = 0;
        for (int z = 0; z < original.depth(); z++)
            for (int x = 0; x < original.width(); x++)
                v += Math.max(0, targetHeight(x, z) - original.get(x, z));
        return v;
    }

    /** Blocks to remove (sum over all columns). */
    public int cutVolume() {
        int v = 0;
        for (int z = 0; z < original.depth(); z++)
            for (int x = 0; x < original.width(); x++)
                v += Math.max(0, original.get(x, z) - targetHeight(x, z));
        return v;
    }
}
