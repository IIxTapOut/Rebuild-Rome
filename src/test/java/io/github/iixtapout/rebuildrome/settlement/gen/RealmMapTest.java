package io.github.iixtapout.rebuildrome.settlement.gen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The rough regions of the realms: right enough to go there, too vague to find the king by. */
class RealmMapTest {
    private static final String[] PEOPLES = {"greek", "egyptian", "carthaginian", "gallic", "germanic", "scythian", "thracian", "illyrian"};

    /** Eight capitals as the search spreads them: at least 1,900 blocks apart. */
    private static List<Realms.Seat> seats(long seed) {
        Random r = new Random(seed);
        List<Realms.Seat> out = new ArrayList<>();
        while (out.size() < PEOPLES.length) {
            int x = r.nextInt(12000) - 6000, z = r.nextInt(12000) - 6000;
            if (out.stream().allMatch(s -> Math.hypot(s.x() - x, s.z() - z) >= 1900)) out.add(new Realms.Seat(PEOPLES[out.size()], x, z));
        }
        return out;
    }

    @Test
    void theCapitalLiesWithinButNotInTheMiddle() {
        for (long seed = 0; seed < 200; seed++) {
            var seats = seats(seed);
            var regions = RealmMap.of(seats, seed);
            assertEquals(seats.size(), regions.size());
            for (int i = 0; i < seats.size(); i++) {
                var s = seats.get(i);
                var r = regions.get(i);
                assertEquals(s.culture(), r.culture());
                assertTrue(r.contains(s.x(), s.z()), "world " + seed + ": " + s + " outside its realm");
                assertTrue(Math.hypot(r.x() - s.x(), r.z() - s.z()) >= RealmMap.LEAST_OFF - 1, "the name stands right over the capital");
                // nor does the middle of the drawn outline tell
                double cx = 0, cz = 0;
                for (int k = 0; k < r.xs().length; k++) { cx += r.xs()[k]; cz += r.zs()[k]; }
                assertTrue(r.contains(cx / r.xs().length, cz / r.xs().length));
            }
        }
    }

    @Test
    void realmsDoNotOverlap() {
        for (long seed = 0; seed < 60; seed++) {
            var regions = RealmMap.of(seats(seed), seed);
            Random r = new Random(seed);
            for (int k = 0; k < 4000; k++) {
                double x = r.nextInt(16000) - 8000, z = r.nextInt(16000) - 8000;
                assertTrue(regions.stream().filter(q -> q.contains(x, z)).count() <= 1, "two realms at " + x + " " + z);
            }
        }
    }

    @Test
    void theWayFromTheCapitalToTheNameDiffersFromWorldToWorld() {
        var seats = seats(1);
        int[] quarters = new int[4];
        for (long seed = 0; seed < 400; seed++) {
            var r = RealmMap.of(seats, seed).get(0);
            var again = RealmMap.of(seats, seed).get(0);
            assertArrayEquals(r.xs(), again.xs());                               // but never within one world
            quarters[(r.x() > seats.get(0).x() ? 1 : 0) + (r.z() > seats.get(0).z() ? 2 : 0)]++;
        }
        for (int q : quarters) assertTrue(q > 60, "always the same direction");
    }

    @Test
    void everyPeopleHasANameAndAColour() throws Exception {
        Path res = Path.of("src/main/resources");
        JsonObject de = JsonParser.parseString(Files.readString(res.resolve("assets/rebuildrome/lang/de_de.json"))).getAsJsonObject();
        JsonObject en = JsonParser.parseString(Files.readString(res.resolve("assets/rebuildrome/lang/en_us.json"))).getAsJsonObject();
        List<String> colours = new ArrayList<>();
        try (var files = Files.list(res.resolve("data/rebuildrome/rebuildrome/capital"))) {
            for (Path f : files.toList()) {
                String people = f.getFileName().toString().replace(".json", "");
                JsonObject town = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
                if (town.has("town")) continue;                                    // lies in the realm of its people
                assertTrue(de.has("rebuildrome.realm." + people) && en.has("rebuildrome.realm." + people), people + " has no name on the map");
                colours.add(JsonParser.parseString(Files.readString(f)).getAsJsonObject().get("map_color").getAsString());
            }
        }
        assertEquals(colours.size(), colours.stream().distinct().count(), "two realms in the same colour");
    }
}
