package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

/**
 * A reserved building site.
 *
 * @param site   ground reserved for it; the building may be smaller when another one was chosen later
 * @param rect   footprint of the building (map columns)
 * @param turns  clockwise quarter turns of the blueprint
 * @param side   world side the entrance faces
 * @param doorX  column of the entrance at the edge of the footprint
 * @param level  y of the ground the building stands on
 * @param tier   city tier from which it is built
 */
public record Lot(CityWish wish, Rect site, Rect rect, int turns, int side, int doorX, int doorZ, int level, int tier) {
    static Lot of(CityWish w, Rect r, int side, int tier) {
        int t = w.turns(side);
        int[] c = w.doorCell(t);
        return new Lot(w, r, r, t, side, r.minX() + c[0], r.minZ() + c[1], 0, tier);
    }

    /** City tier from which the building may be ordered (the market square is laid out long before the forum around it is built). */
    public int opens() { return Math.max(tier, wish.tier()); }

    Lot withLevel(int y) { return new Lot(wish, site, rect, turns, side, doorX, doorZ, y, tier); }

    Lot withTier(int t) { return new Lot(wish, site, rect, turns, side, doorX, doorZ, level, t); }

    /** Another building on the same site: at the street, in the middle of the frontage; it must not be larger. */
    public Lot with(CityWish w) {
        int t = w.turns(side);
        Rect f = w.footprint(0, 0, t);
        int x = site.minX() + (site.sizeX() - f.sizeX()) / 2, z = site.minZ() + (site.sizeZ() - f.sizeZ()) / 2;
        if (side == 0) z = site.minZ();
        if (side == 1) x = site.maxX() - f.sizeX() + 1;
        if (side == 2) z = site.maxZ() - f.sizeZ() + 1;
        if (side == 3) x = site.minX();
        int[] c = w.doorCell(t);
        return new Lot(w, site, w.footprint(x, z, t), t, side, x + c[0], z + c[1], level, tier);
    }

    static Lot restore(CityWish w, Rect site, int side, int level, int tier) { return new Lot(w, site, site, 0, side, 0, 0, level, tier).with(w); }

    public static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
}
