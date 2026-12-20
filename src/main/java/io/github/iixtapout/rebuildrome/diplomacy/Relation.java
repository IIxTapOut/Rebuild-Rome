package io.github.iixtapout.rebuildrome.diplomacy;

/**
 * Relation between two factions (player ↔ settlement or settlement ↔ settlement). Pure data, immutable.
 *
 * @param reputation  −100 … +100
 * @param war         explicitly at war (overrides everything)
 * @param trade       trade agreement in force
 * @param alliance    alliance in force
 * @param day         in-game day the daily counters below belong to
 * @param giftsToday  gifts made on {@code day}
 * @param tradeRepToday reputation already gained by trading on {@code day}
 */
public record Relation(int reputation, boolean war, boolean trade, boolean alliance, long day, int giftsToday, int tradeRepToday) {
    public static final Relation NEUTRAL = new Relation(0, false, false, false, 0, 0, 0);

    public enum Status { WAR, HOSTILE, NEUTRAL, TRADE, ALLIANCE }

    public Status status() {
        return DiplomacyRules.status(this);
    }

    public Relation withReputation(int rep) {
        return new Relation(DiplomacyRules.clamp(rep), war, trade, alliance, day, giftsToday, tradeRepToday);
    }

    public Relation withFlags(boolean war, boolean trade, boolean alliance) {
        return new Relation(reputation, war, trade, alliance, day, giftsToday, tradeRepToday);
    }

    /** Resets the daily counters when a new in-game day has begun. */
    public Relation onDay(long today) {
        return today == day ? this : new Relation(reputation, war, trade, alliance, today, 0, 0);
    }

    public Relation withCounters(int gifts, int tradeRep) {
        return new Relation(reputation, war, trade, alliance, day, gifts, tradeRep);
    }
}
