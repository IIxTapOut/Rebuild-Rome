package io.github.iixtapout.rebuildrome.empire;

/**
 * City tiers of the player's empire (docs/VISION.md). Conditions and unlocks will be data-driven
 * (data/rebuildrome/rebuildrome/city_tiers/*.json) from M4 on; this enum only fixes order and ids.
 */
public enum CityTier {
    VICUS("vicus"),
    OPPIDUM("oppidum"),
    MUNICIPIUM("municipium"),
    COLONIA("colonia"),
    URBS("urbs"),
    CAPUT_IMPERII("caput_imperii");

    private final String id;

    CityTier(String id) { this.id = id; }

    public String id() { return id; }

    public String translationKey() { return "rebuildrome.city_tier." + id; }
}
