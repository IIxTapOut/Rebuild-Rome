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

    /** Hut, number of levels, furnaces and beds of the Roman huts, the numbers for each level. */
    private record Hut(String name, String block, int[] furnaces, int[] beds, int[] seats) {}

    private static final Hut[] HUTS = {
            new Hut("faber", "blacksmith", new int[]{2, 2, 2, 2, 2}, null, null), new Hut("pistor", "baker", new int[]{1, 1, 2, 2, 3}, null, null),
            new Hut("marmorarius", "stonemason", new int[5], null, null), new Hut("materiarius", "sawmill", new int[5], null, null),
            new Hut("architectus", "builder", new int[]{1, 1, 1, 1, 1}, null, null), new Hut("thermopolium", "cook", new int[]{1, 2, 3, 4, 5}, null, new int[]{8, 8, 8, 8, 8}),
            new Hut("caupona", "tavern", new int[]{2, 2, 2}, new int[]{4, 4, 4}, new int[]{8, 8, 8}),
            new Hut("casa", "citizen", new int[5], new int[]{1, 2, 3, 4, 5}, null), new Hut("casa_b", "citizen", new int[5], new int[]{1, 2, 3, 4, 5}, null)};

    /**
     * What MineColonies looks for in a hut: its block at the anchor with the data of the building, racks, furnaces, beds and seats. All levels
     * stand on the same ground around the same anchor, or an upgrade would tear the house down and shift it.
     */
    @GameTest(template = "empty_small", timeoutTicks = 1200)
    public static void roman_huts_have_what_the_colony_needs(GameTestHelper helper) {
        for (Hut hut : HUTS) {
            int[] anchor = null, size = null;
            for (int l = 1; l <= hut.furnaces().length; l++) {
                String path = "officina/" + hut.name() + l;
                var bp = BlueprintLocator.load("rebuildrome/roma/" + path + ".blueprint").orElseThrow(() -> new IllegalStateException("no " + path));
                int[] a = bp.anchor();
                helper.assertTrue(("minecolonies:blockhut" + hut.block()).equals(bp.blockId(a[0], a[1], a[2])), path + ": at the anchor stands " + bp.blockId(a[0], a[1], a[2]));
                if (anchor == null) { anchor = a; size = new int[]{bp.sizeX(), bp.sizeZ()}; }
                helper.assertTrue(java.util.Arrays.equals(anchor, a) && size[0] == bp.sizeX() && size[1] == bp.sizeZ(), path + " does not stand where level 1 stood");
                int racks = 0, furnaces = 0, beds = 0;
                for (int x = 0; x < bp.sizeX(); x++) for (int y = 0; y < bp.sizeY(); y++) for (int z = 0; z < bp.sizeZ(); z++) {
                    String id = bp.blockId(x, y, z);
                    if (id == null) continue;
                    if (id.equals("minecolonies:blockminecoloniesrack")) racks++;
                    if (id.endsWith("furnace")) furnaces++;
                    if (id.endsWith("_bed")) beds++;
                }
                helper.assertTrue(racks > 0 || hut.block().equals("citizen"), path + " has no rack");
                helper.assertTrue(furnaces >= hut.furnaces()[l - 1], path + ": " + furnaces + " furnaces");
                if (hut.beds() != null) helper.assertTrue(beds >= 2 * hut.beds()[l - 1], path + ": " + beds / 2 + " beds");
                var data = bp.tileEntities().stream().filter(t -> t.getString("id").equals("minecolonies:colonybuilding")).toList();
                helper.assertTrue(data.size() == 1 && data.getFirst().getString("path").equals(path + ".blueprint") && data.getFirst().getString("pack").equals("Roma"), path + ": hut data " + data);
                int seats = data.getFirst().getCompound("blueprintDataProvider").getList("posTagMap", net.minecraft.nbt.Tag.TAG_COMPOUND).size();
                if (hut.seats() != null) helper.assertTrue(seats >= hut.seats()[l - 1], path + ": " + seats + " seats");
            }
        }
        helper.succeed();
    }
}
