package io.github.iixtapout.rebuildrome.captive;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CaptiveRulesTest {
    @Test
    void theGreaterTheManTheMoreHeIsWorth() {
        assertTrue(CaptiveRules.ransom(1, false, false, false) < CaptiveRules.ransom(3, false, false, false));
        assertTrue(CaptiveRules.ransom(4, true, false, false) < CaptiveRules.ransom(4, true, true, true));
        assertTrue(CaptiveRules.ransom(1, false, false, false) >= 8);
    }

    @Test
    void mostMenFightToTheEnd() {
        for (boolean elite : new boolean[]{false, true}) for (boolean officer : new boolean[]{false, true}) {
            assertTrue(CaptiveRules.surrender(elite, officer, true) > CaptiveRules.surrender(elite, officer, false));
            assertTrue(CaptiveRules.surrender(elite, officer, true) <= 0.6);
        }
        assertTrue(CaptiveRules.surrender(false, false, true) < 0.25);
    }
}
