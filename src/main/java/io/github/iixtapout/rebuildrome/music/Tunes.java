package io.github.iixtapout.rebuildrome.music;

import java.util.ArrayList;
import java.util.List;

/**
 * The pieces of music and when each of them fits (docs/systeme/musik.md). They are written and rendered by {@code tools/music/}; the file of a piece is
 * {@code sounds/music/<id>.ogg}, its sound event {@code music.<id>}, its title {@code rebuildrome.music.<id>}.
 */
public final class Tunes {
    private Tunes() {}

    /** Size of a place: a village, a city, Rome. */
    public static final int VILLAGE = 0, CITY = 1, ROME = 2;

    public enum Mood {
        /** For few houses and for the evening. */
        CALM,
        /** For streets full of people. */
        LIVELY,
        /** For walls and temples. */
        GRAND,
        /** After dark only. */
        NIGHT
    }

    public record Tune(String id, String people, Mood mood) {}

    public static final List<Tune> ALL;
    static {
        List<Tune> l = new ArrayList<>(List.of(new Tune("roman_hearth", "roman", Mood.CALM), new Tune("roman_market", "roman", Mood.LIVELY), new Tune("roman_eternal", "roman", Mood.GRAND), new Tune("roman_night", "roman", Mood.NIGHT)));
        for (String p : List.of("greek", "carthaginian", "egyptian", "gallic", "germanic", "thracian", "scythian", "illyrian")) {
            l.add(new Tune(p + "_village", p, Mood.CALM));
            l.add(new Tune(p + "_city", p, Mood.GRAND));
        }
        ALL = List.copyOf(l);
    }

    public static Tune of(String id) { return ALL.stream().filter(t -> t.id.equals(id)).findFirst().orElse(null); }

    /** How well a piece fits: 0 = not at all. */
    public static double weight(Mood mood, int size, boolean night) {
        return switch (mood) {
            case CALM -> (size == VILLAGE ? 3 : size == CITY ? 1.2 : 0.6) * (night ? 2 : 1);
            case LIVELY -> night ? 0 : size == VILLAGE ? 1 : 2;
            case GRAND -> (size == VILLAGE ? 0.8 : size == CITY ? 2 : 3) * (night ? 0.25 : 1);
            case NIGHT -> night ? 4 : 0;
        };
    }

    /** The next piece for this people, not the same twice in a row; null if it has none. {@code dice}: 0 … 1. */
    public static Tune next(String people, int size, boolean night, String last, double dice) {
        List<Tune> fit = ALL.stream().filter(t -> t.people.equals(people) && weight(t.mood, size, night) > 0).toList();
        if (fit.size() > 1) fit = fit.stream().filter(t -> !t.id.equals(last)).toList();
        double all = fit.stream().mapToDouble(t -> weight(t.mood, size, night)).sum(), at = dice * all;
        for (Tune t : fit) if ((at -= weight(t.mood, size, night)) <= 0) return t;
        return fit.isEmpty() ? null : fit.getLast();
    }
}
