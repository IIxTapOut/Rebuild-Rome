package io.github.iixtapout.rebuildrome.mare;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which landscape lies where on the drawn map: olive groves and cypresses around the Mediterranean, beech woods and heaths in the north, steppe north of
 * the Black Sea, cedars on Lebanon and Atlas, desert with a green strip along the Nile. Pure, so that the whole map can be painted without a game.
 */
public final class MareClimate {
    private final MareMap map;

    public MareClimate(MareMap map) { this.map = map; }

    private static final String NS = "natures_spirit:";

    /** Every biome of the map, and what takes its place when its mod is missing. */
    public static final Map<String, String> BIOMES = new LinkedHashMap<>();

    static {
        for (String s : new String[]{"plains", "sunflower_plains", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "taiga", "meadow", "grove", "snowy_slopes", "jagged_peaks", "stony_peaks", "desert", "savanna",
                "beach", "stony_shore", "river", "warm_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "ocean", "deep_ocean", "cold_ocean", "deep_cold_ocean", "lush_caves", "dripstone_caves", "deep_dark"}) BIOMES.put("minecraft:" + s, null);
        String[][] ns = {{"cypress_fields", "plains"}, {"lavender_fields", "flower_forest"}, {"carnation_fields", "flower_forest"}, {"xeric_plains", "savanna"}, {"floral_ridges", "flower_forest"}, {"oak_savanna", "savanna"},
                {"shrubland", "savanna"}, {"flowering_shrubland", "savanna"}, {"cedar_thicket", "taiga"}, {"wooded_drylands", "savanna"}, {"arid_savanna", "savanna"}, {"drylands", "desert"}, {"dusty_slopes", "desert"},
                {"arid_highlands", "desert"}, {"tropical_shores", "beach"}, {"marsh", "swamp"}, {"prairie", "plains"}, {"heather_fields", "meadow"}, {"fir_forest", "taiga"},
                {"snowy_fir_forest", "grove"}, {"alpine_clearings", "meadow"}, {"alpine_highlands", "meadow"}, {"alpine_river", "river"}, {"lush_river", "river"}};
        for (String[] s : ns) BIOMES.put(NS + s[0], "minecraft:" + s[1]);
        BIOMES.put("rebuildrome:nile_valley", "minecraft:savanna");                     // our own: palms, reeds and lotus
    }

    /** Picks one of {@code of} (pairs of name and share) by a slowly changing number, so that neighbours belong together. */
    private static String pick(double n, Object... of) {
        double all = 0;
        for (int i = 1; i < of.length; i += 2) all += ((Number) of[i]).doubleValue();
        double t = Math.max(0, Math.min(0.9999, n)) * all;
        for (int i = 0; i < of.length; i += 2) if ((t -= ((Number) of[i + 1]).doubleValue()) < 0) return name((String) of[i]);
        return name((String) of[of.length - 2]);
    }

    private static String name(String s) { return BIOMES.containsKey(NS + s) ? NS + s : "minecraft:" + s; }

    /** 0..1 in even shares, the same within an irregular patch of about this size: one wood, one heath, one meadow. */
    static double patch(double x, double z, double size, int seed) {
        double wx = x + 0.34 * size * MareMap.fbm(x / (0.6 * size), z / (0.6 * size), 3, seed + 1), wz = z + 0.34 * size * MareMap.fbm(x / (0.6 * size), z / (0.6 * size), 3, seed + 2);
        int i = (int) Math.floor(wx / size), k = (int) Math.floor(wz / size);
        double best = 9;
        int chosen = 0;
        for (int b = k - 1; b <= k + 1; b++) for (int a = i - 1; a <= i + 1; a++) {
            int h = hash(a, b, seed);
            double dx = a + 0.15 + 0.7 * ((h & 0xFF) / 255.0) - wx / size, dz = b + 0.15 + 0.7 * ((h >> 8 & 0xFF) / 255.0) - wz / size, d = dx * dx + dz * dz;
            if (d < best) { best = d; chosen = h; }
        }
        return (chosen >>> 16) / 65536.0;
    }

    private static int hash(int a, int b, int seed) {
        int n = a * 374761393 + b * 668265263 + seed * 1274126177;
        n = (n ^ n >>> 13) * 1103515245;
        return (n ^ n >>> 16) * 0x9E3779B1;
    }

    /** Reeds and pools belong on the level of the stream, not on the hillside above it. */
    private boolean low(double x, double z) { return map.surface(x, z) < MareMap.SEA + 3.5; }

    /** The landscape at a column. */
    public String surface(double x, double z) {
        double c = map.coast(x, z), warm = map.warm(x, z) + 0.022 * MareMap.fbm(x / 240, z / 240, 2, 97);
        MareMap.Crag rock = map.crag(x, z);
        if (rock != null) {
            double t = rock.at(x, z) + 0.10 * MareMap.fbm(x / 40, z / 40, 2, 157);
            if (rock.kind().equals("mountain") && t < 0.62 && c > 30) return name(t < 0.24 ? "jagged_peaks" : t < 0.38 ? "snowy_slopes" : "alpine_highlands");
            if (rock.kind().equals("rock") && t < 0.9) return name(t < 0.34 ? "xeric_plains" : "stony_shore");
        }
        if (c < 0) return sea(c, warm);
        double hi = map.high(x, z), wet = map.wet(x, z) + 0.05 * MareMap.fbm(x / 210, z / 210, 3, 101), n = patch(x, z, warm > 0.7 ? 330 : 210, 103), river = map.river(x, z);
        hi = Math.min(hi, 12 + 1.7 * Math.max(0, river));                             // down by a river in the mountains there is no eternal snow
        for (MareMap.Volcano v : map.volcanoes()) {
            double t = Math.hypot(x - v.x(), z - v.z()) / v.radius();
            if (t < 0.6 + 0.1 * MareMap.fbm(x / 60, z / 60, 2, 107)) return name("stony_peaks");
        }
        double edge = hi + 9 * MareMap.fbm(x / 70, z / 70, 3, 109);                   // no line drawn along a height
        boolean nile = warm > 0.8 && wet > 0.36;
        if (river < 1.5) return name(hi > 45 ? "alpine_river" : nile ? "lush_river" : "river");
        if (c < 7 + 4 * MareMap.fbm(x / 45, z / 45, 2, 113)) return name(hi > 34 ? "stony_shore" : nile ? "tropical_shores" : "beach");

        double snow = 122 + 75 * (warm - 0.3);
        if (edge > snow + 48) return name("jagged_peaks");
        if (edge > snow) return name("snowy_slopes");
        if (edge > snow - 28 && wet > 0.42) return pick(n, "grove", 1, "snowy_fir_forest", 1);
        if (wet < 0.24 && warm > 0.45) return edge > 26 ? pick(n, "arid_highlands", 1, "dusty_slopes", 1.4) : pick(n, "drylands", 0.9, "desert", 5);
        if (edge > 58) {
            if (warm > 0.42 && warm < 0.58) return pick(n, "forest", 2, "fir_forest", 1, "meadow", 1, "floral_ridges", 1.2, "xeric_plains", 1);
            if (warm < 0.5) return pick(n, "fir_forest", 3, "alpine_clearings", 1.4, "meadow", 1, "alpine_highlands", 1.6);
            return pick(n, "cedar_thicket", 3, "xeric_plains", 1.4, "alpine_clearings", 0.8);
        }
        if (nile) return river < 34 && n > 0.45 && map.coast(x, z) < 900 && low(x, z) ? name("marsh") : "rebuildrome:nile_valley";
        if (river < 18 + 8 * n && n > 0.55 && wet > 0.4 && warm < 0.6 && low(x, z)) return name("marsh");                              // wet meadows and reeds along the streams
        if (warm < 0.36) {
            if (wet < 0.44) return pick(n, "prairie", 3, "plains", 2, "sunflower_plains", 1);
            if (edge > 30) return pick(n, "fir_forest", 2, "forest", 2, "heather_fields", 1.2, "meadow", 0.8);
            if (warm < 0.13) return pick(n, low(x, z) ? "marsh" : "fir_forest", 0.7, "fir_forest", 1.6, "forest", 1.4, "heather_fields", 1.3, "taiga", 1);
            return pick(n, "fir_forest", 1, "forest", 2.6, "old_growth_birch_forest", 1, "plains", 1.8, "flower_forest", 0.6, "heather_fields", 0.7);
        }
        if (warm < 0.4) return edge > 30 ? pick(n, "forest", 2, "meadow", 1, "floral_ridges", 1) : pick(n, "birch_forest", 0.8, "forest", 1.6, "plains", 2, "lavender_fields", 1.1, "flower_forest", 0.7);
        if (wet > 0.7) return pick(n, "forest", 1.5, "cedar_thicket", 1, "cypress_fields", 1);
        if (wet > 0.45) return edge > 28 ? pick(n, "xeric_plains", 1.6, "floral_ridges", 1.4, "cypress_fields", 1.6, "oak_savanna", 0.8)
                : pick(n, "xeric_plains", 1.2, "cypress_fields", 2.4, "plains", 1.2, "lavender_fields", 0.6, "carnation_fields", 0.5, "forest", 0.8, "oak_savanna", 1);
        if (wet > 0.33) return pick(n, "shrubland", 1.2, "oak_savanna", 1.6, "flowering_shrubland", 0.8, "xeric_plains", 1.4);
        return pick(n, "wooded_drylands", 1.4, "savanna", 1.2, "arid_savanna", 0.9, "shrubland", 0.8);
    }

    private static String sea(double c, double warm) {
        boolean deep = c < -260;
        if (warm < 0.18) return name(deep ? "deep_cold_ocean" : "cold_ocean");
        if (warm < 0.4) return name(deep ? "deep_ocean" : "ocean");
        if (warm > 0.74 && !deep) return name("warm_ocean");
        return name(deep ? "deep_lukewarm_ocean" : "lukewarm_ocean");
    }

    /** What is found in the caves this many blocks below the surface; null = the landscape above goes on. */
    public String below(double x, double y, double z, double depth) {
        if (depth < 24) return null;
        if (y < -8 && MareMap.fbm(x / 170, z / 170, 2, 127) > (map.high(x, z) > 45 ? 0.05 : 0.42)) return "minecraft:deep_dark";
        double kind = MareMap.fbm(x / 150, (z + 0.6 * y) / 150, 2, 131);
        if (kind > 0.4) return "minecraft:lush_caves";
        return kind < -0.44 ? "minecraft:dripstone_caves" : null;
    }
}
