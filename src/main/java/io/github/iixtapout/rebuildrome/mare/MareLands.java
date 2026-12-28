package io.github.iixtapout.rebuildrome.mare;

import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The names of the drawn world: seas, rivers, lakes, mountains, islands and countries (tools/world/landmarks.py). Knows whose land or water a place is.
 * Needs nothing of the game, so that both sides and the tests can use it.
 */
public final class MareLands {
    /**
     * @param kind   sea, river, lake, mountain, volcano, rock, gorge, oasis, island, land
     * @param at     points that belong to it, x and z in turn; {@code reach} = how far from them it goes
     * @param weight 3 = on the map from afar, 2 = from near, 1 = not at all
     * @param labels indices of the points where its name stands
     */
    public record Land(String id, String kind, String latin, int[] at, int reach, int weight, int[] labels) {
        double distance(double x, double z) {
            double best = 1e9;
            for (int i = 0; i < at.length; i += 2) best = Math.min(best, Math.hypot(at[i] - x, at[i + 1] - z));
            return best;
        }

        boolean is(String k) { return kind.equals(k); }

        public String key() { return "rebuildrome.mare.land." + id; }
    }

    public final List<Land> all;

    MareLands(InputStream file) throws IOException {
        List<Land> l = new ArrayList<>();
        try (var in = new InputStreamReader(file, StandardCharsets.UTF_8)) {
            for (var e : JsonParser.parseReader(in).getAsJsonArray()) {
                var o = e.getAsJsonObject();
                l.add(new Land(o.get("id").getAsString(), o.get("kind").getAsString(), o.get("latin").getAsString(), ints(o.getAsJsonArray("at")), o.get("reach").getAsInt(), o.get("weight").getAsInt(),
                        ints(o.getAsJsonArray("labels"))));
            }
        }
        all = List.copyOf(l);
    }

    private static int[] ints(com.google.gson.JsonArray a) {
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsInt();
        return out;
    }

    private static MareLands known;

    public static synchronized MareLands get() {
        if (known == null)
            try {
                known = new MareLands(MareLands.class.getResourceAsStream("/data/rebuildrome/rebuildrome/mare/lands.json"));
            } catch (IOException e) {
                throw new IllegalStateException("The names of the Mediterranean cannot be read", e);
            }
        return known;
    }

    /** Seas that belong to the Mediterranean: whoever sees his first one has reached that, too. */
    static boolean inner(Land sea) {
        return switch (sea.id) { case "atlantic", "biscay", "channel", "north_sea", "pontus", "maeotis", "arabicus", "persicus", "suebicum" -> false; default -> true; };
    }

    /** What lies here: a volcano or a river before the country it is in, the sea by its nearest part; null = nothing with a name. */
    public Land at(MareMap map, double x, double z) {
        for (Land l : all) if ((l.is("volcano") || l.is("rock") || l.is("gorge") || l.is("oasis")) && l.distance(x, z) < l.reach * 0.95) return l;
        double coast = map.coast(x, z), river = map.river(x, z);
        if (river < 7) {
            Land r = nearest(x, z, 1, "lake");
            if (r == null) r = nearest(x, z, 1, "river");
            if (r != null) return r;
        }
        if (coast < -14) return nearest(x, z, 1.6, "sea");
        if (coast < 6) return null;                                       // on the beach nobody has arrived yet
        if (map.high(x, z) > 42) {
            Land m = nearest(x, z, 1, "mountain");
            if (m != null) return m;
        }
        Land i = nearest(x, z, 1, "island");
        return i != null ? i : nearest(x, z, 1, "land");
    }

    private Land nearest(double x, double z, double more, String kind) {
        Land best = null;
        double least = 1;
        for (Land l : all) {
            if (!l.is(kind) || l.reach == 0) continue;
            double d = l.distance(x, z) / (l.reach * more);
            if (d < least) { least = d; best = l; }
        }
        return best;
    }
}
