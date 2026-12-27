package io.github.iixtapout.rebuildrome.city.plan;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.iixtapout.rebuildrome.mare.MareMap;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The cities drawn for "Mare Nostrum" on the very land they will stand on. With -Dtowns.out=<folder> their maps are painted. */
class TownPlansTest {
    private static final Map<String, String> CAPITALS = Map.of("athenai", "greek", "karthago", "carthaginian", "memphis", "egyptian", "bibracte", "gallic", "marobudum", "germanic", "skodra", "illyrian", "sarmizegetusa", "thracian", "gelonos", "scythian");
    private static final String DATA = "/data/rebuildrome/rebuildrome/";

    private static InputStream open(String file) { return TownPlansTest.class.getResourceAsStream(DATA + file); }

    private static JsonObject json(String file) { return JsonParser.parseReader(new InputStreamReader(open(file), StandardCharsets.UTF_8)).getAsJsonObject(); }

    static MareMap map() throws IOException {
        var o = json("mare/places.json");
        var v = o.getAsJsonArray("volcanoes").asList().stream().map(e -> e.getAsJsonObject()).map(q -> new MareMap.Volcano(q.get("id").getAsString(), q.get("x").getAsInt(), q.get("z").getAsInt(),
                q.get("height").getAsInt(), q.get("radius").getAsInt(), q.get("crater").getAsInt())).toArray(MareMap.Volcano[]::new);
        return new MareMap(f -> open("mare/" + f), o.get("step").getAsInt(), o.get("x").getAsInt(), o.get("z").getAsInt(), v);
    }

    @Test
    void everyDrawnCityFitsItsPlace() throws IOException {
        MareMap mare = map();
        String out = System.getProperty("towns.out"), only = System.getProperty("towns.only", ".*");
        if (out != null) Files.createDirectories(Path.of(out));
        List<String> wrong = new ArrayList<>();
        for (var e : json("mare/places.json").getAsJsonArray("towns")) {
            var t = e.getAsJsonObject();
            String id = t.get("id").getAsString();
            if (t.get("rank").getAsInt() < 2 || id.equals("roma") || !id.matches(only)) continue;
            int radius = json("capital/" + CAPITALS.getOrDefault(id, id) + ".json").get("radius").getAsInt(), half = radius + 62, w = 2 * half + 1, x0 = t.get("x").getAsInt() - half, z0 = t.get("z").getAsInt() - half;
            int[] ground = new int[w * w], water = new int[w * w];
            for (int z = 0; z < w; z++) for (int x = 0; x < w; x++) {
                ground[z * w + x] = (int) Math.floor(mare.surface(x0 + x, z0 + z));
                water[z * w + x] = ground[z * w + x] < MareMap.SEA - 1 ? MareMap.SEA - 1 : CityMap.DRY;
            }
            CityMap land = new CityMap(new HeightGrid(w, w, ground), water, null);
            CityCore core = Program.core(id);
            CityPlan p = CityPlanner.plan(land, half, half, Program.city(id, "/town_sizes.txt"), new CityPlanner.Params(radius, true, true, 0, core));
            if (p == null) { wrong.add(id + ": no plan"); continue; }
            PlanCheck c = new PlanCheck(land, p);
            Set<String> have = new HashSet<>();
            p.lots.forEach(l -> have.add(l.wish().id()));
            long drawn = core.quarters().stream().flatMap(List::stream).flatMap(s -> s.blocks().stream()).mapToLong(b -> b.lots().size()).sum();
            List<String> missing = core.quarters().stream().flatMap(List::stream).flatMap(s -> s.blocks().stream()).flatMap(b -> b.lots().stream()).map(CityCore.Site::id).distinct().filter(i -> !have.contains(i)).toList();
            System.out.printf("%-14s %3d of %3d wishes, %2d drawn, %d gates, %s%s%n", id, p.lots.size(), Program.city(id, "/town_sizes.txt").size(), drawn, p.wall.gates().size(), c, missing.isEmpty() ? "" : ", MISSING " + missing);
            if (out != null) CityBench.draw(p.land(land), p, new File(out, id + ".png"), id + "  " + c);
            if (!missing.isEmpty() || !c.faults.isEmpty() || p.wall.gates().size() < 2) wrong.add(id + ": missing " + missing + ", faults " + c.faults + ", gates " + p.wall.gates().size());
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
}
