package io.github.iixtapout.rebuildrome.music;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TunesTest {
    private static final List<String> PEOPLES = List.of("roman", "greek", "carthaginian", "egyptian", "gallic", "germanic", "thracian", "scythian", "illyrian");

    @Test
    void every_people_has_music_and_every_piece_its_file_and_title() throws Exception {
        Path assets = Path.of("src/main/resources/assets/rebuildrome");
        String sounds = Files.readString(assets.resolve("sounds.json"), StandardCharsets.UTF_8);
        for (String p : PEOPLES) assertTrue(Tunes.ALL.stream().filter(t -> t.people().equals(p)).count() >= 2, p);
        for (Tunes.Tune t : Tunes.ALL) {
            Path f = assets.resolve("sounds/music/" + t.id() + ".ogg");
            assertTrue(Files.size(f) > 200_000, t.id());
            assertTrue(sounds.contains("\"music." + t.id() + "\"") && sounds.contains("rebuildrome:music/" + t.id()), t.id());
            for (String l : List.of("de_de", "en_us")) assertTrue(Files.readString(assets.resolve("lang/" + l + ".json"), StandardCharsets.UTF_8).contains("\"rebuildrome.music." + t.id() + "\""), l + " " + t.id());
        }
    }

    @Test
    void fits_the_place_and_the_hour_and_never_the_same_twice() {
        Random r = new Random(4);
        for (String p : PEOPLES) for (int size = 0; size < 3; size++) for (boolean night : new boolean[]{false, true}) {
            String last = "";
            Map<String, Integer> heard = new HashMap<>();
            for (int i = 0; i < 300; i++) {
                Tunes.Tune t = Tunes.next(p, size, night, last, r.nextDouble());
                assertNotNull(t);
                assertEquals(p, t.people());
                assertNotEquals(last, t.id());
                assertTrue(night || t.mood() != Tunes.Mood.NIGHT);
                assertTrue(!night || t.mood() != Tunes.Mood.LIVELY);
                heard.merge(last = t.id(), 1, Integer::sum);
            }
            assertTrue(heard.size() >= 2, p + size + night);
        }
        assertNull(Tunes.next("bandit", 0, false, "", 0.5));
    }
}
