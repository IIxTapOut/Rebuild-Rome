package io.github.iixtapout.rebuildrome.military.campaign;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CampaignRulesTest {
    @Test
    void armiesGrowWithTheRealmButStayAffordable() {
        for (int t = 1; t < 6; t++) assertTrue(CampaignRules.men(t + 1) >= CampaignRules.men(t));
        assertEquals(CampaignRules.MAX_MEN, CampaignRules.men(9));
        assertEquals(0, CampaignRules.riders(9, false));
        assertEquals(9, CampaignRules.riders(18, true), "half of a Scythian army rides");
    }

    @Test
    void nightIsFromDuskTillDawn() {
        assertFalse(CampaignRules.night(1000));
        assertTrue(CampaignRules.night(13000));
        assertTrue(CampaignRules.night(24000 * 5 + 18000));
        assertFalse(CampaignRules.night(24000 * 5 + 23500));
    }

    @Test
    void aThousandBlocksAreLessThanADayOnTheRoad() {
        double road = CampaignRules.days(1000, true), field = CampaignRules.days(1000, false);
        assertTrue(road > 0.5 && road < 1, "days " + road);
        assertTrue(field > road);
    }

    /** Men who start scattered behind or before their places end up in them and stay there. */
    @Test
    void theColumnClosesUpByItself() {
        for (double start : new double[]{-4, 0, 6, 12}) {
            double lag = start;
            for (int t = 0; t < 900; t++) lag += CampaignRules.PACE_ROAD - CampaignRules.pace(CampaignRules.PACE_ROAD, lag);
            assertEquals(0, lag, 0.9, "started " + start + " behind");
        }
    }

    @Test
    void attackerAndDefenderOfEqualTierHaveAnEvenChance() {
        for (int tier = 1; tier <= 5; tier++) {
            double army = CampaignRules.strength(tier, CampaignRules.men(tier));
            double town = io.github.iixtapout.rebuildrome.diplomacy.WarRules.strength(tier, 2 + 2 * tier + tier - 1);
            assertTrue(Math.abs(army - town) < 14, "tier " + tier + ": " + army + " against " + town);
        }
        assertTrue(CampaignRules.survivors(15, true) > CampaignRules.survivors(15, false));
    }
}
