package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.road.RoadRules;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.road.RoadState;
import io.github.iixtapout.rebuildrome.road.RoadStyle;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

/** Roman road across meadow, hill, pond and a tree; a man-made block on the way stays untouched. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoadGameTests {

    @GameTest(template = "village", timeoutTicks = 600)
    public static void roman_road_crosses_hill_pond_and_wood(GameTestHelper helper) {
        var level = helper.getLevel();
        // terrain: meadow at y=5, a hill (to y=13) around x=60, a pond x 92..101, a tree at x=40
        for (int z = 40; z < 110; z++)
            for (int x = 0; x < 150; x++) {
                int h = 5;
                double hill = 8 - Math.abs(x - 60) / 3.0 - Math.abs(z - 75) / 6.0;
                if (hill > 0) h += (int) hill;
                boolean pond = x >= 92 && x <= 101 && z >= 50 && z <= 100;
                for (int y = 1; y <= h; y++)
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            (y == h ? (pond ? Blocks.SAND : Blocks.GRASS_BLOCK) : y >= h - 2 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
                if (pond) {
                    for (int y = 3; y <= 5; y++) level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.WATER.defaultBlockState(), 2);
                    level.setBlock(helper.absolutePos(new BlockPos(x, 2, z)), Blocks.SAND.defaultBlockState(), 2);
                }
            }
        for (int y = 6; y <= 10; y++) level.setBlock(helper.absolutePos(new BlockPos(40, y, 75)), Blocks.OAK_LOG.defaultBlockState(), 2);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 9; y <= 11; y++)
            if (dx != 0 || dz != 0) level.setBlock(helper.absolutePos(new BlockPos(40 + dx, y, 75 + dz)), Blocks.OAK_LEAVES.defaultBlockState(), 2);
        BlockPos statue = helper.absolutePos(new BlockPos(120, 6, 75));
        level.setBlock(statue, Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 2);

        var a = RoadService.pointNode(helper.absolutePos(new BlockPos(8, 5, 75)), "roman");
        var b = RoadService.pointNode(helper.absolutePos(new BlockPos(140, 5, 75)), "roman");
        var road = RoadService.planNow(level, a, b, false).orElseThrow(() -> new IllegalStateException("no road planned"));
        for (int n = 0; n < 50 && !road.complete(); n++) RoadService.build(level, 100000);
        helper.assertTrue(road.complete(), "road not laid: " + road.built.cardinality() + "/" + road.segments());

        Block[] pave = RoadStyle.ROMAN.paveBlocks();
        Block[] slabs = RoadStyle.ROMAN.paveSlabs();
        int paved = 0, bridge = 0, checked = 0;
        for (int k = 5; k < road.points() - 5; k += 3) {
            int x = road.px[k], z = road.pz[k], y = Math.floorDiv(road.ph[k], 2);
            var s = level.getBlockState(new BlockPos(x, y, z));
            var above = level.getBlockState(new BlockPos(x, y + 1, z));
            checked++;
            if (Arrays.asList(pave).contains(s.getBlock()) || Arrays.asList(slabs).contains(above.getBlock())) paved++;
            if (s.is(Blocks.STONE_BRICKS) || Arrays.asList(pave).contains(s.getBlock()) && !level.getBlockState(new BlockPos(x, y - 1, z)).isSolid()) bridge++;
        }
        RebuildRome.LOGGER.info("[GameTest] road: {} points, {} stretches, paved {}/{}, bridge points {}", road.points(), road.segments(), paved, checked, bridge);
        helper.assertTrue(paved >= checked * 0.85, "paving missing: " + paved + "/" + checked);
        // grade
        for (int k = 1; k < road.points(); k++)
            helper.assertTrue(Math.abs(road.ph[k] - road.ph[k - 1]) <= 1, "too steep at " + k);
        // the tree is gone, the statue stays
        helper.assertTrue(!level.getBlockState(helper.absolutePos(new BlockPos(40, 8, 75))).is(Blocks.OAK_LOG)
                || Math.abs(road.pz[road.points() / 4] - helper.absolutePos(new BlockPos(0, 0, 75)).getZ()) > 4, "tree not cleared");
        helper.assertTrue(level.getBlockState(statue).is(Blocks.CHISELED_STONE_BRICKS), "statue destroyed");
        // over the pond: deck above water
        boolean deck = false;
        for (int k = 0; k < road.points(); k++) {
            int lx = road.px[k] - helper.absolutePos(BlockPos.ZERO).getX();
            if (lx < 94 || lx > 99) continue;
            int y = Math.floorDiv(road.ph[k], 2);
            if (y >= helper.absolutePos(new BlockPos(0, 5 + RoadRules.BRIDGE_CLEARANCE, 0)).getY() - 1 && !level.getBlockState(new BlockPos(road.px[k], y, road.pz[k])).isAir()) deck = true;
        }
        helper.assertTrue(deck, "no bridge deck over the pond");
        RoadState.get(level).roads().remove(road);
        helper.succeed();
    }
}
