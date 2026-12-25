package io.github.iixtapout.rebuildrome.domus;

import java.util.List;

/** The player's house on the Palatine: its places, what can stand there, what it costs and what it is good for (docs/systeme/haus-in-rom.md). No Minecraft in here. */
public final class DomusRules {
    private DomusRules() {}

    /** Ground of the house in the city plan, and its size; the front looks to +z. */
    public static final String GROUND = "rome:palatin/area_domus";
    public static final int WIDTH = 61, DEPTH = 45;

    /** Places on the ground with their corner; wings on the right are turned round, so that every one of them fits everywhere. */
    public enum Slot {
        HOUSE(20, 22, false), COURT(20, 1, false), FRONT_LEFT(1, 22, false), BACK_LEFT(1, 1, false), FRONT_RIGHT(40, 22, true), BACK_RIGHT(40, 1, true);

        public final int x, z;
        public final boolean turned;

        Slot(int x, int z, boolean turned) { this.x = x; this.z = z; this.turned = turned; }

        public boolean wing() { return ordinal() >= 2; }

        /** What it leans on. */
        public Slot needs() { return this == HOUSE ? null : this == COURT || this == FRONT_LEFT || this == FRONT_RIGHT ? HOUSE : COURT; }

        public static final List<Slot> WINGS = List.of(FRONT_LEFT, FRONT_RIGHT, BACK_LEFT, BACK_RIGHT);
    }

    /** What can stand on the ground; the name is that of its blueprint ({@code tools/roma/aeterna_domus.py}), followed by the level. */
    public enum Piece {
        ATRIUM(70, 260), PERISTYL(60, 160), BIBLIOTHECA(90, 170), TURRIS(110, 200), TRICLINIUM(90, 170), ARMAMENTARIUM(110, 190), BALNEUM(110, 200), CUBICULA(80, 150), SACRARIUM(80, 150), VIRIDARIUM(80, 150), OFFICINA(100, 180), TABULARIUM(90, 170);

        private final int first, second;

        Piece(int first, int second) { this.first = first; this.second = second; }

        public String path() { return name().toLowerCase(java.util.Locale.ROOT); }

        public boolean wing() { return ordinal() >= 2; }

        public int price(int level) { return level <= 1 ? first : second; }

        public static final List<Piece> WINGS = List.of(BIBLIOTHECA, TURRIS, TRICLINIUM, ARMAMENTARIUM, BALNEUM, CUBICULA, SACRARIUM, VIRIDARIUM, OFFICINA, TABULARIUM);
    }

    public static final int LEVELS = 2;

    public static boolean fits(Slot s, Piece p) { return s == Slot.HOUSE ? p == Piece.ATRIUM : s == Slot.COURT ? p == Piece.PERISTYL : p.wing(); }

    /** Wings a man of this office may have; his house is his with the first office. */
    public static int wings(int office) { return office <= 0 ? 0 : Math.min(4, office + 1); }

    /** Highest level by office: marble and gold are for those who have risen. */
    public static int level(int office, Piece p) { return office <= 0 ? 0 : office >= (p == Piece.ATRIUM ? 2 : 3) ? 2 : 1; }

    /** Why this cannot be built now, "" if nothing is in the way: house, office, office_wings, office_level, there, twice, needs, money. */
    public static String blocked(int office, java.util.Map<Slot, Piece> stands, java.util.Map<Slot, Integer> levels, Slot s, Piece p, int denarii, int price) {
        if (!fits(s, p)) return "there";
        if (office <= 0) return "office";
        int now = stands.get(s) == p ? levels.getOrDefault(s, 0) : 0;
        if (now >= LEVELS) return "there";
        if (s.needs() != null && !stands.containsKey(s.needs())) return "needs";
        if (now == 0 && p.wing() && stands.entrySet().stream().anyMatch(e -> e.getKey() != s && e.getValue() == p)) return "twice";
        if (now == 0 && p.wing() && !stands.containsKey(s) && stands.keySet().stream().filter(Slot::wing).count() >= wings(office)) return "office_wings";
        if (now + 1 > level(office, p)) return "office_level";
        return denarii < price ? "money" : "";
    }

    /** Share of the price of a gift to a party that is left with the right room for it. */
    public static double gift(int level) { return level <= 0 ? 1 : level == 1 ? 0.7 : 0.5; }

    /** Part of a price that comes back when a piece is taken down. */
    public static final double BACK = 0.4;
}
