package io.github.iixtapout.rebuildrome.mare;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The climate zones: what grows around a place has to fit its people. */
class MareClimateTest {
    private static final MareClimate CLIMATE = new MareClimate(MareMapTest.MAP);

    private static Map<String, Integer> around(String town, int r) {
        var t = MareMapTest.PLACES.getAsJsonArray("towns").asList().stream().map(e -> e.getAsJsonObject()).filter(o -> o.get("name").getAsString().equals(town)).findFirst().orElseThrow();
        Map<String, Integer> out = new HashMap<>();
        int n = 0;
        for (int dz = -r; dz <= r; dz += 16) for (int dx = -r; dx <= r; dx += 16) {
            String b = CLIMATE.surface(t.get("x").getAsInt() + dx, t.get("z").getAsInt() + dz);
            assertTrue(MareClimate.BIOMES.containsKey(b), "unknown: " + b);
            if (b.contains("ocean")) continue;
            n++;
            out.merge(b.substring(b.indexOf(':') + 1), 1, Integer::sum);
        }
        int all = n;
        out.replaceAll((k, v) -> 100 * v / all);
        System.out.println(town + " " + out);
        return out;
    }

    private static int share(Map<String, Integer> m, String... of) { int s = 0; for (String k : of) s += m.getOrDefault(k, 0); return s; }

    @Test
    void landscapesFitTheirPeople() {
        assertTrue(share(around("Memphis", 500), "desert", "drylands", "dusty_slopes", "arid_highlands", "arid_savanna") > 35);
        assertTrue(share(around("Memphis", 140), "nile_valley", "marsh", "tropical_shores", "lush_river") > 18, "no green on the Nile");
        for (String s : new String[]{"Roma", "Pompeji", "Athenai", "Sparta", "Karthago", "Syrakusai"}) {
            var m = around(s, 400);
            assertTrue(share(m, "desert", "snowy_slopes", "taiga", "fir_forest", "prairie") <= 5, s);
            assertTrue(share(m, "cypress_fields", "xeric_plains", "oak_savanna", "plains", "lavender_fields", "carnation_fields", "floral_ridges", "forest") > 55, s);
        }
        assertTrue(share(around("Marobudum", 400), "forest", "fir_forest", "plains", "heather_fields", "old_growth_birch_forest", "flower_forest") > 85);
        assertTrue(share(around("Gelonos", 400), "prairie", "plains", "sunflower_plains") > 85);
    }

    @Test
    void theAlpsAreWhiteAndTheVolcanoesBare() {
        int snow = 0, n = 0;
        for (int z = MareMapTest.MAP.minZ(); z < MareMapTest.MAP.maxZ(); z += 32) for (int x = MareMapTest.MAP.minX(); x < MareMapTest.MAP.maxX(); x += 32) {
            if (MareMapTest.MAP.high(x, z) < 175) continue;
            n++;
            if (CLIMATE.surface(x, z).matches(".*(snowy_slopes|jagged_peaks)")) snow++;
        }
        assertTrue(n > 50 && snow > 0.9 * n, snow + " of " + n);
        for (MareMap.Volcano v : MareMapTest.MAP.volcanoes()) assertEquals("minecraft:stony_peaks", CLIMATE.surface(v.x(), v.z()));
    }
}
