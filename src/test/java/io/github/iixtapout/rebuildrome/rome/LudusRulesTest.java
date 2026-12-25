package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Grade;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Terms;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class LudusRulesTest {
    /** 24 days of practice with the main thing in the morning. */
    private static double[] trained(int talent, double lessons, int days, boolean paid) {
        double[] v = {15, 15, 15};
        for (int d = 0; d < days; d++) for (int i = 0; i < 3; i++) v[i] += LudusRules.practice(v[i], talent, lessons, i == d / 8 % 3, paid);
        return v;
    }

    private static double sum(double[] v) { return v[0] + v[1] + v[2]; }

    @Test
    void practice_makes_masters_but_not_of_everybody() {
        double none = sum(trained(0, 0, 60, true)), much = sum(trained(3, 0, 60, true)), taught = sum(trained(3, 3, 60, true)), hungry = sum(trained(3, 0, 60, false));
        assertTrue(none <= 3 * 55 + 0.01 && much > none + 40, none + " " + much);
        assertTrue(taught > much && hungry < much * 0.75, taught + " " + much + " " + hungry);
        for (double v : trained(1, 3, 400, true)) assertTrue(v <= LudusRules.most(1) + 1e-6, "above his talent: " + v);
        double week = sum(trained(2, 0, 8, true)) - 45;
        assertTrue(week > 20 && week < 60, "a week brings " + week);
    }

    @Test
    void the_better_man_wins_more_often() {
        assertEquals(0.5, LudusRules.chance(0.5, 1, 1), 1e-9);
        double usual = LudusRules.strength(30, 30), good = LudusRules.strength(80, 80);
        assertEquals(1, usual, 0.02);
        double p = LudusRules.chance(0.5, good, usual);
        assertTrue(p > 0.85 && p < 0.98, "p " + p);
        // measured: 1.4 times as hard blows win seven times out of ten
        double hard = LudusRules.chance(0.5, Math.pow(1.4, 0.61), 1);
        assertEquals(0.72, hard, 0.04);
        assertTrue(LudusRules.chance(0.3, good, usual) < p && LudusRules.chance(0.999, 5, 0.2) <= 0.97);
        for (double rating : new double[]{0.9, 1.2, 1.5}) {
            double s = LudusRules.skill(1.2, rating);
            assertEquals(Math.clamp(rating, 1.2 * LudusRules.strength(0, 0), 1.2 * LudusRules.strength(100, 100)), 1.2 * LudusRules.strength(s, s), 0.01);
        }
    }

    @Test
    void money_covers_the_keep_of_who_fights_now_and_then() {
        int purse = LudusRules.purse(1.1, Terms.DUEL, 10, 30, false);
        assertTrue(purse > 15 && purse < 45, "purse " + purse);
        // three men, one fight every other day, half of them won
        double income = (0.5 * purse + 0.5 * LudusRules.consolation(purse)) / 2, keep = 3 * LudusRules.keep(Grade.TIRO);
        assertTrue(income > keep, income + " against " + keep);
        assertTrue(LudusRules.purse(1.1, Terms.LAST, 10, 30, false) > 2 * purse && LudusRules.purse(1.1, Terms.DUEL, 90, 90, true) > 2 * purse);
        assertTrue(LudusRules.price(60) < LudusRules.price(0) && LudusRules.asks(50, 60) >= 50);
        assertTrue(LudusRules.build(1) == 0 && LudusRules.build(2) > 0 && LudusRules.build(4) == 0 && LudusRules.cells(3) == 7);
    }

    @Test
    void fame_comes_and_goes() {
        double f = 0;
        for (int k = 0; k < 6; k++) f = LudusRules.fame(f, true, 1, 1, 30, Terms.DUEL);
        assertTrue(f > 35 && f < 75, "after six victories: " + f);
        assertTrue(LudusRules.fame(f, false, 1, 1, 30, Terms.DUEL) < f && LudusRules.faded(0.2) == 0);
        assertTrue(LudusRules.earned(5, 0) && LudusRules.earned(1, 60) && !LudusRules.earned(4, 40));
        assertEquals(Grade.NOVICIUS, LudusRules.grade(90, 90, 90, 0));
        assertEquals(Grade.PRIMUS, LudusRules.grade(80, 80, 80, 12));
        assertTrue(LudusRules.thanks(80) > LudusRules.thanks(10));
    }

    @Test
    void wounds_and_death() {
        assertEquals(0, LudusRules.hurt(true, 0.8, 20, 0));
        assertEquals(1, LudusRules.hurt(true, 0.1, 20, 0));
        assertTrue(LudusRules.hurt(false, 0, 10, 0) >= 3 && LudusRules.hurt(false, 0, 90, 3) == 1);
        assertTrue(LudusRules.death(0, 0) <= 0.6 && LudusRules.death(100, 100) >= 0.08 && LudusRules.death(80, 80) < LudusRules.death(20, 10));
    }

    @Test
    void those_who_come() {
        Random r = new Random(4);
        int[] talents = new int[4];
        for (int k = 0; k < 2000; k++) {
            talents[LudusRules.talent(r)]++;
            for (double v : LudusRules.talentless(r, 2)) assertTrue(v >= 5 && v <= 60);
            for (double v : LudusRules.captive(r, 1.9)) assertTrue(v >= 0 && v <= 70);
        }
        assertTrue(talents[3] > 100 && talents[3] < 320 && talents[1] > talents[0]);
        double soldier = 0, elite = 0;
        for (int k = 0; k < 200; k++) { soldier += LudusRules.captive(r, 0.9)[0]; elite += LudusRules.captive(r, 1.7)[0]; }
        assertTrue(elite > soldier + 200 * 20);
    }
}
