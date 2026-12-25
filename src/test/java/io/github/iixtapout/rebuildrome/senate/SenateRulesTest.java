package io.github.iixtapout.rebuildrome.senate;

import io.github.iixtapout.rebuildrome.senate.SenateRules.Motion;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SenateRulesTest {
    private static int votes(int favour, double standing, Office office, double won) {
        double[] s = new double[3];
        for (Party p : Party.values()) s[p.ordinal()] = SenateRules.share(favour, standing, SenateRules.attitude(office, p), won);
        return SenateRules.votes(s, 0);
    }

    @Test void the_benches_add_up() {
        assertEquals(SenateRules.SEATS, Party.OPTIMATES.seats + Party.POPULARES.seats + Party.MILITARES.seats);
        assertEquals(300, SenateRules.votes(new double[]{1, 1, 1}, 1));
        assertFalse(SenateRules.carried(150));
        assertTrue(SenateRules.carried(151));
    }

    /** Who just meets the conditions has to court the parties; who has done much for Rome wins without. */
    @Test void elections_are_open() {
        for (Office o : new Office[]{Office.QUAESTOR, Office.AEDILE, Office.PRAETOR, Office.CONSUL}) {
            int bare = votes(5, o.standing, o, 0), courted = votes(5, o.standing, o, 2 * SenateRules.GIFT), famous = votes(35, o.standing + 15, o, 0);
            assertTrue(bare < 165, o + " falls into one's lap: " + bare);
            assertTrue(bare > 95, o + " is hopeless: " + bare);
            assertTrue(courted > 145, o + " cannot be won by courting: " + courted);
            assertTrue(SenateRules.carried(famous), o + " is refused to a man everybody loves: " + famous);
        }
    }

    @Test void every_motion_has_friends_and_foes() {
        for (Motion m : Motion.values()) {
            double most = -9, least = 9;
            for (Party p : Party.values()) { most = Math.max(most, m.attitude(p)); least = Math.min(least, m.attitude(p)); }
            assertTrue(most - least >= 0.1, m + " leaves them all cold");
        }
        assertNull(SenateRules.next(Office.CONSUL.ordinal()));
        assertEquals(Office.QUAESTOR, SenateRules.next(0));
    }

    @Test void values_stay_in_their_bounds() {
        assertEquals(100, SenateRules.standing(140));
        assertEquals(-50, SenateRules.favour(-300));
        assertEquals(0, SenateRules.losses(0, 12));
        assertTrue(SenateRules.losses(12, 12) <= 8);
        assertTrue(SenateRules.pay(SenateRules.Task.CAMPS, 5) > SenateRules.pay(SenateRules.Task.CAMPS, 0));
    }
}
