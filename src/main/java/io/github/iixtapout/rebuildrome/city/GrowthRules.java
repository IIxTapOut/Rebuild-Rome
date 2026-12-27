package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.monument.HouseRules;

/** Which building of a city is raised next, and how far (see {@link CityOrders}). Unit-tested. */
public final class GrowthRules {
    private GrowthRules() {}

    /** Highest level of a building in a city of this tier: one more than the houses, as the next tier asks for the town hall. */
    public static int allowed(int tier) { return Math.min(HouseRules.MAX_LEVEL, HouseRules.allowed(tier) + 1); }

    /** The smaller, the sooner: the lowest level first, the town hall before the rest because the city's tier hangs on it. {@code order} = place in the city's list. */
    public static int rank(String role, int level, int order) {
        int lead = role.equals("townhall") ? -1000 : role.equals("yard") ? -500 : 0;
        return level * 1000 + lead + Math.min(order, 400);
    }
}
