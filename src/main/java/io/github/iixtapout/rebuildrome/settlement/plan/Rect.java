package io.github.iixtapout.rebuildrome.settlement.plan;

/** Axis-aligned rectangle in settlement grid coordinates, corners inclusive. */
public record Rect(int minX, int minZ, int maxX, int maxZ) {
    public static Rect ofSize(int x, int z, int sizeX, int sizeZ) {
        return new Rect(x, z, x + sizeX - 1, z + sizeZ - 1);
    }

    public int sizeX() { return maxX - minX + 1; }
    public int sizeZ() { return maxZ - minZ + 1; }

    public boolean contains(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean intersects(Rect o) {
        return minX <= o.maxX && maxX >= o.minX && minZ <= o.maxZ && maxZ >= o.minZ;
    }

    public Rect expand(int n) {
        return new Rect(minX - n, minZ - n, maxX + n, maxZ + n);
    }

    public int centerX() { return (minX + maxX) / 2; }
    public int centerZ() { return (minZ + maxZ) / 2; }
}
