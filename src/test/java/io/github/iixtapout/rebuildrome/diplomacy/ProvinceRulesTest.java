package io.github.iixtapout.rebuildrome.diplomacy;

import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Tax;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Watch;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Work;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ProvinceRulesTest {
    /** {unrest at the end, days until citizens (or 999), highest unrest} after so many days. */
    private static double[] rule(int days, Tax tax, Watch watch, Figure governor, Set<Work> works, double far, int wars) {
        Random r = new Random(7);
        double u = ProvinceRules.START, l = 0, high = 0, roman = 999;
        for (int d = 1; d <= days; d++) {
            u = ProvinceRules.next(u, ProvinceRules.heading(tax, watch, governor, works, l, far, wars, 1), r.nextDouble() * 2 - 1);
            l = ProvinceRules.loyal(l, u, governor, works);
            high = Math.max(high, u);
            if (l >= ProvinceRules.CIVITAS && roman == 999) roman = d;
        }
        System.out.printf("[province] %s %s %s %s: unrest %.0f, highest %.0f, citizens on day %.0f%n", tax, watch, governor, works, u, high, roman);
        return new double[]{u, roman, high};
    }

    @Test
    void whoDoesNothingKeepsHisProvinceButGainsNothing() {
        double[] r = rule(100, Tax.USUAL, Watch.NONE, null, ProvinceRules.none(), 1200, 1);
        assertTrue(r[2] < ProvinceRules.WARNING && r[1] > 100, "neglect: " + r[0]);
        assertEquals(ProvinceRules.PER_RANK * 3, ProvinceRules.income(3, Tax.USUAL, null, ProvinceRules.none(), 0), "tribute as it always was");
    }

    @Test
    void greedWithoutSoldiersEndsInRevolt() {
        assertTrue(rule(30, Tax.HARD, Watch.NONE, null, ProvinceRules.none(), 1200, 1)[2] >= ProvinceRules.REVOLT);
        assertTrue(rule(60, Tax.HARD, Watch.LEGION, Figure.VARRO, ProvinceRules.none(), 1200, 1)[2] < ProvinceRules.WARNING);
        int greedy = ProvinceRules.income(3, Tax.HARD, Figure.VARRO, ProvinceRules.none(), 0) - ProvinceRules.pay(Watch.LEGION, Figure.VARRO, ProvinceRules.none()), usual = ProvinceRules.income(3, Tax.USUAL, null, ProvinceRules.none(), 0);
        assertTrue(greedy > usual, "hard rule brings " + greedy + ", the usual " + usual);
    }

    @Test
    void goodRuleMakesRomansOfThem() {
        double best = rule(120, Tax.MILD, Watch.NONE, Figure.NASO, EnumSet.allOf(Work.class), 1200, 0)[1], plain = rule(120, Tax.USUAL, Watch.NONE, Figure.MESSALLA, EnumSet.of(Work.TEMPLE), 1200, 1)[1];
        assertTrue(best >= 15 && best <= 40, "the best: day " + best);
        assertTrue(plain > best && plain <= 90, "with a temple: day " + plain);
    }

    @Test
    void whoBecameRomanStaysRoman() { assertEquals(ProvinceRules.CIVITAS, ProvinceRules.loyal(ProvinceRules.CIVITAS, 95, null, ProvinceRules.none())); }

    @Test
    void theFactorCanTakeAllUnrestAway() { assertEquals(0, ProvinceRules.heading(Tax.HARD, Watch.NONE, null, ProvinceRules.none(), 0, 3000, 5, 0)); }

    /** A building pays for itself within a few weeks, or it is not worth the way to the menu. */
    @Test
    void aMarketPaysForItself() {
        int with = ProvinceRules.income(3, Tax.USUAL, null, EnumSet.of(Work.MARKET), 0), without = ProvinceRules.income(3, Tax.USUAL, null, ProvinceRules.none(), 0);
        assertTrue(Work.MARKET.price / (double) (with - without) <= 20, (with - without) + " a day");
    }
}
