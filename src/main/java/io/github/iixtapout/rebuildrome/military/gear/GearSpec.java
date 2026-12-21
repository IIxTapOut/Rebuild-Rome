package io.github.iixtapout.rebuildrome.military.gear;

import java.util.ArrayList;
import java.util.List;

/**
 * A piece of equipment written as text in the culture JSONs:
 * {@code item[#RRGGBB][+decoration[#RRGGBB]]...}, e.g.
 * {@code antiquelegacy:gallea+antiquelegacy:roman_crest_decoration#B01818} (helmet with a red crest) or
 * {@code antiquelegacy:segmentata+antiquelegacy:chiton_decoration#8E1B1B+antiquelegacy:antique_cloak_decoration#7A1010}.
 * The colour dyes the item/decoration (leather-like dyeable pieces).
 *
 * Shields can be painted: {@code item@base[;pattern/colour]…}, several paintings separated by {@code |} (one is drawn
 * per soldier, see {@link #choose}), e.g.
 * {@code antiquelegacy:bronze_hoplon@blue;magistuarmory:eagle/white|red;border/yellow}. Pure (unit-tested).
 */
public record GearSpec(String item, Integer color, List<Deco> decorations, String shieldColor, List<Emblem> emblems) {
    public record Deco(String item, Integer color) {}

    /** A painted emblem: banner pattern id and dye name. */
    public record Emblem(String pattern, String color) {}

    /** Picks one of the paintings by {@code n} (any number); texts without alternatives stay as they are. */
    public static String choose(String text, int n) {
        int at = text.indexOf('@');
        if (at < 0 || text.indexOf('|', at) < 0) return text;
        String[] options = text.substring(at + 1).split("\\|");
        return text.substring(0, at + 1) + options[Math.floorMod(n, options.length)].trim();
    }

    public static GearSpec parse(String text) {
        text = choose(text, 0);
        String paint = null;
        int at = text.indexOf('@');
        if (at >= 0) {
            paint = text.substring(at + 1).trim();
            text = text.substring(0, at);
        }
        List<Emblem> emblems = new ArrayList<>();
        String shieldColor = null;
        if (paint != null) {
            String[] p = paint.split(";");
            shieldColor = p[0].trim();
            for (int i = 1; i < p.length; i++) {
                String[] e = p[i].trim().split("/");
                emblems.add(new Emblem(e[0].contains(":") ? e[0] : "minecraft:" + e[0], e.length > 1 ? e[1] : "white"));
            }
        }
        String[] parts = text.trim().split("\\+");
        String[] base = split(parts[0]);
        List<Deco> decos = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            String[] d = split(parts[i]);
            decos.add(new Deco(d[0], d[1] == null ? null : Integer.parseInt(d[1], 16)));
        }
        return new GearSpec(base[0], base[1] == null ? null : Integer.parseInt(base[1], 16), List.copyOf(decos), shieldColor, List.copyOf(emblems));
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
