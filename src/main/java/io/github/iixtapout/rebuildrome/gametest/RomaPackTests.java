package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.structurize.StructurizePacks;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The "Roma" prestige buildings are a real Structurize pack: listed, and every blueprint readable by Structurize. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RomaPackTests {
    static final String[] BLUEPRINTS = {"religion/temple", "civic/forum", "civic/basilica", "civic/thermae",
            "civil/domus1", "civil/domus5", "civil/insula1", "civil/insula5",
            "walls/murus", "walls/murus_scalae", "walls/turris", "walls/turris_angularis", "walls/porta",
            "monuments/arcus", "aqueduct/aquaeductus", "aqueduct/aquaeductus_altus", "aqueduct/castellum",
            "bridge/pons", "bridge/pons_caput", "civic/macellum", "civil/villa_rustica",
            "military/turris_limitis", "military/vallum", "military/castellum", "entertainment/theatrum",
            "entertainment/amphitheatrum", "entertainment/circus", "religion/pantheon",
            "harbour/pharos", "harbour/crepido", "harbour/horrea_portus", "harbour/grus"};

    @GameTest(template = "empty_small", timeoutTicks = 1200)
    public static void roma_pack_readable_by_structurize(GameTestHelper helper) {
        helper.succeedWhen(() -> {
            helper.assertTrue(StructurizePacks.isPackLoaded("Roma"), "Structurize does not know the Roma pack: " + StructurizePacks.packNames());
            for (String b : BLUEPRINTS) {
                var data = StructurizePacks.readData("Roma", b + ".blueprint");
                helper.assertTrue(data.isPresent(), "Structurize cannot find " + b);
                helper.assertTrue(BlueprintLocator.load("rebuildrome/roma/" + b + ".blueprint").isPresent(), "own reader fails on " + b);
            }
            RebuildRome.LOGGER.info("[GameTest] Roma pack: {} blueprints readable by Structurize", BLUEPRINTS.length);
        });
    }
}
