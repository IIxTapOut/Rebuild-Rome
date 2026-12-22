package io.github.iixtapout.rebuildrome.military.cavalry;

import io.github.iixtapout.rebuildrome.military.cavalry.RiderRules.Phase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RiderRulesTest {
    private static double[] ride(double[] p, double yaw, double v) {
        double r = Math.toRadians(yaw);
        return new double[]{p[0] - Math.sin(r) * v, p[1] + Math.cos(r) * v};
    }

    /** From far away, from too near and on either side the rider ends up on the circle and goes round it. */
    @Test
    void archersSettleOnACircleAroundTheTarget() {
        for (int side : new int[]{1, -1}) for (double start : new double[]{40, 13, 3}) {
            double[] p = {start, 0};
            double heading = 0, swept = 0, before = Math.atan2(p[1], p[0]);
            for (int t = 0; t < 600; t++) {
                double d = Math.hypot(p[0], p[1]);
                heading = RiderRules.turn(heading, RiderRules.circle(RiderRules.yawTo(p[0], p[1], 0, 0), d, RiderRules.CIRCLE, side), 9);
                p = ride(p, heading, 0.31);
                double a = Math.atan2(p[1], p[0]);
                if (t > 200) {
                    assertEquals(RiderRules.CIRCLE, Math.hypot(p[0], p[1]), 2.0, "off the circle at " + t + " from " + start);
                    swept += Math.toRadians(RiderRules.wrap(Math.toDegrees(a - before)));
                }
                before = a;
            }
            assertTrue(Math.abs(swept) > 2 * Math.PI, "did not ride round: " + swept);
        }
    }

    @Test
    void chargesNeverGoOntoTheSpearPoints() {
        double front = 0;                                              // the phalanx looks to +z
        assertFalse(RiderRules.mayCharge(14, 0, front), "head on");
        assertFalse(RiderRules.mayCharge(14, 80, front));
        assertTrue(RiderRules.mayCharge(14, 150, front), "into the rear");
        assertTrue(RiderRules.mayCharge(14, 0, null), "no spears, no detour");
        assertFalse(RiderRules.mayCharge(5, 180, front), "no run-up");
        // riding round it takes him out of the facing, on the shorter way
        for (double bearing : new double[]{20, -20, 90, -90}) {
            double rad = Math.toRadians(bearing);
            double[] p = {-Math.sin(rad) * 15, Math.cos(rad) * 15};
            double heading = 0;
            int t = 0;
            for (; t < 400; t++) {
                double to = RiderRules.yawTo(p[0], p[1], 0, 0), b = RiderRules.wrap(to + 180);
                if (RiderRules.mayCharge(Math.hypot(p[0], p[1]), b, front)) break;
                heading = RiderRules.turn(heading, RiderRules.circle(to, Math.hypot(p[0], p[1]), 15, RiderRules.wayRound(b, front)), 11);
                p = ride(p, heading, 0.31);
            }
            assertTrue(t < 200, "took " + t + " ticks from " + bearing);
        }
    }

    @Test
    void lancersChargeRideThroughAndWheel() {
        assertEquals(Phase.CHARGE, RiderRules.next(Phase.POSITION, 14, false, 5, true));
        assertEquals(Phase.CHARGE, RiderRules.next(Phase.CHARGE, 6, false, 20, false));
        assertEquals(Phase.THROUGH, RiderRules.next(Phase.CHARGE, 2, true, 20, false));
        assertEquals(Phase.THROUGH, RiderRules.next(Phase.THROUGH, 5, false, 10, false));
        assertEquals(Phase.POSITION, RiderRules.next(Phase.THROUGH, 16, false, 25, false));
        assertEquals(Phase.MELEE, RiderRules.next(Phase.CHARGE, 6, false, 81, false), "stuck in the crowd");
        assertEquals(Phase.POSITION, RiderRules.next(Phase.MELEE, 2, false, 101, false));
    }

    @Test
    void speedGivesTheBlowItsForce() {
        assertEquals(1, RiderRules.chargeDamage(0, RiderRules.Front.NONE, false), 1e-6);
        assertEquals(1 + RiderRules.FORCE, RiderRules.chargeDamage(0.56, RiderRules.Front.NONE, false), 1e-6);
        assertTrue(RiderRules.chargeDamage(0.56, RiderRules.Front.NONE, true) < 1.3, "no player falls to one blow");
        assertTrue(RiderRules.chargeDamage(0.56, RiderRules.Front.SHIELDS, false) < 1);
        assertTrue(RiderRules.chargeDamage(0.56, RiderRules.Front.SPEARS, false) < RiderRules.chargeDamage(0.56, RiderRules.Front.SHIELDS, false));
    }

    @Test
    void aChargeCostsSomething() {
        double sword = RiderRules.riposte(false, false, RiderRules.Front.NONE, 0), spear = RiderRules.riposte(true, false, RiderRules.Front.NONE, 0);
        assertTrue(spear > sword && sword > 0);
        assertTrue(RiderRules.riposte(false, false, RiderRules.Front.NONE, 170) < sword, "caught from behind");
        assertTrue(RiderRules.riposte(false, false, RiderRules.Front.SHIELDS, 0) > sword);
        assertEquals(0, RiderRules.riposte(false, true, RiderRules.Front.NONE, 0), "archers are run down");
    }
}
