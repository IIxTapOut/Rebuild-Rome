package io.github.iixtapout.rebuildrome.military.recruit;

/** Pure rules: may a colony recruit a unit role right now (costs are checked separately)? */
public final class RecruitmentRules {
    private RecruitmentRules() {}

    public enum Status { OK, CITY_TIER, BARRACKS, ARMY_LIMIT, COST }

    /** City tier order needed for a role (velites min_tier 1 → vicus = 0). */
    public static int requiredTierOrder(int roleMinTier) {
        return Math.max(0, roleMinTier - 1);
    }

    /** Barracks level needed for a role: level 1 for the first units, then one level per tier step. */
    public static int requiredBarracks(int roleMinTier) {
        return Math.max(1, roleMinTier - 1);
    }

    public static Status check(int roleMinTier, int tierOrder, int barracksLevel, int armySize, int armyLimit) {
        if (tierOrder < requiredTierOrder(roleMinTier)) return Status.CITY_TIER;
        if (barracksLevel < requiredBarracks(roleMinTier)) return Status.BARRACKS;
        if (armySize >= armyLimit) return Status.ARMY_LIMIT;
        return Status.OK;
    }
}
