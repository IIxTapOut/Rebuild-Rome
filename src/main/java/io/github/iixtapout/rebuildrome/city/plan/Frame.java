package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

/**
 * One quarter of the city, seen from its corner at the crossing of the main streets: {@code u} runs along the side
 * streets, {@code v} across them. All four quarters are planned with the same code this way.
 *
 * @param ox first column of the quarter next to the crossing
 * @param sx direction of the quarter in x (±1)
 * @param swap {@code u} runs along z instead of x
 */
record Frame(int ox, int oz, int sx, int sz, boolean swap) {
    /** Local sides: towards smaller v, larger u, larger v, smaller u. */
    static final int V_LOW = 0, U_HIGH = 1, V_HIGH = 2, U_LOW = 3;

    int x(int u, int v) { return ox + sx * (swap ? v : u); }

    int z(int u, int v) { return oz + sz * (swap ? u : v); }

    Rect rect(int u0, int v0, int u1, int v1) {
        int ax = x(u0, v0), az = z(u0, v0), bx = x(u1, v1), bz = z(u1, v1);
        return new Rect(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz));
    }

    /** World side (0 north, 1 east, 2 south, 3 west) of a local side. */
    int side(int local) {
        int du = local == U_HIGH ? 1 : local == U_LOW ? -1 : 0, dv = local == V_HIGH ? 1 : local == V_LOW ? -1 : 0;
        int dx = sx * (swap ? dv : du), dz = sz * (swap ? du : dv);
        return dx > 0 ? 1 : dx < 0 ? 3 : dz > 0 ? 2 : 0;
    }

    /** Does a side street of this quarter run along x? */
    boolean alongX() { return !swap; }
}
