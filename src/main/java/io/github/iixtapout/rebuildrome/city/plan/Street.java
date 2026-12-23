package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

/** A straight piece of street. {@code tier} = city tier from which it is paved. */
public record Street(Rect rect, boolean alongX, Kind kind, int tier) {
    public enum Kind {
        /** Cardo and decumanus. */
        MAIN,
        SIDE,
        /** Runs along the inside of the wall. */
        WALL_LANE,
        /** Continues a main street outside its gate. */
        OUTSIDE
    }

    Street withTier(int t) { return new Street(rect, alongX, kind, t); }

    Street withRect(Rect r) { return new Street(r, alongX, kind, tier); }
}
