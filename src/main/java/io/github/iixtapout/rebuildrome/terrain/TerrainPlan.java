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

    /**
     * The same with frayed slopes: its steps no longer run dead straight along the edge of the footprint, as nobody has drawn them with a ruler. {@code x0, z0} = where
     * the grid lies in the world, so that every world frays alike.
     */
    public TerrainPlan frayed(int x0, int z0) {
        int w = original.width(), d = original.depth();
        int[] t = target.clone();
        for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
            int k = z * w + x;
            if (kinds[k] != Kind.BLEND) continue;
            double near = 1e9;                                                    // the first steps beside the footprint keep their line
            for (int r = 1; r <= 6 && near > 6; r++) for (int[] n : new int[][]{{r, 0}, {-r, 0}, {0, r}, {0, -r}}) {
                int a = x + n[0], b = z + n[1];
                if (a >= 0 && b >= 0 && a < w && b < d && kinds[b * w + a] != Kind.BLEND && kinds[b * w + a] != Kind.UNCHANGED) near = r;
            }
            double far = Math.min(1, near / 7), wide = 5 * far;
            int a = (int) Math.round(x + wide * noise(x0 + x, z0 + z, 1)), b = (int) Math.round(z + wide * noise(x0 + x, z0 + z, 2));
            a = Math.clamp(a, 0, w - 1);
            b = Math.clamp(b, 0, d - 1);
            Kind there = kinds[b * w + a];
            if (there != Kind.BLEND && there != Kind.UNCHANGED) continue;
            int own = original.get(x, z), low = Math.min(own, floorY), high = Math.max(own, floorY);
            // how far on the way from the floor to the land that place is, taken over to this one
            int land = original.get(a, b);
            double part = land == floorY ? 1 : (target[b * w + a] - floorY) / (double) (land - floorY);
            t[k] = Math.clamp((int) Math.round(floorY + Math.clamp(part, 0, 1) * (own - floorY)), low, high);
        }
        return new TerrainPlan(original, t, kinds, floorY, blendWidth, blendClamped);
    }

    /** Smooth noise from −1 to 1 in two sizes. */
    private static double noise(int x, int z, int of) { return 0.7 * value(x / 11.0, z / 11.0, of) + 0.3 * value(x / 6.0, z / 6.0, of + 7); }

    private static double value(double x, double z, int of) {
        int i = (int) Math.floor(x), j = (int) Math.floor(z);
        double u = x - i, v = z - j;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        return (corner(i, j, of) * (1 - u) + corner(i + 1, j, of) * u) * (1 - v) + (corner(i, j + 1, of) * (1 - u) + corner(i + 1, j + 1, of) * u) * v;
    }

    private static double corner(int i, int j, int of) {
        long h = i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL ^ of * 0x165667B19E3779F9L;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        return ((h ^ h >>> 29) >>> 11) / (double) (1L << 53) * 2 - 1;
    }
}
