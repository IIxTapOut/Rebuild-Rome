package io.github.iixtapout.rebuildrome.rome.places;

import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;

/** A place of Rome one goes to for a reason; its keeper stands at the door from morning till night. */
public enum Haunt {
    TAVERN("urbs:officina/caupona", Wardrobe.MAN, 2, "minecraft:honey_bottle"),
    BATHS("rome:campus/thermae_maximae", Wardrobe.MAN, 8, "minecraft:water_bucket"),
    TEMPLE("rome:forum/capitolium", Wardrobe.ELDER, 9, "minecraft:candle"),
    LIBRARY("rome:campus/forum_traiani", Wardrobe.TOGA, 13, "minecraft:writable_book");

    public final String building, icon;
    public final Wardrobe wardrobe;
    public final int face;

    Haunt(String building, Wardrobe wardrobe, int face, String icon) {
        this.building = building;
        this.wardrobe = wardrobe;
        this.face = face;
        this.icon = icon;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    /** Under this name the people in the streets know him. */
    public String keeper() { return "keeper:" + id(); }

    public String key(String what) { return "rebuildrome.place." + id() + (what.isEmpty() ? "" : "." + what); }

    public static Haunt of(String id) {
        for (Haunt h : values()) if (h.id().equals(id) || h.keeper().equals(id)) return h;
        return null;
    }
}
