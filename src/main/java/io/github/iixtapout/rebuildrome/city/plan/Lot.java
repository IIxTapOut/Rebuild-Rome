package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

/**
 * A reserved building site.
 *
 * @param rect   footprint of the building (world grid)
 * @param turns  clockwise quarter turns of the blueprint
 * @param side   world side the entrance faces
 * @param doorX  column of the entrance at the edge of the footprint
 * @param level  y of the ground the building stands on
 * @param tier   city tier from which it is built
 */
public record Lot(CityWish wish, Rect rect, int turns, int side, int doorX, int doorZ, int level, int tier) {
    static Lot of(CityWish w, Rect r, int side, int tier) {
        int t = w.turns(side);
        int[] c = w.doorCell(t);
        return new Lot(w, r, t, side, r.minX() + c[0], r.minZ() + c[1], 0, tier);
    }

    Lot withLevel(int y) { return new Lot(wish, rect, turns, side, doorX, doorZ, y, tier); }

    Lot withTier(int t) { return new Lot(wish, rect, turns, side, doorX, doorZ, level, t); }

    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
}
