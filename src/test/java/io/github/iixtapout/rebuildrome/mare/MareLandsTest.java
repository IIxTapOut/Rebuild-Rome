package io.github.iixtapout.rebuildrome.mare;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The names stand where the real mountains and countries are; the places are worked out here from longitude and latitude, not from the drawing. */
class MareLandsTest {
    private static final MareLands LANDS = MareLands.get();

    private static void near(String id, String town, int most) {
        var t = java.util.stream.StreamSupport.stream(MareMapTest.PLACES.getAsJsonArray("towns").spliterator(), false).map(e -> e.getAsJsonObject())
                .filter(o -> o.get("name").getAsString().equals(town)).findFirst().orElseThrow();
        var land = LANDS.all.stream().filter(l -> l.id().equals(id)).findFirst().orElseThrow();
        double d = land.distance(t.get("x").getAsInt(), t.get("z").getAsInt());
        assertTrue(d < most, land.latin() + " lies " + (int) d + " blocks from " + town);
    }

    @Test
    void mountainsStandBesideTheirTowns() {
        near("alpes", "Veldidena", 260);
        near("apenninus", "Reate", 220);
        near("pyrenaei", "Pompelo", 260);
        near("dinarici", "Skodra", 420);
        near("olympus", "Larissa", 420);
        near("haemus", "Kabyle", 330);
        near("carpates", "Sarmizegetusa", 420);
        near("cebenna", "Nemausus", 330);
        near("vosegus", "Vesontio", 260);
        near("hercynia", "Lupfurdum", 420);
        near("abnoba", "Argentorate", 330);
        near("atlas", "Vescera", 420);
        near("solorius", "Malaka", 420);
        near("cantabri", "Asturica", 420);
        near("taurus", "Tyana", 420);
        near("paryadres", "Trapezus", 420);
        near("caucasus", "Pityus", 420);
        near("libanus", "Byblos", 260);
        near("ida", "Knossos", 260);
        near("troodos", "Kition", 260);
        near("taygetus", "Sparta", 260);
    }
}
