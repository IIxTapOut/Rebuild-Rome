package io.github.iixtapout.rebuildrome.military.training;

import io.github.iixtapout.rebuildrome.military.veteran.VeteranRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrainingRulesTest {
    @Test void aDayAndAHalfOfDrillIsEnough() {
        double m = 0, xp = 0;
        int minutes = 0;
        while (m < 1) {
            m = TrainingRules.practise(m, 60, false);
            xp += TrainingRules.experience(xp, 60, false);
            minutes++;
        }
        assertTrue(minutes >= 14 && minutes <= 16, "minutes " + minutes);
        assertEquals(1, TrainingRules.practise(1, 600, true), 1e-9);
        assertTrue(TrainingRules.practise(0, 60, true) > TrainingRules.practise(0, 60, false));
    }

    @Test void drillMakesAMilesButNoVeteran() {
        double xp = 0;
        for (int i = 0; i < 600; i++) xp += TrainingRules.experience(xp, 60, true);
        assertEquals(1, VeteranRules.rank(xp));
        assertEquals(0, TrainingRules.experience(200, 60, true), 1e-9);
    }

    @Test void onlyByDay() {
        assertTrue(TrainingRules.daytime(1000) && TrainingRules.daytime(24000 * 5 + 6000));
        assertFalse(TrainingRules.daytime(13000));
        assertEquals(TrainingRules.Focus.MARCH, TrainingRules.Focus.byId("march"));
        assertNull(TrainingRules.Focus.byId("sleep"));
    }
}
