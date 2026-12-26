package io.github.iixtapout.rebuildrome.retinue;

import java.util.List;

/**
 * Who walks beside the player (docs/systeme/leibwache.md): two soldiers Rome still talks about, and for the freed gladiator the name of a famous
 * man of the arena, by the way he fights. Their stories stand in the language files under {@code rebuildrome.legend.<id>}.
 */
public enum Legend {
    SCAEVA("custos_scuti", "", "Cassius Scaeva", "Marcus Valerius", "Titus Cassius", "Lucius Varro", "Gaius Aquila"),
    DENTATUS("custos_gladii", "", "Siccius Dentatus", "Quintus Drusus", "Publius Corvus", "Aulus Lupus", "Sextus Ferox"),
    SPICULUS("rudiarius", "murmillo", "Spiculus"),
    SPARTACUS("rudiarius", "thraex", "Spartacus"),
    FLAMMA("rudiarius", "secutor", "Flamma"),
    HERMES("rudiarius", "retiarius", "Hermes"),
    ATTILIUS("rudiarius", "provocator", "Marcus Attilius");

    /** His place in the retinue, and for gladiators the way of fighting. */
    public final String place, kind, called;
    /** Names the men in this place had before there were legends; whoever still has one gets the new name. */
    private final List<String> before;

    Legend(String place, String kind, String called, String... before) {
        this.place = place;
        this.kind = kind;
        this.called = called;
        this.before = List.of(before);
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    public boolean gladiator() { return !kind.isEmpty(); }

    /** The player has not chosen this name himself. */
    public boolean replaces(String name) { return before.contains(name); }

    public static Legend of(String id) {
        for (Legend l : values()) if (l.id().equals(id)) return l;
        return null;
    }

    /** Who stands in this place; {@code kind} tells gladiators apart, an unknown one fights like most of them. Null for horses. */
    public static Legend in(String place, String kind) {
        Legend first = null;
        for (Legend l : values()) if (l.place.equals(place)) {
            if (l.kind.equals(kind)) return l;
            if (first == null) first = l;
        }
        return first;
    }
}
