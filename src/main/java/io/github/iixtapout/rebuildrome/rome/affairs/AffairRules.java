package io.github.iixtapout.rebuildrome.rome.affairs;

/** How often something happens, and how long one may think about it (pure sums). */
public final class AffairRules {
    private AffairRules() {}

    /** Days one has to decide. */
    public static final int TIME = 3;

    /** Days until the next one: three or four, scaled by the settings ({@code pace} 0 = never). */
    public static int pause(double pace, double luck) { return pace <= 0 ? Integer.MAX_VALUE / 2 : Math.max(TIME, (int) Math.round((3 + luck) / pace)); }

    /** What things cost and bring grows with the office: 1 for a tribune, twice as much for a consul. */
    public static double scale(int office) { return 1 + 0.25 * Math.clamp(office, 0, 4); }
}
