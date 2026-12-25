package io.github.iixtapout.rebuildrome.rome.civil;

import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules.Want;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;

/**
 * Who commands the legions of Rome. Two of them one meets in the city ({@link #figure}), the others stand in the provinces and are written to.
 * What they do when a consul marches on Rome is worked out in {@link CivilRules#lean}.
 */
public enum General {
    /** The best soldier of his time, and he knows it. */
    VARRO(Figure.VARRO, Party.MILITARES, 24, -8, Want.TRIUMPH, null, 0),
    /** Too old to ride at the head, but his sons are not. */
    MESSALLA(Figure.MESSALLA, Party.MILITARES, 14, -4, Want.OFFICE, null, 0),
    /** For him the law stands above every man. */
    LABIENUS(null, Party.OPTIMATES, 26, -26, Want.PROVINCE, Wardrobe.TOGA, 8),
    /** Once drove mules, now a legion. */
    VENTIDIUS(null, Party.POPULARES, 20, 2, Want.LAND, Wardrobe.WATCHMAN, 9),
    /** Is always on the side of whoever wins. */
    CAECINA(null, Party.OPTIMATES, 18, -8, Want.GOLD, Wardrobe.TOGA, 14);

    public final Figure figure;
    public final Party party;
    /** Men of his legion who would follow him; inclination without any reason. */
    public final int men, base;
    public final Want want;
    public final Wardrobe wardrobe;
    public final int face;

    General(Figure figure, Party party, int men, int base, Want want, Wardrobe wardrobe, int face) {
        this.figure = figure;
        this.party = party;
        this.men = men;
        this.base = base;
        this.want = want;
        this.wardrobe = figure != null ? figure.wardrobe : wardrobe;
        this.face = figure != null ? figure.face : face;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    public String key(String what) { return "rebuildrome.general." + id() + (what.isEmpty() ? "" : "." + what); }

    public static General of(String id) {
        for (General g : values()) if (g.id().equals(id)) return g;
        return null;
    }
}
