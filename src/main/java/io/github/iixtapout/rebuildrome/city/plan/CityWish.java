package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

/**
 * One building the city should get. The footprint is the largest over all levels, so upgrades fit the lot.
 *
 * @param id    building (path inside the style pack, without the level digit)
 * @param sizeX footprint as drawn, unrotated
 * @param side  side of the entrance, unrotated: 0 north (−z), 1 east, 2 south, 3 west
 * @param door  position of the entrance along that side (x on the north and south side, z otherwise)
 * @param tier  city tier from which it is built
 * @param near  how far from the forum it wants to be, in blocks
 * @param site  where it belongs
 */
public record CityWish(String id, Site site, int sizeX, int sizeZ, int side, int door, int tier, int near) {

    public enum Site {
        /** The market square itself. */
        FORUM,
        /** Wants to look onto the forum: temple, basilica, town hall. */
        AT_FORUM,
        /** An ordinary house or workshop inside the walls. */
        TOWN,
        /** Decoration for gaps: gardens, wells. */
        FILLER,
        /** Outside the walls: farms, circus. */
        OUTSIDE,
        /** Outside, at the foot of a slope: quarries, mines. */
        SLOPE,
        /** At the water: harbour, fishermen. */
        SHORE;

        public boolean outside() { return this == OUTSIDE || this == SLOPE || this == SHORE; }
    }

    /** Width along the street when the entrance faces it. */
    public int front() { return side % 2 == 0 ? sizeX : sizeZ; }

    /** Depth away from the street. */
    public int depth() { return side % 2 == 0 ? sizeZ : sizeX; }

    /** Clockwise quarter turns that make the entrance face {@code worldSide}. */
    public int turns(int worldSide) { return Math.floorMod(worldSide - side, 4); }

    /** The entrance column at the edge of the footprint after {@code turns} quarter turns, relative to its corner. */
    public int[] doorCell(int turns) {
        int sx = sizeX, sz = sizeZ;
        int x = side == 1 ? sx - 1 : side == 3 ? 0 : door, z = side == 0 ? 0 : side == 2 ? sz - 1 : door;
        for (int k = 0; k < (turns & 3); k++) {
            int nx = sz - 1 - z;
            z = x;
            x = nx;
            int t = sx;
            sx = sz;
            sz = t;
        }
        return new int[]{x, z};
    }

    public Rect footprint(int x, int z, int turns) {
        return turns % 2 == 0 ? Rect.ofSize(x, z, sizeX, sizeZ) : Rect.ofSize(x, z, sizeZ, sizeX);
    }
}
