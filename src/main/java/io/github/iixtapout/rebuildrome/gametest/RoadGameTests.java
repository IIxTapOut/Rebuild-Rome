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
        // a canopy (no trunk under the road) hanging over x 18..28 at y 12..13
        for (int x = 18; x <= 28; x++) for (int z = 45; z <= 105; z++) for (int y = 12; y <= 13; y++)
            level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.JUNGLE_LEAVES.defaultBlockState(), 2);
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
        // the canopy over the road is gone
        int y0 = helper.absolutePos(BlockPos.ZERO).getY(), underCanopy = 0;
        for (int k = 0; k < road.points(); k++) {
            BlockPos above = new BlockPos(road.px[k], y0 + 12, road.pz[k]);
            BlockPos rel = helper.relativePos(above);
            int lx = Math.abs(rel.getX()), lz = Math.abs(rel.getZ());
            if (lx < 20 || lx > 26 || lz < 47 || lz > 103) continue;
            underCanopy++;
            helper.assertTrue(!level.getBlockState(above).is(Blocks.JUNGLE_LEAVES), "canopy left over the road at " + helper.relativePos(above));
        }
        helper.assertTrue(underCanopy >= 3, "road did not pass under the canopy: " + underCanopy);
        // lanterns beside the road
        long lanterns = BlockPos.betweenClosedStream(helper.absolutePos(new BlockPos(0, 1, 40)), helper.absolutePos(new BlockPos(149, 30, 110)))
                .filter(q -> level.getBlockState(q).is(Blocks.LANTERN)).count();
        helper.assertTrue(lanterns >= road.points() / RoadStyle.LANTERN_EVERY - 2, "lanterns: " + lanterns);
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

    /** A place is founded on a road: it leads round it, and its bridge beyond is still known as a bridge, at the right points. */
    @GameTest(template = "village", timeoutTicks = 400, batch = "road_moved")
    public static void a_road_keeps_its_bridge_when_it_is_moved(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int z = 20; z < 130; z++) for (int x = 0; x < 150; x++) for (int y = 1; y <= 5; y++) {
            boolean river = x >= 112 && x <= 130;
            level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (river ? y == 1 ? Blocks.SAND : Blocks.WATER : y == 5 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
        }
        var a = RoadService.pointNode(helper.absolutePos(new BlockPos(6, 5, 75)), "roman");
        var b = RoadService.pointNode(helper.absolutePos(new BlockPos(146, 5, 75)), "roman");
        var road = RoadService.planNow(level, a, b, false).orElseThrow(() -> new IllegalStateException("no road planned"));
        int x0 = helper.absolutePos(BlockPos.ZERO).getX(), z0 = helper.absolutePos(BlockPos.ZERO).getZ(), k0 = 0, k1 = 0;
        for (int k = 0; k < road.points(); k++) { if (road.px[k] <= x0 + 112) k0 = k; if (road.px[k] <= x0 + 130) k1 = k; }
        road.spans = java.util.List.of(new io.github.iixtapout.rebuildrome.road.BridgeRules.Span(k0, k1, helper.absolutePos(new BlockPos(0, 5, 0)).getY(), true, 2, 9.5));        // as measured for the boats
        int mid = 0;
        while (road.px[mid] < x0 + 62) mid++;
        double mx = road.px[mid], mz = road.pz[mid];                               // on the road itself, wherever it runs: the village of a test next door may have pushed it aside
        int moved = RoadService.goRound(level, "s:test", (x, z) -> Math.abs(x - mx) < 6 && Math.abs(z - mz) < 12);
        var now = RoadState.get(level).roads().stream().filter(r -> r.id.equals(road.id)).findFirst().orElseThrow();
        helper.assertTrue(moved >= 1 && now != road, "the road was not moved");
        helper.assertTrue(now.spans.size() == 1, "its bridge is gone: " + now.spans);
        var s = now.spans.getFirst();
        helper.assertTrue(Math.abs(now.px[s.k0()] - x0 - 112) <= 2 && Math.abs(now.px[s.k1()] - x0 - 130) <= 2, "the bridge lies at " + (now.px[s.k0()] - x0) + " to " + (now.px[s.k1()] - x0));
        helper.assertTrue(s.measured() && s.lift() == 2 && s.mid() == 9.5, "its measures are lost: " + s);
        RoadState.get(level).roads().remove(now);
        helper.succeed();
    }

    /** A village joins a road that leads past: whoever travels takes the road, then the fork. */
    @GameTest(template = "village", timeoutTicks = 200, skyAccess = true)
    public static void a_fork_leads_from_the_road_to_the_village(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int z = 40; z < 140; z++) for (int x = 0; x < 150; x++) for (int y = 1; y <= 5; y++)
            level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y == 5 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
        var a = RoadService.pointNode(helper.absolutePos(new BlockPos(8, 5, 60)), "roman");
        var b = RoadService.pointNode(helper.absolutePos(new BlockPos(140, 5, 60)), "roman");
        var c = RoadService.pointNode(helper.absolutePos(new BlockPos(76, 5, 130)), "roman");
        var road = RoadService.planNow(level, a, b, false).orElseThrow(() -> new IllegalStateException("no road"));
        int mid = road.points() / 2;
        var fork = RoadService.node(level, RoadState.junction(road.id, road.px[mid], road.pz[mid])).orElseThrow();
        var branch = RoadService.planNow(level, c, fork, false).orElseThrow(() -> new IllegalStateException("no branch"));
        var way = io.github.iixtapout.rebuildrome.road.RoadNet.way(level, a.key(), c.key(), true).orElseThrow(() -> new IllegalStateException("the fork is not found"));
        double length = RoadRules.length(way);
        RebuildRome.LOGGER.info("[GameTest] way over a fork: {} blocks, road {}, branch {}", (int) length, road.points(), branch.points());
        helper.assertTrue(Math.abs(length - mid - branch.points()) < 14, "strange way: " + length);
        helper.assertTrue(Math.hypot(way.getFirst()[0] - road.x(0), way.getFirst()[1] - road.z(0)) < 3, "it does not start at the start");
        helper.assertTrue(io.github.iixtapout.rebuildrome.road.RoadNet.way(level, a.key(), c.key(), false).isPresent(), "a fork is no town: armies pass it");
        // a town is founded on the road, between its start and the fork: the road leads round it, the net still holds together
        RoadState.get(level).roads().remove(branch);
        for (int n = 0; n < 60 && !road.complete(); n++) RoadService.build(level, 100000);
        BlockPos town = helper.absolutePos(new BlockPos(74, 5, 60));
        helper.assertTrue(RoadService.goRound(level, "c:-77", (x, z) -> Math.abs(x - town.getX()) < 20 && Math.abs(z - town.getZ()) < 20) == 1, "the road is not moved");
        var round = RoadState.get(level).roads().stream().filter(r -> r.id.equals(road.id)).findFirst().orElseThrow();
        for (int k = 0; k < round.points(); k++) {
            helper.assertTrue(Math.abs(round.px[k] - town.getX()) > 14 || Math.abs(round.pz[k] - town.getZ()) > 14, "still through the town at " + k);
            if (k > 0) helper.assertTrue(Math.hypot(round.x(k) - round.x(k - 1), round.z(k) - round.z(k - 1)) < 3, "a gap at " + k);
        }
        java.util.Set<Block> stone = new java.util.HashSet<>(Arrays.asList(RoadStyle.ROMAN.paveBlocks()));
        helper.assertTrue(!stone.contains(level.getBlockState(town.atY(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, town.getX(), town.getZ()) - 1)).getBlock()), "old paving left in the town");
        RoadState.get(level).roads().remove(round);
        helper.succeed();
    }
}
