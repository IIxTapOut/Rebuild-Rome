package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.monument.HouseRules;

/** Which building of a city is raised next, and how far (see {@link CityGrowth}). Unit-tested. */
public final class GrowthRules {
    private static final String BUILDER = "minecolonies:blockhutbuilder", TOWN_HALL = "minecolonies:blockhuttownhall";

    private GrowthRules() {}

    /** Highest level of a hut in a city of this tier: one more than the houses, as the next tier asks for the town hall. */
    public static int allowed(int tier) { return Math.min(HouseRules.MAX_LEVEL, HouseRules.allowed(tier) + 1); }

    /** So many upgrades at a time: half of the builders while there are new sites, all of them when there are none. */
    public static int atOnce(int builders, boolean idle) { return idle ? builders : builders / 2; }

    /** The smaller, the sooner. {@code order} = place of the building in the city's list. */
    public static int rank(String hut, int level, int order) {
        int lead = BUILDER.equals(hut) ? -1000 : TOWN_HALL.equals(hut) ? -500 : 0;
        return level * 1000 + lead + Math.min(order, 400);
    }
}
