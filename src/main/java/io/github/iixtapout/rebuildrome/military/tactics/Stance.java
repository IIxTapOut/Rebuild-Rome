package io.github.iixtapout.rebuildrome.military.tactics;

/** How a man in a formation holds shield and weapon. Synced to the client as the ordinal (0 = no formation). */
public enum Stance {
    NONE,
    /** Shield locked in front of the body. */
    SHIELD_FRONT,
    /** Second rank of a shield wall: shield raised over the heads of the front rank, tilted forward. */
    SHIELD_HIGH,
    /** Testudo flanks: shield turned to the outside. */
    SHIELD_LEFT,
    SHIELD_RIGHT,
    /** Testudo inside: shield flat overhead. */
    SHIELD_ROOF,
    /** Phalanx ranks: spear levelled, slightly raised, raised, upright. */
    SPEAR_LOW,
    SPEAR_MID,
    SPEAR_HIGH,
    SPEAR_UP,
    /** Standard bearers, officers without a shield: in the block, normal arms. */
    CARRIED,
    /** Riders: lance couched for the charge, lance upright, blade raised to strike. */
    LANCE,
    LANCE_UP,
    BLADE_HIGH;

    private static final Stance[] ALL = values();

    public static Stance of(int ordinal) {
        return ordinal < 0 || ordinal >= ALL.length ? NONE : ALL[ordinal];
    }

    public boolean spear() {
        return this == SPEAR_LOW || this == SPEAR_MID || this == SPEAR_HIGH || this == SPEAR_UP || this == LANCE || this == LANCE_UP;
    }
}
