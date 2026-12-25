package io.github.iixtapout.rebuildrome.rome;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.iixtapout.rebuildrome.rome.affairs.Affair;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairRules;
import io.github.iixtapout.rebuildrome.rome.affairs.Option;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The people of Rome and what happens there: every way out can be read and taken, and nobody is lost for good. */
class AffairTest {
    private static final Set<Option.Kind> HARD = EnumSet.of(Option.Kind.NEEDS_STANDING, Option.Kind.NEEDS_REGARD, Option.Kind.NEEDS_CITY, Option.Kind.COST, Option.Kind.GOODS, Option.Kind.LENT);

    private static JsonObject lang(String name) throws Exception {
        try (var in = new InputStreamReader(AffairTest.class.getResourceAsStream("/assets/rebuildrome/lang/" + name + ".json"), StandardCharsets.UTF_8)) { return JsonParser.parseReader(in).getAsJsonObject(); }
    }

    @Test
    void doingNothingIsAlwaysPossible() {
        for (Affair a : Affair.values()) {
            assertTrue(a.options.size() >= 3, a + " has too few ways out");
            assertTrue(a.last().lines.stream().noneMatch(l -> HARD.contains(l.kind())), a + ": the last way out must be free");
            assertEquals(a.options.size(), a.options.stream().map(o -> o.id).distinct().count(), a + ": two options with one name");
            for (Option o : a.options) assertFalse(o.lines.isEmpty() && o.done.isEmpty(), a + "/" + o.id + " has no consequences");
        }
    }

    @Test
    void everythingHasItsWords() throws Exception {
        for (String l : List.of("de_de", "en_us")) {
            JsonObject t = lang(l);
            for (Affair a : Affair.values()) {
                for (String k : List.of("title", "text", "chronicle")) assertTrue(t.has(a.key(k)), l + " " + a.key(k));
                for (Option o : a.options) {
                    assertTrue(t.has(a.key(o.id)) && t.has(a.key(o.id + ".done")), l + " " + a.key(o.id));
                    if (!o.done.isEmpty()) assertTrue(t.has(a.key(o.id + ".kept")), l + " " + a.key(o.id + ".kept"));
                }
            }
            for (Figure f : Figure.values()) for (String k : List.of("", "short", "role", "greet.0", "greet.1", "greet.2", "greet.3", "about.0", "about.1", "thanks", "delighted")) assertTrue(t.has(f.key(k)), l + " " + f.key(k));
            for (Figure f : Figure.values()) if (f.votes > 0) assertTrue(t.has(f.key("swears")), l + " " + f.key("swears"));
        }
    }

    @Test
    void giftsWinFriendsSlowly() {
        int regard = 0, days = 0;
        while (regard < FigureRules.FRIEND) { regard += FigureRules.gift(regard, false, 20) + FigureRules.TALK * FigureRules.GIFT_DAYS; days += FigureRules.GIFT_DAYS; }
        assertTrue(days >= 6 && days <= 16, "a friend after " + days + " days");
        assertTrue(FigureRules.gift(60, true, 0) < FigureRules.gift(0, true, 0));
        assertTrue(FigureRules.gift(-60, true, 0) >= 1);
    }

    @Test
    void friendsDecideNarrowVotesButNotEverything() {
        int all = 0;
        for (Figure f : Figure.values()) all += FigureRules.votes(f.votes, 100);
        assertTrue(all >= 45 && all <= 75, all + " votes of all friends together");
        assertEquals(-FigureRules.votes(16, 60), FigureRules.votes(16, -60));
        assertEquals(0, FigureRules.votes(18, 0));
    }

    @Test
    void theRivalKeepsUpButDoesNotRunAway() {
        int his = 0, since = 0;
        for (int day = 0; day < 200; day++) { int to = FigureRules.climbs(his, 1, day, since); if (to != his) { his = to; since = day; } }
        assertEquals(2, his);
        assertTrue(FigureRules.against(0, 25, 1) <= 20 && FigureRules.against(4, 100, 1) <= 55);
        assertEquals(0, FigureRules.against(3, 80, 0));
    }

    @Test
    void somethingHappensEveryFewDays() {
        assertTrue(AffairRules.pause(1, 0) == 3 && AffairRules.pause(1, 1) == 4);
        assertTrue(AffairRules.pause(3, 0) >= AffairRules.TIME);
        assertTrue(AffairRules.pause(0, 1) > 100000);
    }
}
