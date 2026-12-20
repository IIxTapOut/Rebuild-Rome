package io.github.iixtapout.rebuildrome.terrain;

/** Axis-aligned building footprint in grid coordinates, both corners inclusive. */
public record Footprint(int minX, int minZ, int maxX, int maxZ) {
    public Footprint {
        if (maxX < minX || maxZ < minZ) throw new IllegalArgumentException("Invalid footprint");
    }

    public boolean contains(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /** Euclidean distance from a column to the footprint rectangle (0 inside). Gives rounded blend corners. */
    public double distanceTo(int x, int z) {
        int dx = Math.max(Math.max(minX - x, 0), x - maxX);
        int dz = Math.max(Math.max(minZ - z, 0), z - maxZ);
        return Math.sqrt(dx * dx + dz * dz);
    }
}
