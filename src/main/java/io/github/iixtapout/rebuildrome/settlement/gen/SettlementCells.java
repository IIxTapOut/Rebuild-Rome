package io.github.iixtapout.rebuildrome.settlement.gen;

/**
 * The world is divided into square cells of {@code spacing} blocks; each cell may hold at most one generated
 * settlement at a deterministic, seed-dependent position inside the cell (away from the cell border so
 * neighbouring settlements never touch). Pure logic, unit-tested.
 */
public final class SettlementCells {
    private SettlementCells() {}

    public static int cellOf(int blockCoord, int spacing) {
        return Math.floorDiv(blockCoord, spacing);
    }

    public static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    /** Candidate block position {x, z} of a cell. */
    public static int[] candidate(int cx, int cz, int spacing, long worldSeed) {
        long h = mix(worldSeed ^ (cx * 341873128712L) ^ (cz * 132897987541L));
        int border = Math.min(spacing / 4, 160);
        int range = Math.max(1, spacing - 2 * border);
        int ox = border + (int) Math.floorMod(h, (long) range);
        int oz = border + (int) Math.floorMod(h >>> 21, (long) range);
        return new int[]{cx * spacing + ox, cz * spacing + oz};
    }

    /** Deterministic roll in [0,1) per cell, used e.g. to leave some cells empty or pick a culture. */
    public static double roll(int cx, int cz, long worldSeed, int salt) {
        long h = mix(worldSeed + salt * 0x9E3779B97F4A7C15L + cx * 73856093L + cz * 19349663L);
        return (h >>> 11) * 0x1.0p-53;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    /** True if any of the given {x, z} positions is closer than {@code minDistance} (horizontal) to x/z. */
    public static boolean tooClose(java.util.List<int[]> others, int x, int z, int minDistance) {
        for (int[] o : others)
            if (Math.hypot(o[0] - x, o[1] - z) < minDistance) return true;
        return false;
    }
}
