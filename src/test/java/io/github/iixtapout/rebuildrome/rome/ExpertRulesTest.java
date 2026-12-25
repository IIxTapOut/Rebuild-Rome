package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.military.veteran.VeteranRules;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Mission;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Trait;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExpertRulesTest {
    @Test
    void withoutAnybodyNothingChanges() {
        assertEquals(0, ExpertRules.drill(0));
        assertEquals(0, ExpertRules.recruit(0));
        for (double one : new double[]{ExpertRules.heal(0), ExpertRules.wound(0), ExpertRules.goods(0), ExpertRules.yield(0), ExpertRules.pay(0)}) assertEquals(1, one);
    }

    @Test
    void theBetterTheManTheMoreHeBringsAndCosts() {
        for (int l = 1; l <= ExpertRules.BEST; l++) {
            assertTrue(ExpertRules.wage(l, Trait.PLAIN, 1) > (l == 1 ? 0 : ExpertRules.wage(l - 1, Trait.PLAIN, 1)));
            assertTrue(ExpertRules.wage(l, Trait.THRIFTY, 1) <= ExpertRules.wage(l, Trait.PLAIN, 1) && ExpertRules.wage(l, Trait.PROUD, 1) >= ExpertRules.wage(l, Trait.PLAIN, 1));
            assertTrue(ExpertRules.drill(l) > ExpertRules.drill(l - 1) && ExpertRules.heal(l) > ExpertRules.heal(l - 1) && ExpertRules.yield(l) > ExpertRules.yield(l - 1));
            assertTrue(ExpertRules.goods(l) < ExpertRules.goods(l - 1) && ExpertRules.pay(l) < ExpertRules.pay(l - 1) && ExpertRules.wound(l) < ExpertRules.wound(l - 1));
            assertTrue(ExpertRules.success(Mission.BURN, l) > (l == 1 ? 0.5 : ExpertRules.success(Mission.BURN, l - 1)));
        }
    }

    /** Drill alone makes no Princeps: for that a man has to fight. */
    @Test
    void drillNeverPromotes() {
        assertTrue(ExpertRules.drillMost(ExpertRules.BEST) < VeteranRules.needed(VeteranRules.PROMOTION));
        assertTrue(VeteranRules.rank(ExpertRules.recruit(ExpertRules.BEST)) >= 1, "the best centurion sends no Tiro into battle");
    }

    @Test
    void everyOfficeBringsAPlace() {
        assertEquals(1, ExpertRules.places(0));
        assertEquals(5, ExpertRules.places(4));
        assertEquals(5, ExpertRules.places(9));
    }
}
