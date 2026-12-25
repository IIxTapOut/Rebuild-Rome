package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Rome herself. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RomeGameTests {

    /** With all her great buildings, the arches over the Via Sacra and the fathers in the Curia; one can walk through her on foot. */
    @GameTest(template = "empty_small", timeoutTicks = 90000, batch = "capital_roman")
    public static void rome_rises_with_its_senate(GameTestHelper helper) { CapitalGameTests.rises(helper, "roman", 52000); }
}
