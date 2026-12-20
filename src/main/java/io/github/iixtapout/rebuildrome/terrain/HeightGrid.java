package io.github.iixtapout.rebuildrome.terrain;

/**
 * Level-independent height raster. Value = Y of the top solid, natural ground block of each column.
 * Built from the world by a small adapter (TerrainSampler, M2); pure data here so algorithms stay testable.
 */
public final class HeightGrid {
    private final int width;
    private final int depth;
    private final int[] heights;

    public HeightGrid(int width, int depth, int[] heights) {
        if (heights.length != width * depth) {
            throw new IllegalArgumentException("heights.length must be width*depth");
        }
        this.width = width;
        this.depth = depth;
        this.heights = heights.clone();
    }

    public static HeightGrid of(int width, int depth, java.util.function.IntBinaryOperator heightFn) {
        int[] h = new int[width * depth];
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                h[z * width + x] = heightFn.applyAsInt(x, z);
            }
        }
        return new HeightGrid(width, depth, h);
    }

    public int width() { return width; }
    public int depth() { return depth; }

    public boolean contains(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < depth;
    }

    public int get(int x, int z) {
        return heights[z * width + x];
    }
}
