package io.github.iixtapout.rebuildrome.diplomacy;

import org.junit.jupiter.api.Test;

import static io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules.Action.*;
import static org.junit.jupiter.api.Assertions.*;

class DiplomacyRulesTest {
    @Test
    void giftsRaiseReputationThreeTimesPerDay() {
        Relation r = Relation.NEUTRAL;
        for (int i = 0; i < 3; i++) {
            assertNull(DiplomacyRules.blocked(r, GIFT, 5));
            r = DiplomacyRules.apply(r, GIFT, 5);
        }
        assertEquals(24, r.reputation());
        assertEquals("gifts_today", DiplomacyRules.blocked(r, GIFT, 5));
        assertNull(DiplomacyRules.blocked(r, GIFT, 6), "new day, new gifts");
    }

    @Test
    void treatiesNeedReputationAndOrder() {
        Relation r = Relation.NEUTRAL.withReputation(30);
        assertEquals("needs_trade", DiplomacyRules.blocked(r, ALLIANCE, 0));
        assertNull(DiplomacyRules.blocked(r, TRADE_AGREEMENT, 0));
        r = DiplomacyRules.apply(r, TRADE_AGREEMENT, 0);
        assertEquals(Relation.Status.TRADE, r.status());
        assertEquals(0.85, DiplomacyRules.priceFactor(r), 1e-9);
        assertEquals("reputation", DiplomacyRules.blocked(r, ALLIANCE, 0));
        r = DiplomacyRules.apply(r.withReputation(70), ALLIANCE, 0);
        assertEquals(Relation.Status.ALLIANCE, r.status());
    }

    @Test
    void warBreaksTreatiesAndPeaceNeedsReputationOrMoney() {
        Relation r = DiplomacyRules.apply(Relation.NEUTRAL.withReputation(70).withFlags(false, true, true), DECLARE_WAR, 0);
        assertEquals(Relation.Status.WAR, r.status());
        assertFalse(r.trade() || r.alliance());
        assertEquals(10, r.reputation());
        assertEquals(0, DiplomacyRules.priceFactor(r));
        Relation bitter = r.withReputation(-80);
        assertEquals("reputation", DiplomacyRules.blocked(bitter, OFFER_PEACE, 0));
        assertNull(DiplomacyRules.blocked(bitter, BUY_PEACE, 0));
        Relation peace = DiplomacyRules.apply(bitter, BUY_PEACE, 0);
        assertEquals(Relation.Status.NEUTRAL, peace.status());
        assertEquals(-30, peace.reputation());
    }

    @Test
    void hostileBelowMinusFiftyAndDriftTowardsZero() {
        assertEquals(Relation.Status.HOSTILE, Relation.NEUTRAL.withReputation(-60).status());
        assertEquals(-59, DiplomacyRules.drift(Relation.NEUTRAL.withReputation(-60)).reputation());
        assertEquals(4, DiplomacyRules.drift(Relation.NEUTRAL.withReputation(5)).reputation());
        // treaties keep reputation at their minimum
        assertEquals(25, DiplomacyRules.drift(Relation.NEUTRAL.withReputation(25).withFlags(false, true, false)).reputation());
        // at war reputation does not heal by itself
        assertEquals(-60, DiplomacyRules.drift(Relation.NEUTRAL.withReputation(-60).withFlags(true, false, false)).reputation());
    }

    @Test
    void tradingRaisesReputationWithDailyCap() {
        Relation r = Relation.NEUTRAL;
        for (int i = 0; i < 15; i++) r = DiplomacyRules.onTrade(r, 1);
        assertEquals(10, r.reputation());
        assertEquals(11, DiplomacyRules.onTrade(r, 2).reputation());
    }
}
