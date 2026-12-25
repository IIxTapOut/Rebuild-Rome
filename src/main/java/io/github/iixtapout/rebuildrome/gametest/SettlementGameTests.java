package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner;
import io.github.iixtapout.rebuildrome.settlement.plan.SettlementPlan;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** M3: a complete Greek village on rolling hills, built through the placement queue. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SettlementGameTests {
    private static final int SIZE = 150;

    @GameTest(template = "village", timeoutTicks = 12000)
    public static void greek_village_on_hills(GameTestHelper helper) {
        village(helper, "greek", 3, 1234L, 8);       // of nine: own buildings are larger than those of the old pack, and every kind keeps to its share
    }

    /** A village in a dense dark forest: its roofs are to be seen from above, some trees stay between the houses, the forest around goes on. */
    @GameTest(template = "empty_small", timeoutTicks = 12000)
    public static void a_village_in_the_forest_cuts_a_clearing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = CityGameTests.middle(helper, 58000);
        SettlementBuilder.Built[] built = new SettlementBuilder.Built[1];
        int[] rows = {-1}, before = {0};
        var trees = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE);
        CityGameTests.land(helper, mid, 100, (x, z) -> 2 + 1.5 * Math.sin(x / 19.0), -99, 0, () -> rows[0] = 0);
        helper.onEachTick(() -> {
            if (rows[0] < 0 || built[0] != null) return;
            for (int n = 0; n < 2 && rows[0] < 30; n++, rows[0]++)                          // a tree every six blocks
                for (int k = 0; k < 30; k++) {
                    int x = mid.getX() - 87 + 6 * k + rows[0] % 2 * 3, z = mid.getZ() - 87 + 6 * rows[0];
                    var tree = trees.getOrThrow(k % 7 == 3 ? net.minecraft.data.worldgen.features.TreeFeatures.HUGE_RED_MUSHROOM : k % 3 == 1 ? net.minecraft.data.worldgen.features.TreeFeatures.OAK : net.minecraft.data.worldgen.features.TreeFeatures.DARK_OAK);
                    tree.place(level, level.getChunkSource().getGenerator(), level.random, new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z), z));
                }
            if (rows[0] < 30) return;
            before[0] = covered(level, mid, 0, 40);
            built[0] = SettlementBuilder.build(level, mid.above(2), "germanic", 4, 77L, GridPlanner.Params.DEFAULT, 5, null).orElseThrow(() -> new IllegalStateException("no room"));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(built[0] != null && built[0].ticket().isDone(), "still under construction");
            int roofs = 0, hidden = 0;
            for (var plot : built[0].placed()) {
                if (plot.plot().spec().role().equals("decor") || plot.plot().spec().role().equals("temple")) continue;       // groves have trees of their own
                var r = plot.plot().footprint();
                for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
                    roofs++;
                    if (leaves(level, built[0].origin().getX() + x, built[0].origin().getZ() + z)) hidden++;
                }
            }
            int now = covered(level, mid, 0, 40), around = covered(level, mid, 76, 85);
            RebuildRome.LOGGER.info("[GameTest] clearing: crowns over {} % of the village before, {} % now, {} % of the forest around; {} of {} columns of its houses under leaves", before[0], now, around, hidden, roofs);
            if (!(before[0] > 60)) throw new IllegalStateException("that was no forest: " + before[0] + " %");
            if (!(now >= 1 && now <= 25)) throw new IllegalStateException("crowns over " + now + " % of the village");
            if (!(around > 50)) throw new IllegalStateException("the forest around is gone: " + around + " %");
            if (!(hidden * 100 < roofs * 18)) throw new IllegalStateException("houses under trees (their gardens have some): " + hidden + " of " + roofs);
            if (!(built[0].placed().stream().anyMatch(q -> q.plot().spec().role().equals("townhall")))) throw new IllegalStateException("no hall");
        });
    }

    private static boolean leaves(ServerLevel level, int x, int z) {
        BlockState s = level.getBlockState(new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z));
        return s.is(net.minecraft.tags.BlockTags.LEAVES) || io.github.iixtapout.rebuildrome.city.TreeFeller.mushroom(s);
    }

    /** Percent of the ring around {@code mid} that lies under crowns. */
    private static int covered(ServerLevel level, BlockPos mid, int from, int to) {
        int n = 0, under = 0;
        for (int z = -to; z <= to; z++) for (int x = -to; x <= to; x++) {
            double r = Math.hypot(x, z);
            if (r < from || r > to) continue;
            n++;
            if (leaves(level, mid.getX() + x, mid.getZ() + z)) under++;
        }
        return 100 * under / n;
    }

    /** Gallic hill fort (organic layout + palisade). */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void gallic_village_on_hills(GameTestHelper helper) {
        village(helper, "gallic", 3, 4321L, 6);
    }

    /** Villages founded before the Gauls and Germans had their own buildings keep growing in the old style. */
    @GameTest(template = "empty_small")
    public static void old_villages_keep_their_style(GameTestHelper helper) {
        var pools = io.github.iixtapout.rebuildrome.settlement.plan.BlueprintPoolRegistry.INSTANCE;
        helper.assertTrue(pools.get("gallic", java.util.List.of("house", "hut", "chief_hall")).orElseThrow().style().equals("rebuildrome/gallia"), "new village");
        helper.assertTrue(pools.get("gallic", java.util.List.of("fundamentals/residence", "fundamentals/townhall")).orElseThrow().style().equals("minecolonies/caledonia"), "old village");
        helper.assertTrue(pools.get("germanic", java.util.List.of("house", "hut", "mead_hall")).orElseThrow().style().equals("rebuildrome/germania"), "new Germanic village");
        helper.assertTrue(pools.get("germanic", java.util.List.of("fundamentals/residencealt", "fundamentals/townhall")).orElseThrow().style().equals("minecolonies/nordic"), "old Germanic village");
        helper.assertTrue(pools.get("greek", java.util.List.of("house", "hut", "townhall")).orElseThrow().style().equals("rebuildrome/greece"), "new Greek village");
        helper.assertTrue(pools.get("greek", java.util.List.of("fundamentals/residence", "fundamentals/townhall")).orElseThrow().style().equals("minecolonies/ancientathens"), "old Greek village");
        helper.assertTrue(pools.get("thracian", java.util.List.of("no/such/building")).isPresent(), "culture without a retired pool");
        helper.succeed();
    }

    /** Germanic scattered farmsteads (organic layout). */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void germanic_village_on_hills(GameTestHelper helper) {
        village(helper, "germanic", 3, 777L, 5);
    }

    /** Dacian hill fort: own blueprints (thracia/), andesite ring wall. */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void thracian_village_on_hills(GameTestHelper helper) {
        village(helper, "thracian", 3, 2468L, 6);
    }

    /** Scythian nomad camp: yurts, wagons, corral (scythia/). */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void scythian_camp(GameTestHelper helper) {
        village(helper, "scythian", 3, 1357L, 6);
    }

    /** Illyrian stone village with dry-stone ring wall (illyria/). */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void illyrian_village(GameTestHelper helper) {
        village(helper, "illyrian", 3, 9753L, 6);
    }

    /** Carthaginian town with byrsa, temple of Baal and elephant stable (carthage/). */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void carthaginian_town(GameTestHelper helper) {
        village(helper, "carthaginian", 3, 8642L, 6);
    }

    /** Egyptian town of mud brick with pylon temple and obelisk (egypt/). */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void egyptian_town(GameTestHelper helper) {
        village(helper, "egyptian", 3, 4321L, 6);
    }

    private static void village(GameTestHelper helper, String culture, int tier, long seed, int minBuildings) {
        // Rolling hills, height 3..17 relative to the test floor.
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int h = (int) Math.round(10 + 4 * Math.sin(x / 17.0) + 3 * Math.cos(z / 13.0) + 1.5 * Math.sin((x + z) / 9.0));
                for (int y = 1; y <= h; y++)
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            (y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
            }
        BlockPos center = helper.absolutePos(new BlockPos(SIZE / 2, 10, SIZE / 2));
        SettlementBuilder.Built built = SettlementBuilder.build(helper.getLevel(), center, culture, tier, seed,
                GridPlanner.Params.DEFAULT).orElseThrow();
        long buildings = built.plan().plotsForTier(tier).stream().filter(p -> !p.spec().role().equals("decor")).count();
        helper.assertTrue(buildings >= minBuildings, "too few buildings planned: " + buildings);

        java.util.Set<String> reported = new java.util.HashSet<>();
        helper.succeedWhen(() -> {
            helper.assertTrue(built.ticket().isDone(), "village still under construction");
            try {
                checkVillage(helper, built, buildings);
            } catch (net.minecraft.gametest.framework.GameTestAssertException e) {
                // the checks are expensive; once the village is done a failure is final
                if (reported.add(e.getMessage())) RebuildRome.LOGGER.error("[GameTest] village check failed: {}", e.getMessage());
                throw new IllegalStateException(e.getMessage()); // non-assert exception ends the test at once
            }
        });
    }

    /** {open, main streets, narrowest passage}: walks each main street from the plaza to the plan's edge, 3 cells to each side. */
    static int[] waysOut(net.minecraft.server.level.ServerLevel level, SettlementPlan plan, BlockPos origin) {
        int open = 0, streets = 0, narrow = 99;
        int half = plan.plaza().sizeX() / 2 + 1, edge = plan.width() / 2 - 2;
        for (int[] d : new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}}) {
            if (!plan.isRoad(plan.centerX() + d[0] * 40, plan.centerZ() + d[1] * 40)) continue;       // no street this way (water)
            streets++;
            double[] feet = new double[7];                                                             // reachable height per lane, NaN = not reachable
            java.util.Arrays.fill(feet, Double.NaN);
            boolean ok = true;
            for (int i = half; i <= edge && ok; i++) {
                double[] now = new double[7];
                int lanes = 0;
                for (int k = -3; k <= 3; k++) {
                    int x = origin.getX() + plan.centerX() + d[0] * i + d[1] * k, z = origin.getZ() + plan.centerZ() + d[1] * i + d[0] * k;
                    now[k + 3] = Double.NaN;
                    for (int n = -1; n <= 1; n++) {
                        double ref = i == half ? io.github.iixtapout.rebuildrome.military.Duty.surface(level, x, z).getY()
                                : k + n < -3 || k + n > 3 ? Double.NaN : feet[k + n + 3];
                        if (Double.isNaN(ref)) continue;
                        double g = io.github.iixtapout.rebuildrome.military.tactics.FormationService.ground(level, x + 0.5, z + 0.5, ref);
                        if (!Double.isNaN(g) && Math.abs(g - ref) <= 1.01) { now[k + 3] = g; break; }
                    }
                    if (!Double.isNaN(now[k + 3])) lanes++;
                }
                feet = now;
                narrow = Math.min(narrow, lanes);
                if (lanes == 0) {
                    ok = false;
                    RebuildRome.LOGGER.warn("[GameTest] street towards {},{} is blocked {} blocks from the centre", d[0], d[1], i);
                }
            }
            if (ok) open++;
        }
        return new int[]{open, streets, narrow};
    }

    private static void checkVillage(net.minecraft.gametest.framework.GameTestHelper helper, SettlementBuilder.Built built, long buildings) {
        {
            var level = helper.getLevel();
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            // 1) no building floats, no MineColonies hut blocks
            for (SettlementBuilder.Placed placed : built.placed()) {
                var bp = placed.blueprint();
                var res = placed.placement().result();
                int floating = 0;
                for (int z = 0; z < bp.sizeZ(); z++)
                    for (int x = 0; x < bp.sizeX(); x++) {
                        var k = BlueprintPlacer.classify(bp.blockId(x, bp.groundLevel(), z));
                        if (k != BlueprintPlacer.Kind.KEEP && k != BlueprintPlacer.Kind.SOLID) continue;
                        int[] r = BlueprintPlacer.rotate(x, z, bp, placed.rotation());
                        p.set(res.origin().getX() + r[0], res.origin().getY() + bp.groundLevel(), res.origin().getZ() + r[1]);
                        if (level.getBlockState(p).isAir()) {
                            floating++;
                            RebuildRome.LOGGER.warn("[GameTest] {} air under ground layer at {} (bp {},{}) above={} below={} plot={} rot={}",
                                    bp.name(), p.immutable(), x, z, level.getBlockState(p.above()), level.getBlockState(p.below()),
                                    placed.plot().footprint(), placed.rotation());
                            int gx = p.getX() - built.origin().getX(), gz = p.getZ() - built.origin().getZ();
                            RebuildRome.LOGGER.warn("[GameTest]   grid {},{} road={} plaza={} others={}", gx, gz, built.plan().isRoad(gx, gz),
                                    built.plan().plaza().contains(gx, gz), built.plan().plots().stream()
                                            .filter(o -> o != placed.plot() && o.footprint().expand(2).contains(gx, gz)).map(o -> o.spec().id() + o.footprint()).toList());
                        }
                    }
                helper.assertTrue(floating == 0, bp.name() + " floats at " + floating + " columns");
            }
            // 2) streets are walkable: neighbouring street cells differ by at most one block
            SettlementPlan plan = built.plan();
            BlockPos base = built.origin();
            HeightGrid after = TerrainSampler.sample(level, base, plan.width(), plan.depth(), helper.absolutePos(BlockPos.ZERO).getY());
            int steep = 0;
            for (int z = 0; z < plan.depth(); z++)
                for (int x = 0; x < plan.width() - 1; x++)
                    if (Math.abs(Math.max(Math.abs(x - plan.centerX()), Math.abs(z - plan.centerZ()))
                            - io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS) > 4       // gatehouses span the street
                            && plan.isRoad(x, z) && plan.isRoad(x + 1, z) && Math.abs(after.get(x, z) - after.get(x + 1, z)) > 1) steep++;
            helper.assertTrue(steep <= 3, steep + " street steps higher than one block");
            // 2b) every main street leads out of the settlement: through the gate in the ring wall to the edge of the plan
            int[] out = waysOut(level, plan, base);
            RebuildRome.LOGGER.info("[GameTest] ways out of the settlement: {} of {} main streets, narrowest {} blocks", out[0], out[1], out[2]);
            helper.assertTrue(out[1] >= 3 && out[0] == out[1], "only " + out[0] + "/" + out[1] + " main streets lead out");
            helper.assertTrue(out[2] >= 3, "gate only " + out[2] + " blocks wide");
            // 3) no hut blocks anywhere
            int huts = 0, placeholders = 0;
            for (BlockPos q : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(SIZE - 1, 47, SIZE - 1)))) {
                var key = BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock());
                if (key.getPath().startsWith("blockhut")) huts++;
                if (key.getNamespace().equals("structurize")) placeholders++;
            }
            helper.assertTrue(huts == 0, huts + " MineColonies hut blocks in AI village");
            helper.assertTrue(placeholders == 0, placeholders + " Structurize placeholder blocks left in AI village");

            // entrances: the door exists in the world where the rotation says, and its side faces a street or the plaza
            int doors = 0, doorsOk = 0, doorsFacing = 0;
            for (SettlementBuilder.Placed placed : built.placed()) {
                int[] e = placed.blueprint().entrance();
                if (e == null) continue;
                doors++;
                int[] r = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.rotate(e[0], e[2], placed.blueprint(), placed.rotation());
                BlockPos door = placed.placement().origin().offset(r[0], e[1], r[1]);
                if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(door).getBlock()).getPath().contains("door")) doorsOk++;
                int side = (e[3] + placed.rotation().ordinal()) % 4;
                if (io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner.facesAccess(placed.plot().footprint(), side,
                        built.plan().roads(), built.plan().plaza(), built.plan().width(), built.plan().depth(),
                        io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner.Params.DEFAULT)) doorsFacing++;
            }
            helper.assertTrue(doorsOk == doors, "only " + doorsOk + "/" + doors + " entrance doors found where expected");
            helper.assertTrue(doorsFacing >= doors * 0.8, "only " + doorsFacing + "/" + doors + " entrances face a street");
            RebuildRome.LOGGER.info("[GameTest] {} village: {}/{} entrances face a street or the plaza", built.plan().plaza().sizeX() < 20 ? "organic" : "grid", doorsFacing, doors);
            RebuildRome.LOGGER.info("[GameTest] village: {} plots built ({} buildings)", built.placed().size(), buildings);
            SceneExporter.export(level, helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(SIZE - 1, 47, SIZE - 1)), "greek_village_on_hills");
        }
    }
}
