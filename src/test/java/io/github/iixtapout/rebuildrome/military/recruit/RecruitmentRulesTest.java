package io.github.iixtapout.rebuildrome.military.recruit;

import org.junit.jupiter.api.Test;

import static io.github.iixtapout.rebuildrome.military.recruit.RecruitmentRules.Status.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RecruitmentRulesTest {
    @Test
    void velitesInAVicusWithBarracks() {
        assertEquals(OK, RecruitmentRules.check(1, 0, 1, 0, 4));
        assertEquals(BARRACKS, RecruitmentRules.check(1, 0, 0, 0, 4), "no barracks");
    }

    @Test
    void triariiNeedColoniaAndBarracksThree() {
        assertEquals(CITY_TIER, RecruitmentRules.check(4, 2, 5, 0, 30));
        assertEquals(BARRACKS, RecruitmentRules.check(4, 3, 2, 0, 30));
        assertEquals(OK, RecruitmentRules.check(4, 3, 3, 0, 30));
    }

    @Test
    void armyLimit() {
        assertEquals(ARMY_LIMIT, RecruitmentRules.check(1, 0, 1, 4, 4));
    }
}
