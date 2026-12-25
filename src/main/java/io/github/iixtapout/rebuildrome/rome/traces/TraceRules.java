package io.github.iixtapout.rebuildrome.rome.traces;

import java.util.List;

/** What it takes to leave one's name in Rome (docs/systeme/spuren.md): pure rules and the words that are cut into the stone. */
public final class TraceRules {
    private TraceRules() {}

    /** What can stand beside the broad streets. {@code office}: from which office on; {@code vain}: the old families count it; {@code room}: see {@link io.github.iixtapout.rebuildrome.city.Avenue.Place}. */
    public enum Work {
        FOUNTAIN("tuus_fons", 1, 90, false, 2), STATUE("tua_statua", 2, 130, true, 1), COLUMN("tua_columna", 3, 190, true, 1), RIDER("tuus_equus", 4, 280, true, 3);

        public final String piece;
        public final int office, denarii;
        public final boolean vain;
        public final int room;

        Work(String piece, int office, int denarii, boolean vain, int room) {
            this.piece = piece;
            this.office = office;
            this.denarii = denarii;
            this.vain = vain;
            this.room = room;
        }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Work of(String id) {
            for (Work w : values()) if (w.id().equals(id)) return w;
            return null;
        }
    }

    /** Days the masons need. */
    public static final int DAYS = 1;
    /** Victories for a column, triumphs for a horseman. */
    public static final int VICTORIES = 2, TRIUMPHS = 1;
    /** So many arches stand over the streets of Rome, so many peoples can be shown on the Capitol. */
    public static final int TROPHIES = 8;

    /** What there is room for in his office; fountains are always welcome. */
    public static int most(int office) { return Math.max(1, office) + 2; }

    /** Favour the old families lose: a man in every street is a man too many. {@code have}: statues, columns and horsemen he has already. */
    public static int envy(Work w, int office, int have) { return !w.vain ? 0 : have < Math.max(1, office - 1) ? w == Work.RIDER ? 3 : 0 : 4 + 2 * (have - Math.max(1, office - 1)); }

    // ------------------------------------------------------------------ Latin

    private static final String[] OFFICE = {"TRIBVNVS", "QVAESTOR", "AEDILIS", "PRAETOR", "CONSVL", "IMPERATOR"};

    /** As the masons write: capitals, V for U, a dot between the words. */
    public static String carve(String s) {
        String t = java.text.Normalizer.normalize(s.toUpperCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('U', 'V');
        return t.replaceAll("[^A-Z0-9]+", " ").trim().replace(" ", " · ");
    }

    /** Number of an office held or a victory won: II, III, IV … */
    public static String numeral(int n) {
        StringBuilder b = new StringBuilder();
        int[] v = {100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] r = {"C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        for (int i = 0; i < v.length; i++) while (n >= v[i]) { b.append(r[i]); n -= v[i]; }
        return b.toString();
    }

    /** The lines on the stone, the name in the middle. {@code number}: victories for a column, triumphs for a horseman. */
    public static List<String> inscription(Work w, String name, int office, int number) {
        String n = carve(name), o = OFFICE[Math.clamp(office, 0, OFFICE.length - 1)];
        return switch (w) {
            case FOUNTAIN -> List.of("AQVAM · POPVLO", n, "DEDIT");
            case STATUE -> List.of("S · P · Q · R", n, o);
            case COLUMN -> List.of("OB · VICTORIAS · " + numeral(Math.max(1, number)), n, o);
            case RIDER -> List.of("SENATVS · POPVLVSQVE · ROMANVS", n, o + " · TRIVMPHATORI" + (number > 1 ? " · " + numeral(number) : ""));
        };
    }

    public static List<String> arch(String name, int triumph) {
        return List.of("SENATVS · POPVLVSQVE · ROMANVS", carve(name), "TRIVMPHATORI" + (triumph > 1 ? " · " + numeral(triumph) : ""));
    }

    private static final java.util.Map<String, String> PEOPLES = java.util.Map.of("gallic", "DE · GALLIS", "germanic", "DE · GERMANIS", "thracian", "DE · DACIS", "scythian", "DE · SCYTHIS",
            "illyrian", "DE · ILLYRIIS", "greek", "DE · GRAECIS", "carthaginian", "DE · POENIS", "egyptian", "DE · AEGYPTIIS", "roman", "CIVITATE · RESTITVTA");

    /** Over whom: carved below a trophy. */
    public static String over(String people) { return PEOPLES.getOrDefault(people, "DE · " + carve(people)); }
}
