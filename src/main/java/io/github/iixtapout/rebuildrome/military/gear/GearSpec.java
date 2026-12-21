package io.github.iixtapout.rebuildrome.military.gear;

import java.util.ArrayList;
import java.util.List;

/**
 * A piece of equipment written as text in the culture JSONs:
 * {@code item[#RRGGBB][+decoration[#RRGGBB]]...}, e.g.
 * {@code antiquelegacy:gallea+antiquelegacy:roman_crest_decoration#B01818} (helmet with a red crest) or
 * {@code antiquelegacy:segmentata+antiquelegacy:chiton_decoration#8E1B1B+antiquelegacy:antique_cloak_decoration#7A1010}.
 * The colour dyes the item/decoration (leather-like dyeable pieces). Pure (unit-tested).
 */
public record GearSpec(String item, Integer color, List<Deco> decorations) {
    public record Deco(String item, Integer color) {}

    public static GearSpec parse(String text) {
        String[] parts = text.trim().split("\\+");
        String[] base = split(parts[0]);
        List<Deco> decos = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            String[] d = split(parts[i]);
            decos.add(new Deco(d[0], d[1] == null ? null : Integer.parseInt(d[1], 16)));
        }
        return new GearSpec(base[0], base[1] == null ? null : Integer.parseInt(base[1], 16), List.copyOf(decos));
    }

    private static String[] split(String s) {
        int h = s.indexOf('#');
        return h < 0 ? new String[]{s.trim(), null} : new String[]{s.substring(0, h).trim(), s.substring(h + 1).trim()};
    }

    /** The item id without decorations (icons, UI, slot checks). */
    public static String baseItem(String text) {
        return parse(text).item();
    }
}
