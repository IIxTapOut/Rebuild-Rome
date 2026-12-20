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
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** M3: a complete Greek village on rolling hills, built through the placement queue. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SettlementGameTests {
    private static final int SIZE = 150;

    @GameTest(template = "village", timeoutTicks = 12000)
    public static void greek_village_on_hills(GameTestHelper helper) {
        // Rolling hills, height 3..17 relative to the test floor.
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int h = (int) Math.round(10 + 4 * Math.sin(x / 17.0) + 3 * Math.cos(z / 13.0) + 1.5 * Math.sin((x + z) / 9.0));
                for (int y = 1; y <= h; y++)
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            (y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
            }
        BlockPos center = helper.absolutePos(new BlockPos(SIZE / 2, 10, SIZE / 2));
        SettlementBuilder.Built built = SettlementBuilder.build(helper.getLevel(), center, "greek", 3, 1234L,
                GridPlanner.Params.DEFAULT).orElseThrow();
        long buildings = built.plan().plotsForTier(3).stream().filter(p -> !p.spec().role().equals("decor")).count();
        helper.assertTrue(buildings >= 10, "too few buildings planned: " + buildings);

        helper.succeedWhen(() -> {
            helper.assertTrue(built.ticket().isDone(), "village still under construction");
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
                        if (level.getBlockState(p).isAir()) floating++;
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
                    if (plan.isRoad(x, z) && plan.isRoad(x + 1, z) && Math.abs(after.get(x, z) - after.get(x + 1, z)) > 1) steep++;
            helper.assertTrue(steep <= 3, steep + " street steps higher than one block");
            // 3) no hut blocks anywhere
            int huts = 0, placeholders = 0;
            for (BlockPos q : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(SIZE - 1, 47, SIZE - 1)))) {
                var key = BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock());
                if (key.getPath().startsWith("blockhut")) huts++;
                if (key.getNamespace().equals("structurize")) placeholders++;
            }
            helper.assertTrue(huts == 0, huts + " MineColonies hut blocks in AI village");
            helper.assertTrue(placeholders == 0, placeholders + " Structurize placeholder blocks left in AI village");

            RebuildRome.LOGGER.info("[GameTest] greek village: {} plots built ({} buildings)", built.placed().size(), buildings);
            SceneExporter.export(level, helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(SIZE - 1, 47, SIZE - 1)), "greek_village_on_hills");
        });
    }
}
