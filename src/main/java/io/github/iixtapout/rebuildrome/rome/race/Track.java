package io.github.iixtapout.rebuildrome.rome.race;

/**
 * The track of the Circus Maximus in the coordinates of its blueprint (tools/roma/aeterna_ludi.py): along the south side of the spina to the
 * east, round the post, back along the north side, round the other post, always turning left. A place on it is a leg (0 south straight, 1 east
 * turn, 2 north straight, 3 west turn), the share of that leg that is behind one, and the distance from the middle line. Pure.
 */
public final class Track {
    private Track() {}

    public static final double WEST = 32.5, EAST = 156.5, MID = 29.5, STRAIGHT = EAST - WEST;
    /** Nearest and farthest one can drive from the middle. */
    public static final double INNER = 5.7, OUTER = 11.7;
    /** The line before the box, on the south side. */
    public static final double LINE = 85.5, LINE_SHARE = (LINE - WEST) / STRAIGHT;
    public static final int LAPS = 7;
    private static final double MEAN = 8.4;
    /** Length of a lap on the middle lane. */
    public static final double LAP = 2 * STRAIGHT + 2 * Math.PI * MEAN;

    public static double length(int leg, double r) { return leg % 2 == 0 ? STRAIGHT : Math.PI * r; }

    /** {x, z, yaw} of the blueprint. */
    public static double[] at(int leg, double share, double r) {
        double a = Math.PI * share;
        return switch (leg) {
            case 0 -> new double[]{WEST + share * STRAIGHT, MID + r, -90};
            case 1 -> new double[]{EAST + r * Math.sin(a), MID + r * Math.cos(a), -90 - 180 * share};
            case 2 -> new double[]{EAST - share * STRAIGHT, MID - r, 90};
            default -> new double[]{WEST - r * Math.sin(a), MID - r * Math.cos(a), 90 - 180 * share};
        };
    }

    /** How far that is from the beginning of the lap, measured on the middle lane. */
    public static double way(int leg, double share) {
        double turn = Math.PI * MEAN;
        return switch (leg) { case 0 -> share * STRAIGHT; case 1 -> STRAIGHT + share * turn; case 2 -> STRAIGHT + turn + share * STRAIGHT; default -> 2 * STRAIGHT + turn + share * turn; };
    }
}
