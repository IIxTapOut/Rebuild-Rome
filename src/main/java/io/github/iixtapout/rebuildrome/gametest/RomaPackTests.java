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
            "entertainment/amphitheatrum", "entertainment/circus", "religion/pantheon", "civic/palatium",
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

    /** A block id that no longer (or never) existed is silently left out – that is how all chandeliers once went missing. */
    @GameTest(template = "empty_small", timeoutTicks = 1200)
    public static void own_blueprints_use_only_existing_blocks(GameTestHelper helper) {
        java.nio.file.Path root = net.neoforged.fml.ModList.get().getModFileById(RebuildRome.MOD_ID).getFile().findResource("blueprints", "rebuildrome");
        java.util.Set<String> missing = new java.util.TreeSet<>();
        int files = 0;
        try (var walk = java.nio.file.Files.walk(root)) {
            for (var file : (Iterable<java.nio.file.Path>) walk.filter(f -> f.toString().endsWith(".blueprint"))::iterator) {
                files++;
                String name = root.relativize(file).toString();
                try (var in = java.nio.file.Files.newInputStream(file)) {
                    for (var entry : io.github.iixtapout.rebuildrome.settlement.build.Blueprint.read(name, in).palette()) {
                        var id = net.minecraft.resources.ResourceLocation.parse(entry.getString("Name"));
                        if (net.neoforged.fml.ModList.get().isLoaded(id.getNamespace()) && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id))
                            missing.add(id + " in " + name);
                    }
                }
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        helper.assertTrue(files > 100, "only " + files + " blueprints found");
        helper.assertTrue(missing.isEmpty(), missing.size() + " unknown blocks: " + missing.stream().limit(5).toList());
        RebuildRome.LOGGER.info("[GameTest] {} own blueprints use only existing blocks", files);
        helper.succeed();
    }
}
