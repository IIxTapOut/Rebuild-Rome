package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automated in-game tests, run headless with {@code ./gradlew runGameTestServer}.
 * Rule: everything that can be verified without looking at the screen gets a GameTest.
 */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CoreGameTests {

    @GameTest(template = "empty_small")
    public static void cultures_loaded(GameTestHelper helper) {
        for (String id : new String[]{"roman", "greek", "gallic", "germanic"}) {
            helper.assertTrue(CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, id)).isPresent(),
                    "culture missing: " + id);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_small")
    public static void integrations_active(GameTestHelper helper) {
        helper.assertTrue(Integrations.colonies() != ColonyAccess.NONE, "MineColonies integration not active");
        helper.assertTrue(Integrations.factions() != FactionAccess.NONE, "Recruits integration not active");
        helper.succeed();
    }
}
