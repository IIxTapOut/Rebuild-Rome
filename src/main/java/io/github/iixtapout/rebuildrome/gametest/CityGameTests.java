package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.CityWalls;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.function.DoubleBinaryOperator;

/** The city planner in the world: measured buildings, a whole city on hills and at a river, walked through on foot. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CityGameTests {
    private CityGameTests() {}

    private static final int RADIUS = 90, HALF = RADIUS + 62;

    /** Every building of the list exists, its hut lies above the ground, its entrance leads out. */
    @GameTest(template = "empty_small", timeoutTicks = 1200)
    public static void city_buildings_are_measured(GameTestHelper helper) {
        var all = CityCatalog.INSTANCE.buildings();
        helper.succeedWhen(() -> {
            helper.assertTrue(all.isDone(), "still measuring");
            helper.assertTrue(all.join().size() >= 56, "buildings: " + all.join().size());
            all.join().forEach((id, b) -> {
                var s = b.shape();
                helper.assertTrue(s.lift() >= 1 && s.lift() <= 11, id + " anchor lift " + s.lift());
                helper.assertTrue(b.entry().pack().equals("roma") == (s.hut() == null), id + " hut " + s.hut());
                helper.assertTrue(Math.max(s.sizeX(), s.sizeZ()) <= 110, id + " size " + s);
            });
        });
    }

    @GameTest(template = "empty_small", timeoutTicks = 24000, batch = "city_hills")
    public static void city_on_hills(GameTestHelper helper) {
        city(helper, "city_hills", 6000, (x, z) -> 12 + 5 * Math.sin(x / 24.0) + 4 * Math.cos(z / 19.0) + 1.5 * Math.sin((x + z) / 9.0), -99);
    }

    @GameTest(template = "empty_small", timeoutTicks = 24000, batch = "city_river")
    public static void city_at_a_river(GameTestHelper helper) {
        city(helper, "city_river", 9000, (x, z) -> {
            double r = Math.abs(x - 58 - 14 * Math.sin(z / 40.0));
            return r < 8 ? 4 : 11 + Math.min(7, (r - 8) * 0.14) + 0.8 * Math.sin(z / 11.0);
        }, 9);
    }

    /** Steep ground rising towards the north: terraces, stairs and a wall that climbs. */
    @GameTest(template = "empty_small", timeoutTicks = 24000, batch = "city_slope", required = true)
    public static void city_on_a_slope(GameTestHelper helper) {
        city(helper, "city_slope", 12000, (x, z) -> 40 - z * 0.24 + 1.5 * Math.sin(x / 16.0), -99);
    }

    /**
     * Shapes land far away from the other tests, has a city planned there and built with wall, and looks at the result.
     *
     * @param sea y of the water surface relative to the bottom of the land
     */
    private static void city(GameTestHelper helper, String name, int away, DoubleBinaryOperator height, int sea) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = new BlockPos(away, helper.absolutePos(BlockPos.ZERO).getY(), away);
        int x0 = mid.getX() - HALF, z0 = mid.getZ() - HALF, size = 2 * HALF + 1;
        for (int cz = z0 >> 4; cz <= (z0 + size) >> 4; cz++) for (int cx = x0 >> 4; cx <= (x0 + size) >> 4; cx++) level.setChunkForced(cx, cz, true);
        CityState.City[] city = new CityState.City[1];
        boolean[] failed = new boolean[1];
        int[] row = {0};
        helper.onEachTick(() -> {                                       // the land first, some rows per tick
            if (row[0] >= size) return;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int n = 0; n < 6 && row[0] < size; n++, row[0]++)
                for (int x = 0; x < size; x++) {
                    int h = (int) Math.round(height.applyAsDouble(x - HALF, row[0] - HALF)), top = mid.getY() + h;
                    for (int y = Math.max(mid.getY() - 40, top - 14); y <= top; y++)
                        level.setBlock(p.set(x0 + x, y, z0 + row[0]), (y == top ? h < sea ? Blocks.GRAVEL : Blocks.GRASS_BLOCK : y >= top - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
                    for (int y = top + 1; y <= mid.getY() + sea; y++) level.setBlock(p.set(x0 + x, y, z0 + row[0]), Blocks.WATER.defaultBlockState(), 2);
                    if ((x * 7 + row[0] * 13) % 211 == 0 && h >= sea)    // a tree now and then
                        for (int y = 1; y <= 5; y++) level.setBlock(p.set(x0 + x, top + y, z0 + row[0]), Blocks.OAK_LOG.defaultBlockState(), 2);
                }
            if (row[0] >= size)
                CityService.propose(level, mid.above((int) height.applyAsDouble(0, 0) + 1), RADIUS, 0, -1, (d, c) -> {
                    city[0] = c;
                    failed[0] = c == null;
                    if (c != null) CityService.carryOut(level, c, 5, true);
                });
        });
        helper.succeedWhen(() -> {
            if (failed[0]) throw new IllegalStateException("no plan");
            helper.assertTrue(city[0] != null && !city[0].working, "city still under construction");
            try {
                check(level, city[0], name);
            } catch (IllegalStateException e) {
                RebuildRome.LOGGER.error("[GameTest] {}: {}", name, e.getMessage());
                throw e;
            } finally {
                SceneExporter.export(level, new BlockPos(x0 + 20, mid.getY() - 2, z0 + 20), new BlockPos(x0 + size - 20, mid.getY() + 75, z0 + size - 20), name);
                CityState.get(level).remove(city[0]);
            }
            for (int cz = z0 >> 4; cz <= (z0 + size) >> 4; cz++) for (int cx = x0 >> 4; cx <= (x0 + size) >> 4; cx++) level.setChunkForced(cx, cz, false);
        });
    }

    private static void require(boolean ok, String message) { if (!ok) throw new IllegalStateException(message); }

    private static void check(ServerLevel level, CityState.City c, String name) {
        CityPlan p = c.plan;
        // on foot from the crossing through all streets, at most a step up or down at a time
        double[] feet = new double[p.w * p.d];
        java.util.Arrays.fill(feet, Double.NaN);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        int start = p.cz * p.w + p.cx, streets = 0, reached = 0;
        feet[start] = FormationService.ground(level, c.x0 + p.cx + 0.5, c.z0 + p.cz + 0.5, p.level[start] + 1);
        q.add(start);
        while (!q.isEmpty()) {
            int i = q.poll();
            for (int k = 0; k < 4; k++) {
                int x = i % p.w + (k == 0 ? 1 : k == 1 ? -1 : 0), z = i / p.w + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (x < 0 || z < 0 || x >= p.w || z >= p.d || !Double.isNaN(feet[z * p.w + x]) || p.streetKind[z * p.w + x] < 0 && p.use[z * p.w + x] != CityPlan.SITE) continue;
                double g = FormationService.ground(level, c.x0 + x + 0.5, c.z0 + z + 0.5, feet[i]);
                if (Double.isNaN(g) || Math.abs(g - feet[i]) > 1.08) continue;           // a path lies a little lower than a full block
                feet[z * p.w + x] = g;
                q.add(z * p.w + x);
            }
        }
        // (lantern posts stand on the kerb; paths outside are wide enough to pass a bump, their entrances are checked below)
        int[][] missed = new int[4][3];
        for (int i = 0; i < p.w * p.d; i++) {
            if (p.streetKind[i] < 0) continue;
            boolean path = p.streetKind[i] == io.github.iixtapout.rebuildrome.city.plan.Street.Kind.OUTSIDE.ordinal();
            if (Double.isNaN(feet[i])) { int[] m = missed[p.streetKind[i]]; m[0]++; m[1] = c.x0 + i % p.w; m[2] = c.z0 + i / p.w; }
            if (path) continue;
            streets++;
            if (!Double.isNaN(feet[i])) reached++;
        }
        int shown = 0;
        for (int i = p.w + 1; i < p.w * (p.d - 1) - 1 && shown < 6; i++) {               // where the way ends
            if (p.streetKind[i] < 0 || !Double.isNaN(feet[i]) || i % 5 != 0) continue;
            for (int j : new int[]{i - 1, i + 1, i - p.w, i + p.w}) {
                if (Double.isNaN(feet[j]) || p.streetKind[j] < 0 || p.streetKind[i] != 3) continue;
                BlockPos b = new BlockPos(c.x0 + i % p.w, p.level[i], c.z0 + i / p.w);
                RebuildRome.LOGGER.info("[GameTest] {}: stuck before {} level {} ({} / {} / {}), standing at {} on level {}", name, b.toShortString(), p.level[i], level.getBlockState(b),
                        level.getBlockState(b.above()), level.getBlockState(b.above(2)), feet[j], p.level[j]);
                shown++;
                break;
            }
        }
        RebuildRome.LOGGER.info("[GameTest] {}: missed main {}, side {}, lane {}, outside {}", name, missed[0], missed[1], missed[2], missed[3]);
        RebuildRome.LOGGER.info("[GameTest] {}: {} lots, {} gates, {} of {} street columns reached", name, p.lots.size(), p.wall.gates().size(), reached, streets);
        require(reached > streets * 0.96, "only " + reached + " of " + streets + " street columns can be reached");
        for (Lot l : p.lots) {
            if (l == p.forum()) continue;
            boolean ok = false;
            for (int k = 1; k <= 3; k++) {
                int dx = l.side() == 1 ? k : l.side() == 3 ? -k : 0, dz = l.side() == 2 ? k : l.side() == 0 ? -k : 0;
                ok |= !Double.isNaN(feet[(l.doorZ() + dz) * p.w + l.doorX() + dx]);
            }
            require(ok, "no way to " + l.wish().id());
        }
        // out through every gate to where the overland roads join
        require(!p.wall.gates().isEmpty(), "no gate");
        for (WallPlan.Gate g : p.wall.gates()) {
            int dx = g.side() == 1 ? 1 : g.side() == 3 ? -1 : 0, dz = g.side() == 2 ? 1 : g.side() == 0 ? -1 : 0;
            require(!Double.isNaN(feet[(g.z() + dz * 14) * p.w + g.x() + dx * 14]), "gate " + g + " does not let anybody out");
        }
        // the wall stands without a gap: masonry at every column of its axis
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (WallPlan.Curtain w : p.wall.curtains())
            for (int i = w.from(); i <= w.to(); i++) {
                BlockState s = level.getBlockState(at.set(c.x0 + (w.alongX() ? i : w.line()), w.level() + 5, c.z0 + (w.alongX() ? w.line() : i)));
                require(s.blocksMotion(), "gap in the wall at " + at.toShortString() + ": " + s);
            }
        // sites are level, nothing hangs in the air, no half trees
        for (Lot l : p.lots) {
            var r = l.rect();
            for (int z = r.minZ(); z <= r.maxZ(); z += 3)
                for (int x = r.minX(); x <= r.maxX(); x += 3) {
                    require(level.getBlockState(at.set(c.x0 + x, l.level(), c.z0 + z)).blocksMotion(), l.wish().id() + ": hole in the site at " + at.toShortString());
                    require(level.getBlockState(at.set(c.x0 + x, l.level() - 1, c.z0 + z)).blocksMotion(), l.wish().id() + ": site hangs in the air at " + at.toShortString());
                    BlockState above = level.getBlockState(at.set(c.x0 + x, l.level() + 1, c.z0 + z));
                    require(!above.blocksMotion(), l.wish().id() + ": " + above + " on the site at " + at.toShortString());
                }
        }
        int logs = 0;
        for (int i = 0; i < p.w * p.d; i++) {
            if (p.use[i] == CityPlan.NATURAL) continue;
            for (int y = 1; y < 12; y++) if (level.getBlockState(at.set(c.x0 + i % p.w, p.level[i] + y, c.z0 + i / p.w)).is(BlockTags.LOGS)) logs++;
        }
        require(logs == 0, logs + " logs left on streets and sites");
    }
}
