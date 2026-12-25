package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.God;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Offering;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Scroll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PlaceRulesTest {
    @Test
    void everyDayOtherPeopleBatheAndTheAnswerIsAlwaysAmongTheTopics() {
        Set<Figure> met = new HashSet<>();
        for (long day = 0; day < 40; day++) {
            var today = PlaceRules.bathers(99, day);
            assertEquals(PlaceRules.GUESTS, new HashSet<>(today).size());
            assertEquals(today, PlaceRules.bathers(99, day), "the same people all day long");
            assertFalse(today.contains(Figure.CORNELIA) || today.contains(Figure.SYRUS));
            met.addAll(today);
            for (Figure f : today) {
                var topics = PlaceRules.topics(f, 99, day);
                assertEquals(PlaceRules.OFFERED, new HashSet<>(topics).size());
                assertEquals(1, topics.stream().filter(t -> PlaceRules.taste(f, t) > 0).count(), f + " " + topics);
                assertEquals(1, topics.stream().filter(t -> PlaceRules.taste(f, t) < 0).count(), f + " " + topics);
            }
        }
        assertEquals(10, met.size());
    }

    @Test
    void guessingBringsLittleKnowingBringsFriends() {
        double blind = 0;
        for (var t : PlaceRules.topics(Figure.VARRO, 1, 1)) blind += PlaceRules.pleased(Figure.VARRO, t, true) / 4.0;
        assertTrue(blind > 0 && blind < 2.5, "blind " + blind);
        assertEquals(PlaceRules.LOVED + PlaceRules.FRESH, PlaceRules.pleased(Figure.VARRO, PlaceRules.Topic.WAR, true));
    }

    @Test
    void theGodsAnswerMoreOftenIfOneBringsMore() {
        double before = 0;
        for (Offering o : Offering.values()) {
            double c = PlaceRules.favourable(o, 0, false);
            assertTrue(c > before && PlaceRules.favourable(o, 2, true) > c && PlaceRules.favourable(o, 2, true) < 1);
            before = c;
        }
        assertEquals(2, PlaceRules.omen(0.1, 0.6));
        assertEquals(1, PlaceRules.omen(0.7, 0.6));
        assertEquals(0, PlaceRules.omen(0.95, 0.6));
    }

    @Test
    void readingAddsUp() {
        var all = PlaceRules.boons(EnumSet.allOf(Scroll.class), God.CERES);
        assertEquals(0.4, all.get("industry"), 1e-9);
        assertEquals(8, all.get("votes"), 1e-9);
        assertTrue(PlaceRules.boons(EnumSet.noneOf(Scroll.class), null).isEmpty());
    }

    @Test
    void hands() {
        assertTrue(PlaceRules.worth(new int[]{1, 1, 1}) > PlaceRules.worth(new int[]{6, 6, 5}));
        assertTrue(PlaceRules.worth(new int[]{1, 2, 1}) > PlaceRules.worth(new int[]{6, 5, 4}));
        assertTrue(PlaceRules.worth(new int[]{4, 6, 4}) > PlaceRules.worth(new int[]{4, 4, 5}));
        assertTrue(PlaceRules.worth(new int[]{5, 5, 1}) > PlaceRules.worth(new int[]{4, 4, 6}));
    }

    /** A sensible player loses a little in the long run, but not much: it is a game, not a source of money. */
    @Test
    void diceAreNearlyFair() {
        Random r = new Random(5);
        int won = 0, n = 200000;
        for (int g = 0; g < n; g++) {
            int[] mine = {1 + r.nextInt(6), 1 + r.nextInt(6), 1 + r.nextInt(6)}, his = {1 + r.nextInt(6), 1 + r.nextInt(6), 1 + r.nextInt(6)};
            boolean pair = mine[0] == mine[1] || mine[1] == mine[2] || mine[0] == mine[2];
            int best = Math.max(mine[0], Math.max(mine[1], mine[2]));
            boolean kept = false;
            for (int k = 0; k < 3; k++) {
                boolean twin = mine[k] == mine[(k + 1) % 3] || mine[k] == mine[(k + 2) % 3];
                if (pair ? twin : !kept && mine[k] == best) { kept = true; continue; }
                mine[k] = 1 + r.nextInt(6);
                if (pair) break;
            }
            int goal = PlaceRules.worth(mine);
            boolean[] more = PlaceRules.again(his, goal);
            for (int k = 0; k < 3; k++) if (more[k]) his[k] = 1 + r.nextInt(6);
            won += Integer.compare(goal, PlaceRules.worth(his));
        }
        double edge = won / (double) n;
        System.out.println("[dice] a stake brings " + edge);
        assertTrue(edge < 0.03 && edge > -0.2, "edge " + edge);
    }
}
