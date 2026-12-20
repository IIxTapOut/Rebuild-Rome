package io.github.iixtapout.rebuildrome.diplomacy;

/**
 * Pure diplomacy rules (unit-tested). Reputation −100 … +100; status follows from reputation and treaties.
 *
 * <pre>
 *  war flag                     → WAR       (Recruits: ENEMY)
 *  reputation ≤ −50             → HOSTILE   (no trade; Recruits: NEUTRAL)
 *  alliance (needs ≥ 60)        → ALLIANCE  (Recruits: ALLY, prices −25 %)
 *  trade agreement (needs ≥ 25) → TRADE     (prices −15 %)
 *  otherwise                    → NEUTRAL
 * </pre>
 */
public final class DiplomacyRules {
    public static final int MIN = -100, MAX = 100;
    public static final int TRADE_MIN = 25, ALLIANCE_MIN = 60, HOSTILE_MAX = -50, PEACE_MIN = -40;
    public static final int GIFT_COST = 10, GIFT_REP = 8, GIFTS_PER_DAY = 3;
    public static final int TRADE_REP_PER_DAY = 10;
    public static final int WAR_PENALTY = 60, WAR_PENALTY_SAME_CULTURE = 15;

    private DiplomacyRules() {}

    public static int clamp(int rep) {
        return Math.max(MIN, Math.min(MAX, rep));
    }

    public static Relation.Status status(Relation r) {
        if (r.war()) return Relation.Status.WAR;
        if (r.reputation() <= HOSTILE_MAX) return Relation.Status.HOSTILE;
        if (r.alliance() && r.reputation() >= ALLIANCE_MIN) return Relation.Status.ALLIANCE;
        if (r.trade() && r.reputation() >= TRADE_MIN) return Relation.Status.TRADE;
        return Relation.Status.NEUTRAL;
    }

    /** Price factor for buying from / selling to the other side; 0 = no trade at all. */
    public static double priceFactor(Relation r) {
        return switch (status(r)) {
            case WAR, HOSTILE -> 0;
            case NEUTRAL -> 1.0;
            case TRADE -> 0.85;
            case ALLIANCE -> 0.75;
        };
    }

    public enum Action { GIFT, TRADE_AGREEMENT, ALLIANCE, DECLARE_WAR, OFFER_PEACE, BUY_PEACE, CANCEL_TREATIES }

    /** Why an action is not possible right now (null = allowed). */
    public static String blocked(Relation r, Action a, long today) {
        Relation d = r.onDay(today);
        return switch (a) {
            case GIFT -> r.war() ? "war" : d.giftsToday() >= GIFTS_PER_DAY ? "gifts_today" : r.reputation() >= MAX ? "max" : null;
            case TRADE_AGREEMENT -> r.war() ? "war" : r.trade() ? "already" : r.reputation() < TRADE_MIN ? "reputation" : null;
            case ALLIANCE -> r.war() ? "war" : r.alliance() ? "already" : !r.trade() ? "needs_trade"
                    : r.reputation() < ALLIANCE_MIN ? "reputation" : null;
            case DECLARE_WAR -> r.war() ? "already" : null;
            case OFFER_PEACE -> !r.war() ? "not_war" : r.reputation() < PEACE_MIN ? "reputation" : null;
            case BUY_PEACE -> !r.war() ? "not_war" : null;
            case CANCEL_TREATIES -> !r.trade() && !r.alliance() ? "none" : null;
        };
    }

    /** Result of an allowed action on the relation itself (side effects such as costs are handled by the caller). */
    public static Relation apply(Relation r, Action a, long today) {
        Relation d = r.onDay(today);
        return switch (a) {
            case GIFT -> d.withReputation(d.reputation() + GIFT_REP).withCounters(d.giftsToday() + 1, d.tradeRepToday());
            case TRADE_AGREEMENT -> d.withFlags(false, true, d.alliance());
            case ALLIANCE -> d.withFlags(false, true, true);
            case DECLARE_WAR -> d.withFlags(true, false, false).withReputation(d.reputation() - WAR_PENALTY);
            case OFFER_PEACE, BUY_PEACE -> d.withFlags(false, false, false).withReputation(Math.max(d.reputation(), -30));
            case CANCEL_TREATIES -> d.withFlags(false, false, false).withReputation(d.reputation() - 10);
        };
    }

    /** Cost in denarii of buying peace from a settlement of the given tier. */
    public static int peacePrice(int tier) {
        return 20 * Math.max(1, tier);
    }

    /** Reputation gained by one trade (daily cap). */
    public static Relation onTrade(Relation r, long today) {
        Relation d = r.onDay(today);
        if (d.tradeRepToday() >= TRADE_REP_PER_DAY || status(d) == Relation.Status.WAR) return d;
        return d.withReputation(d.reputation() + 1).withCounters(d.giftsToday(), d.tradeRepToday() + 1);
    }

    /** Daily drift: reputation slowly returns towards the neutral 0 (treaties hold it at their minimum). */
    public static Relation drift(Relation r) {
        int rep = r.reputation();
        int floor = r.alliance() ? ALLIANCE_MIN : r.trade() ? TRADE_MIN : Integer.MIN_VALUE;
        if (rep > 0 && rep - 1 >= floor) rep--;
        else if (rep < 0 && !r.war()) rep++;
        return r.withReputation(rep);
    }
}
