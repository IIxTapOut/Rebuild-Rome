package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.race.Race;
import io.github.iixtapout.rebuildrome.rome.race.Track;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class RaceTest {
    @Test void the_track_closes() {
        for (int leg = 0; leg < 4; leg++) {
            double[] a = Track.at(leg, 1, 8), b = Track.at((leg + 1) % 4, 0, 8);
            assertEquals(a[0], b[0], 1e-9);
            assertEquals(a[1], b[1], 1e-9);
            assertEquals(0, Math.IEEEremainder(a[2] - b[2], 360), 1e-9);
        }
    }

    /** Seven laps in about two minutes, some come home, there is something to see. */
    @Test void races_are_worth_watching() {
        int crashes = 0, leads = 0, time = 0, n = 60;
        double close = 0;
        var winners = new HashSet<Integer>();
        for (int k = 0; k < n; k++) {
            Race r = new Race(Race.form(k), k * 31L);
            double last = 0;
            while (!r.over() && r.age < 9000) {
                r.tick();
                for (Race.Car c : r.cars) assertTrue(c.r >= Track.INNER - 0.01 && c.r <= Track.OUTER + 0.01, "off the track: " + c.r);
            }
            assertTrue(r.over(), "never ends");
            assertTrue(r.home.size() >= 3, "home: " + r.home.size());
            crashes += r.cars.size() - r.home.size();
            leads += (int) r.news.stream().filter(x -> x == Race.News.LEAD).count();
            time += r.home.getFirst().time;
            close += r.home.get(1).time - r.home.get(0).time;
            winners.add(r.home.getFirst().number);
        }
        System.out.printf("[Race] %.0f s, %.1f crashes, %.1f changes of the lead, %.1f s between first and second, %d different winners%n", time / 20.0 / n, crashes / (double) n, leads / (double) n, close / 20 / n, winners.size());
        assertTrue(time / 20.0 / n > 90 && time / 20.0 / n < 170);
        assertTrue(crashes / (double) n > 0.5 && crashes / (double) n < 3.5);
        assertTrue(leads / (double) n > 2);
        assertTrue(winners.size() >= 6);
    }

    /** The odds are worth their money: nobody is safe, nobody is hopeless. */
    @Test void chances_are_fair() {
        double best = 0, least = 1;
        for (int d = 0; d < 12; d++) {
            double[] w = Race.chances(Race.form(d * 5 + 4), d, 60);
            assertEquals(1, w[0] + w[1] + w[2] + w[3], 0.08);
            for (double x : w) { best = Math.max(best, x); least = Math.min(least, x); }
        }
        System.out.printf("[Race] chances %.2f to %.2f%n", least, best);
        assertTrue(best < 0.93, "a sure thing: " + best);
    }

    /** A player who only whips flies out of the turns; one who drives with sense keeps up. */
    @Test void a_player_can_win_and_can_lose() {
        int wins = 0, madWins = 0, madOut = 0, n = 60;
        for (int k = 0; k < n; k++) for (int mad = 0; mad < 2; mad++) {
            Race r = new Race(Race.form(k), k * 17L);
            Race.Car me = r.cars.get(4);
            me.reins = new Race.Reins();
            while (me.driving() && r.age < 9000) {
                boolean turn = me.leg % 2 == 1, near = me.leg % 2 == 0 && me.share > 0.86;
                me.reins.whip = mad == 1 ? 1 : turn || near ? (me.speed() > 0.7 ? -1 : 0) : me.breath > 0.25 && me.share < 0.75 ? 1 : 0;
                me.reins.steer = me.r > 6.6 ? 0.8 : 0;
                r.tick();
            }
            if (me.place == 0) { if (mad == 1) madWins++; else wins++; }
            if (mad == 1 && me.down > 0) madOut++;
        }
        System.out.printf("[Race] player: %d of %d with sense, %d with the whip alone (%d wrecks)%n", wins, n, madWins, madOut);
        assertTrue(wins >= n * 0.12 && wins <= n * 0.75, "wins " + wins);
        assertTrue(madWins < wins, "the whip alone does it: " + madWins);
    }

    @Test void the_week_has_something_every_day() {
        for (Calendar.Event e : Calendar.Event.values()) assertTrue(Calendar.until(e, 0) <= Calendar.DAYS * 24000L, e + " never comes");
        assertEquals(0, Calendar.until(Calendar.Event.GAMES, 2 * 24000 + 7000));
        assertEquals(24000 + 2000 - 7000, Calendar.until(Calendar.Event.FORUM, 2 * 24000 + 7000));
        assertEquals("6:00", Calendar.clock(0));
        assertEquals("12:36", Calendar.clock(6600));
        assertEquals("5:59", Calendar.clock(23999));
    }
}
