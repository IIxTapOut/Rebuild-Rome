package io.github.iixtapout.rebuildrome.rome.figures;

/** How the two great soldiers in Rome are won over (docs/systeme/leibwache.md): pure sums. */
public final class OathRules {
    private OathRules() {}

    /** So far the player has got with one of them. SCAEVA: 2 = he knows where the shield is, 3 = he has it; DENTATUS: 2 = he may challenge him; READY = he would come along. */
    public static final int UNKNOWN = 0, TOLD = 1, TASK = 2, FOUND = 3, READY = 4;
    /** What Corvus wants for the shield, and what Dentatus wants for the widows of his cohort. */
    public static final int SHIELD = 200, WIDOWS = 300;
    /** Regard for the shield, for the lost bout, and for having been brave. */
    public static final int THANKS = 30, BEATEN = 25, BRAVE = 4;

    /** Corvus asks a friend for half. */
    public static int pawn(int regard) { return regard >= FigureRules.FRIEND ? SHIELD / 2 : SHIELD; }

    /** How much of his strength Dentatus uses: he sees whom he has before him, and after every lost bout he holds back a little more. */
    public static double strength(int tries) { return Math.max(0.6, 1 - 0.1 * Math.max(0, tries)); }
}
