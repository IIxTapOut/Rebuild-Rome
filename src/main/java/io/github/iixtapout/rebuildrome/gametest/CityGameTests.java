package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityMenu;
import io.github.iixtapout.rebuildrome.city.CityOrders;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.FreeBuild;
import io.github.iixtapout.rebuildrome.city.LotGreen;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.CityWalls;
import io.github.iixtapout.rebuildrome.city.TreeFeller;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.road.RoadState;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.town.Stuff;
import io.github.iixtapout.rebuildrome.town.TownService;
import io.github.iixtapout.rebuildrome.town.TownState;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;

/** The city planner in the world: measured buildings, a whole city on hills and at a river, walked through on foot. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CityGameTests {
    private CityGameTests() {}

    static final int RADIUS = 90, HALF = RADIUS + 62;

    /** The yard of a finished house turns green by itself: something on the grass, nothing on the way, walls untouched. */
    @GameTest(template = "empty_small", timeoutTicks = 100)
    public static void yards_of_finished_houses_turn_green(GameTestHelper h) {
        int grass = 0, plants = 0;
        for (int x = 0; x < 9; x++)
            for (int z = 0; z < 9; z++) {
                h.setBlock(x, 1, z, x == 4 ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK);
                if (z == 0) h.setBlock(x, 2, z, Blocks.BRICKS);
            }
        int n = io.github.iixtapout.rebuildrome.city.YardPlants.plant(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(8, 5, 8)), h.absolutePos(new BlockPos(0, 3, 0)).getY());
        for (int x = 0; x < 9; x++)
            for (int z = 1; z < 9; z++) {
                BlockState s = h.getBlockState(new BlockPos(x, 2, z));
                if (x == 4) h.assertTrue(s.isAir(), "something grows on the way");
                else { grass++; if (!s.isAir()) { plants++; h.assertTrue(s.canSurvive(h.getLevel(), h.absolutePos(new BlockPos(x, 2, z))), s + " cannot stay"); } }
            }
        h.assertTrue(n == plants && plants >= grass / 10 && plants <= grass * 3 / 4, plants + " plants on " + grass + " blocks of grass");
        h.succeed();
    }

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
                if (b.people().equals(CityCatalog.ROMAN) && !b.entry().laid()) helper.assertTrue(io.github.iixtapout.rebuildrome.town.TownBuilding.Registry.INSTANCE.all().containsKey(b.entry().path()), id + " is good for nothing");
                helper.assertTrue(Math.max(s.sizeX(), s.sizeZ()) <= (b.people().equals("rome") ? 190 : id.contains(":wonder/") ? 130 : 110), id + " size " + s);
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
        BlockPos mid = middle(helper, away);
        CityState.City[] city = new CityState.City[1];
        boolean[] failed = new boolean[1];
        BlockPos ruin = mid.offset(24, (int) Math.round(height.applyAsDouble(24, 24)), 24);
        boolean old = name.equals("city_hills");
        land(helper, mid, height, sea, 0, () -> {
            if (old) ruin(level, ruin);
            if (old) crowns(level, mid);
            CityService.propose(level, mid.above((int) height.applyAsDouble(0, 0) + 1), RADIUS, 0, -1, (d, c) -> {
                city[0] = c;
                failed[0] = c == null;
                if (c != null) CityService.carryOut(level, c, 5, true);
            });
        });
        helper.succeedWhen(() -> {
            if (failed[0]) throw new IllegalStateException("no plan");
            helper.assertTrue(city[0] != null && !city[0].working, "city still under construction");
            finish(level, mid, name, 0, city[0], () -> {
                check(level, city[0], name, true);
                if (!old) return;
                wholeTrees(level, city[0]);
                java.util.List<String> left = new java.util.ArrayList<>();
                for (BlockPos p : BlockPos.betweenClosed(ruin.offset(-2, -8, -2), ruin.offset(10, 12, 12)))
                    if (level.getBlockState(p).is(Blocks.NETHERRACK) || level.getBlockState(p).is(Blocks.CRYING_OBSIDIAN)) left.add(p.subtract(ruin).toShortString() + " below " + level.getBlockState(p.above()).getBlock());
                require(left.isEmpty(), left.size() + " blocks of the old ruin are left: " + left);
            });
        });
    }

    /** Leaves for the bare trunks of {@link #land}. */
    private static void crowns(ServerLevel level, BlockPos mid) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int z = 0; z <= 2 * HALF; z++) for (int x = 0; x <= 2 * HALF; x++) {
            if ((x * 7 + z * 13) % 211 != 0) continue;
            int wx = mid.getX() - HALF + x, wz = mid.getZ() - HALF + z, top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
            if (!level.getBlockState(p.set(wx, top, wz)).is(Blocks.OAK_LOG)) continue;
            for (int dy = -2; dy <= 1; dy++) for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++)
                if (Math.abs(dx) + Math.abs(dz) + Math.max(0, dy) < 4 && level.getBlockState(p.set(wx + dx, top + dy, wz + dz)).isAir()) level.setBlock(p, Blocks.OAK_LEAVES.defaultBlockState(), 2 | 16);
        }
    }

    /** No crown without a trunk, no trunk without a crown, neither in the city nor around it. */
    private static void wholeTrees(ServerLevel level, CityState.City c) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int trees = 0, loose = 0, bare = 0;
        String where = "";
        for (int z = c.z0 - 6; z < c.z0 + c.plan.d + 6; z++) for (int x = c.x0 - 6; x < c.x0 + c.plan.w + 6; x++) {
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
            for (int y = top; y > top - 9; y--) {
                var s = level.getBlockState(p.set(x, y, z));
                if (TreeFeller.wild(s) && TreeFeller.trunkOf(level, p) == null) { if (loose++ == 0) where += " leaf " + p.toShortString(); }
                else if (s.is(Blocks.OAK_LOG) && !level.getBlockState(p.set(x, y + 1, z)).is(Blocks.OAK_LOG)) {
                    trees++;
                    int leaves = 0, planted = 0;
                    for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 1; dy++) {
                        var l = level.getBlockState(p.set(x + dx, y + dy, z + dz));
                        if (TreeFeller.wild(l)) leaves++;
                        else if (l.is(net.minecraft.tags.BlockTags.LEAVES)) planted++;
                    }
                    if (planted == 0 && leaves < 40) { bare++; where += " trunk " + x + ", " + y + ", " + z + " with " + leaves; }
                }
            }
        }
        RebuildRome.LOGGER.info("[GameTest] city_hills: {} trees, {} loose leaves, {} trunks with half a crown", trees, loose, bare);
        require(loose == 0 && bare == 0, loose + " loose leaves, " + bare + " of " + trees + " trees cut in half:" + where);
    }

    /** A broken portal of the world generator: rubble in the ground, two pillars, a chest nobody has opened. */
    private static void ruin(ServerLevel level, BlockPos at) {
        var type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(net.minecraft.world.level.levelgen.structure.BuiltinStructures.SWAMP_HUT);
        var piece = new net.minecraft.world.level.levelgen.structure.structures.SwampHutPiece(level.random, at.getX(), at.getZ());
        piece.move(at.getX() - piece.getBoundingBox().minX(), at.getY() - 3 - piece.getBoundingBox().minY(), at.getZ() - piece.getBoundingBox().minZ());
        var box = piece.getBoundingBox();
        var start = new net.minecraft.world.level.levelgen.structure.StructureStart(type, new net.minecraft.world.level.ChunkPos(at), 0,
                new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(java.util.List.of(piece)));
        level.getChunkAt(at).setStartForStructure(type, start);
        for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++)
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) level.getChunk(cx, cz).addReferenceForStructure(type, new net.minecraft.world.level.ChunkPos(at).toLong());
        for (int z = box.minZ(); z <= box.maxZ(); z++)
            for (int x = box.minX(); x <= box.maxX(); x++) {
                int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                for (int y = top - 2; y <= top; y++) level.setBlock(new BlockPos(x, y, z), Blocks.NETHERRACK.defaultBlockState(), 2);
                if ((x == box.minX() + 1 || x == box.maxX() - 1) && z == box.minZ() + 3) for (int y = top + 1; y <= box.maxY(); y++) level.setBlock(new BlockPos(x, y, z), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
                if (x == box.minX() + 3 && z == box.minZ() + 5) {
                    level.setBlock(new BlockPos(x, top + 1, z), Blocks.CHEST.defaultBlockState(), 2);
                    if (level.getBlockEntity(new BlockPos(x, top + 1, z)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c) c.setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.RUINED_PORTAL, 7);
                }
            }
    }

    /**
     * A town that grows as in a real game: ring after ring, houses going up in between, the wall after the third. At the end
     * it is as good as one built in one go, and working through it once more changes nothing.
     */
    @GameTest(template = "empty_small", timeoutTicks = 40000, batch = "city_rings")
    public static void city_grows_ring_by_ring(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = middle(helper, 15000);
        DoubleBinaryOperator height = (x, z) -> 14 + 6 * Math.sin(x / 27.0) + 4 * Math.cos(z / 21.0) + 1.5 * Math.sin((x - z) / 8.0);
        CityState.City[] city = new CityState.City[1];
        boolean[] failed = new boolean[1];
        int[] step = {0};
        int[][] before = new int[1][];
        land(helper, mid, height, -99, 0, () -> CityService.propose(level, mid.above((int) height.applyAsDouble(0, 0) + 1), RADIUS, 0, -1, (d, c) -> {
            city[0] = c;
            failed[0] = c == null;
        }));
        helper.onEachTick(() -> {
            CityState.City c = city[0];
            if (c == null || c.working || step[0] > 7 || PlacementQueue.pending() > 0) return;
            int s = step[0]++;
            if (s > 0 && s <= 6) CityService.fill(level, c, s - 1, 1);
            if (s <= 5) CityService.carryOut(level, c, s, s == 3);
            if (s == 6) { before[0] = null; }
            if (s == 7) { before[0] = picture(level, c); CityService.carryOut(level, c, 5, false); }
        });
        helper.succeedWhen(() -> {
            if (failed[0]) throw new IllegalStateException("no plan");
            helper.assertTrue(step[0] == 8 && !city[0].working && PlacementQueue.pending() == 0, "city still growing, step " + step[0]);
            finish(level, mid, "city_rings", 0, city[0], () -> {
                check(level, city[0], "city_rings", false);
                int[] after = picture(level, city[0]);
                int changed = 0;
                for (int i = 0; i < after.length; i++) if (after[i] != before[0][i]) {
                    if (changed++ > 8) continue;
                    int w = city[0].plan.w, k = i / LAYERS;
                    RebuildRome.LOGGER.info("[GameTest] city_rings: changed at {} {} (layer {}): {} -> {}, use {}", city[0].x0 + k % w, city[0].z0 + k / w, i % LAYERS - 1,
                            Block.stateById(before[0][i]), Block.stateById(after[i]), city[0].plan.use[k]);
                }
                RebuildRome.LOGGER.info("[GameTest] city_rings: {} blocks changed by working through it again", changed);
                require(changed < 60, changed + " blocks changed when nothing was new");
                int unpaved = 0;
                for (int i = 0; i < city[0].plan.w * city[0].plan.d; i++) {
                    if (city[0].plan.streetKind[i] < 0 || city[0].plan.streetKind[i] == 3) continue;
                    BlockState t = level.getBlockState(new BlockPos(city[0].x0 + i % city[0].plan.w, city[0].plan.level[i], city[0].z0 + i / city[0].plan.w));
                    if (t.is(Blocks.GRASS_BLOCK) || t.is(Blocks.DIRT) || t.isAir()) unpaved++;
                }
                require(unpaved < 10, unpaved + " street columns without paving");
            });
        });
    }

    private static final int LAYERS = 6;

    /** Block states of every column of the city from one below the planned ground to four above. */
    private static int[] picture(ServerLevel level, CityState.City c) {
        int[] out = new int[c.plan.w * c.plan.d * LAYERS];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < c.plan.w * c.plan.d; i++) {
            int x = c.x0 + i % c.plan.w, z = c.z0 + i / c.plan.w;
            int y = c.plan.level[i] == CityPlan.FREE ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1 : c.plan.level[i];
            for (int k = 0; k < LAYERS; k++) out[i * LAYERS + k] = Block.getId(level.getBlockState(p.set(x, y + k - 1, z)));
        }
        return out;
    }

    /** Accepting a plan founds the town: the first houses rise by themselves, exactly on their lots; people move in and pay; everything else is ordered, paid, raised, given up. */
    @GameTest(template = "empty_small", timeoutTicks = 24000, batch = "city_town")
    public static void a_town_is_founded_and_grows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = middle(helper, 18000);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rr_city".getBytes()), "Conditor"));
        player.setPos(mid.getX(), mid.getY() + 20, mid.getZ());
        player.getInventory().clearContent();
        CityState.City[] city = new CityState.City[1];
        boolean[] failed = new boolean[1];
        land(helper, mid, (x, z) -> 10 + 2 * Math.sin(x / 30.0) + 2 * Math.cos(z / 26.0), -99, 0, () -> CityService.propose(level, mid.above(12), RADIUS, 0, -1, (d, c) -> {
            city[0] = c;
            failed[0] = c == null;
            if (c != null) CityMenu.accept(player, c);
        }));
        helper.succeedWhen(() -> {
            if (failed[0]) throw new IllegalStateException("no plan");
            helper.assertTrue(city[0] != null, "still planning");
            CityState.City c = city[0];
            if (c.colony < 0) throw new IllegalStateException("no town founded");
            helper.assertTrue(!c.working, "still laying out the first ring");
            finish(level, mid, "city_town", 0, c, () -> {
                TownState.Town t = CityOrders.town(level, c);
                try {
                    CityOrders.update(level, c);
                    RebuildRome.LOGGER.info("[GameTest] city_town: starts with {}", t.sites.stream().map(s -> s.house.path).toList());
                    require(t.sites.size() + t.houses.size() == 7, "first houses: " + t.sites.size());
                    TownService.finishAll(level, t);
                    CityOrders.update(level, c);
                    require(t.sites.isEmpty() && t.level("townhall") == 1 && t.level("yard") == 1 && TownService.homes(t) == 9, "after the start: " + t.houses.stream().map(h -> h.path + " " + h.role() + " " + h.level).toList() + ", homes " + TownService.homes(t) + ", sites " + t.sites.size());
                    for (int i = 0; i < c.plan.lots.size(); i++) {
                        var b = CityCatalog.INSTANCE.buildings().join().get(c.plan.lots.get(i).wish().id());
                        if (b.entry().laid() || c.lot(i) != CityState.Lot.BUILT) continue;
                        double like = CityService.likeness(level, c, i, b, 1);
                        require(like > 0.97, b.entry().path() + " is only " + Math.round(like * 100) + "% there");
                    }
                    // what everything costs, for the balance
                    for (var x : FreeBuild.pieces()) for (int lv = 1; lv <= 5; lv++) {
                        String bp = x.folder() + "/" + x.path() + (x.leveled() ? lv : "");
                        if (lv > 1 && !x.leveled() || !io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.exists(bp + ".blueprint")) break;
                        var cost = io.github.iixtapout.rebuildrome.town.BuildCost.of(bp, lv > 1 ? x.folder() + "/" + x.path() + (lv - 1) : null);
                        RebuildRome.LOGGER.info("[GameTest] cost {}{}: {} = {} coins, {} s", x.path(), x.leveled() ? " " + lv : "", cost, java.util.Arrays.stream(Stuff.values()).mapToInt(s -> io.github.iixtapout.rebuildrome.town.TownRules.buy(s, cost.of(s))).sum() + cost.coins(), io.github.iixtapout.rebuildrome.town.TownRules.seconds(cost.blocks(), 1));
                    }
                    // built where no lot is, on a slope; not into the town hall, nor onto a street
                    {
                        int n0 = t.sites.size();
                        BlockPos at = new BlockPos(c.x0 + c.plan.w + 6, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.x0 + c.plan.w + 12, mid.getZ()) - 1, mid.getZ() - 6);
                        String why = FreeBuild.place(player, c, t, "officina/casa", at, 1);
                        require(why == null && t.sites.size() == n0 + 1 && t.sites.getLast().rough, "free house: " + why);
                        require("rebuildrome.town.free.taken".equals(FreeBuild.place(player, c, t, "officina/casa", at.offset(3, 0, 3), 0)), "two houses in one another");
                        var hall0 = t.houses.stream().filter(h -> h.role().equals("townhall")).findFirst().orElseThrow();
                        require("rebuildrome.town.free.taken".equals(FreeBuild.place(player, c, t, "officina/casa", hall0.low, 0)), "a house in the town hall");
                        require("rebuildrome.town.free.street".equals(FreeBuild.place(player, c, t, "officina/casa", new BlockPos(c.x0 + c.plan.cx - 4, mid.getY() + 12, c.z0 + c.plan.cz - 45), 0)), "a house on the main street");
                        require(TownService.cancel(level, t, t.sites.getLast().house.anchor, player) && t.sites.size() == n0, "free house not given up");
                    }
                    // people
                    TownService.live(level, t, 600);
                    require(t.people > 5 && t.people <= 9, "people: " + t.people);
                    int due = TownService.tax(level, t);
                    require(due > 0, "nobody pays");
                    // an order takes stone and wood out of the store; without either, coins; without coins, nothing
                    int lot = -1;
                    for (int i : CityOrders.queue(c)) if (c.plan.lots.get(i).wish().id().endsWith("officina/casa")) { lot = i; break; }
                    require(lot >= 0, "no lot for a house: " + CityOrders.queue(c).stream().map(i -> c.plan.lots.get(i).wish().id()).toList());
                    int wood = TownService.stock(level, t, Stuff.WOOD), stone = TownService.stock(level, t, Stuff.STONE);
                    var got = CityOrders.order(level, c, lot, player);
                    require(got == TownService.Answer.ORDERED, "house not ordered: " + got);
                    var site = t.sites.getFirst();
                    require(TownService.stock(level, t, Stuff.WOOD) <= wood - site.paid.wood() + 4 && TownService.stock(level, t, Stuff.STONE) <= stone - site.paid.stone() + 4 && site.paid.wood() > 0,
                            "paid " + site.paid + ", wood " + wood + " -> " + TownService.stock(level, t, Stuff.WOOD));
                    require(site.needs > 20 && site.needs < 180, "a house takes " + site.needs + " seconds");
                    for (int k = 0; k < 100; k++) TownService.build(level, t, site.needs / 200);
                    require(site.done > site.needs * 0.45 && t.houses.size() == 7, "half way: " + site.done + " of " + site.needs);
                    require(TownService.cancel(level, t, site.house.anchor, player) && t.sites.isEmpty() && TownService.stock(level, t, Stuff.WOOD) > wood - site.paid.wood(), "nothing came back");
                    var goods = IndustryState.get(level).of(t.id).goods;
                    goods.clear();
                    CityOrders.update(level, c);
                    require(c.lot(lot) == CityState.Lot.OPEN && CityOrders.order(level, c, lot, player) == TownService.Answer.POOR, "built for nothing");
                    goods.put(TownService.COIN, 500.0);
                    require(CityOrders.order(level, c, lot, player) == TownService.Answer.ORDERED && TownService.coins(level, t) < 500, "coins do not buy a house");
                    TownService.finishAll(level, t);
                    // the town hall: two levels now, the third waits for the next tier
                    var hall = t.houses.stream().filter(h -> h.role().equals("townhall")).findFirst().orElseThrow();
                    goods.put(TownService.COIN, 9000.0);
                    require(TownService.upgrade(level, t, player, hall.anchor) == TownService.Answer.ORDERED, "town hall not raised");
                    TownService.finishAll(level, t);
                    require(hall.level == 2 && CityService.likeness(level, c, CityMenu.hall(c), CityCatalog.INSTANCE.buildings().join().get(c.plan.lots.get(CityMenu.hall(c)).wish().id()), 2) > 0.97, "town hall level 2");
                    require(TownService.upgrade(level, t, player, hall.anchor) == TownService.Answer.TIER, "a village with the hall of a town");
                    greens(level, c, t);
                    // left to itself the town builds what is left of the first ring
                    c.auto = true;
                    for (int k = 0; k < 60; k++) { CityOrders.update(level, c); TownService.finishAll(level, t); }
                    CityOrders.update(level, c);
                    require(CityOrders.queue(c).isEmpty() && t.level("barracks") >= 1, "barracks " + t.level("barracks") + ", still open: " + CityOrders.queue(c).stream().map(i -> c.plan.lots.get(i).wish().id()).toList());
                    TownService.live(level, t, 2000);
                    io.github.iixtapout.rebuildrome.empire.CityTierService.update(level);
                    require(io.github.iixtapout.rebuildrome.empire.EmpireState.get(level).tierOrder(t.id) >= 1, "no oppidum with " + t.people + " people, " + t.houses.size() + " houses");
                    // saved and read again
                    var copy = TownState.copyForTest(TownState.get(level), level.registryAccess()).of(t.id);
                    require(copy.houses.size() == t.houses.size() && copy.name.equals(t.name) && Math.abs(copy.people - t.people) < 0.01 && copy.owner.equals(t.owner), "not saved");
                    theRest(level, mid, c, t, player);
                    RebuildRome.LOGGER.info("[GameTest] city_town: {} houses, {} people of {}, mood {}, tax {}", t.houses.size(), (int) t.people, TownService.homes(t), TownService.mood(level, t), TownService.tax(level, t));
                } finally {
                    Integrations.colonies().deleteColonyForTest(level, c.colony);
                    io.github.iixtapout.rebuildrome.empire.EmpireState.get(level).forgetColony(c.colony);
                }
            });
        });
    }

    /** Free lots are planted; when somebody builds there, nothing of it is left over, neither in the house nor in the air. */
    private static void greens(ServerLevel level, CityState.City c, TownState.Town t) {
        for (int n = 0; n < 60; n++) LotGreen.tend(level, c);
        require(c.green.size() >= 5, "only " + c.green.size() + " lots planted");
        var pos = new BlockPos.MutableBlockPos();
        java.util.Map<Integer, Integer> crowns = new java.util.TreeMap<>();
        for (int i : List.copyOf(c.green)) {
            var l = c.plan.lots.get(i);
            int plants = 0, leaves = 0;
            for (int z = l.rect().minZ() - 3; z <= l.rect().maxZ() + 3; z++) for (int x = l.rect().minX() - 3; x <= l.rect().maxX() + 3; x++) for (int y = 1; y < 14; y++) {
                var s = level.getBlockState(pos.set(c.x0 + x, l.level() + y, c.z0 + z));
                if (l.rect().contains(x, z) && !s.isAir()) plants++;
                if (l.rect().contains(x, z) && s.is(net.minecraft.tags.BlockTags.LEAVES)) leaves++;
            }
            require(plants > 5, "hardly anything grows on lot " + i + ": " + plants);
            crowns.put(i, leaves);
        }
        RebuildRome.LOGGER.info("[GameTest] city_town: {} lots planted, leaves {}", c.green.size(), crowns);
        // the one with the most leaves, whatever it is for: cleared as for a building, to the last leaf
        int full = crowns.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow().getKey();
        var l = c.plan.lots.get(full);
        LotGreen.clearFor(level, t, new TownState.House("rebuildrome/roma", "test", 0, false, c.ground(full), 0, c.ground(full), new BlockPos(c.x0 + l.rect().maxX(), l.level(), c.z0 + l.rect().maxZ())));
        for (int z = l.rect().minZ(); z <= l.rect().maxZ(); z++) for (int x = l.rect().minX(); x <= l.rect().maxX(); x++) {
            for (int y = 1; y < 20; y++) require(level.getBlockState(pos.set(c.x0 + x, l.level() + y, c.z0 + z)).isAir(), "left over after clearing: " + level.getBlockState(pos) + " at height " + y);
            require(level.getBlockState(pos.set(c.x0 + x, l.level(), c.z0 + z)).blocksMotion(), "a hole in the ground");
        }
        require(!c.green.contains(full) && LotGreen.plant(level, c, full), "cannot be planted again");
    }

    /** What the rest of the mod looks for in a town, in buildings the player has put there himself: market, mint, training ground, palace, storehouse, arena. */
    private static void theRest(ServerLevel level, BlockPos mid, CityState.City c, TownState.Town t, net.minecraft.server.level.ServerPlayer player) {
        var empire = io.github.iixtapout.rebuildrome.empire.EmpireState.get(level);
        int rank = empire.tierOrder(t.id);
        empire.setTierOrder(t.id, 5);
        var goods = IndustryState.get(level).of(t.id).goods;
        goods.put(TownService.COIN, 90000.0);
        List<String> put = new java.util.ArrayList<>();
        for (String path : List.of("entertainment/amphitheatrum", "military/campus", "civic/palatium", "civic/mercatus", "civic/moneta", "industry/horreum")) {
            var bp = io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load("rebuildrome/roma/" + path + ".blueprint").orElseThrow();
            String why = "no room";
            for (int z = -148; z + bp.sizeZ() < 148 && why != null; z += 6) for (int x = -148; x + bp.sizeX() < 148 && why != null; x += 6) {     // wherever there is room
                int wx = mid.getX() + x, wz = mid.getZ() + z;
                player.setPos(wx, mid.getY() + 20, wz);
                why = FreeBuild.place(player, c, t, path, new BlockPos(wx, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx + bp.sizeX() / 2, wz + bp.sizeZ() / 2) - 1, wz), 0);
            }
            require(why == null, path + " (" + bp.sizeX() + "x" + bp.sizeZ() + "): " + why);
            put.add(path);
        }
        TownService.finishAll(level, t);
        io.github.iixtapout.rebuildrome.monument.MonumentService.update(level);
        var stands = io.github.iixtapout.rebuildrome.monument.MonumentState.get(level).built(t.id).stream().map(m -> m.path()).toList();
        for (String path : put) require(stands.stream().anyMatch(m -> m.contains(path)), path + " counts for nothing: " + stands);
        require(io.github.iixtapout.rebuildrome.military.training.TrainingService.campus(level, t.id).isPresent(), "no training ground");
        var stall = io.github.iixtapout.rebuildrome.trade.market.CityMarket.site(level, t.id).orElseThrow(() -> new IllegalStateException("no market"));
        require(io.github.iixtapout.rebuildrome.trade.market.CityMarket.merchant(level, t.id, stall).isPresent(), "nobody trades at the market");
        require(io.github.iixtapout.rebuildrome.arena.ArenaService.arena(level, t.id).isPresent(), "no arena");
        require(Integrations.colonies().countInStorage(level, t.id, io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get()) > 0, "the purse is empty");
        double wood = goods.getOrDefault("minecraft:oak_log", 0.0);
        require(Integrations.colonies().putInStorage(level, t.id, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG, 64)) == 64 && goods.get("minecraft:oak_log") == wood + 64, "the storehouse takes nothing in");
        RebuildRome.LOGGER.info("[GameTest] city_town: {} stand and are known, bonuses {}", stands.size(), io.github.iixtapout.rebuildrome.monument.MonumentService.bonuses(level, t.id));
        empire.setTierOrder(t.id, rank);
    }

    /** The road to the neighbours begins at a gate, and one can walk there from the forum. */
    @GameTest(template = "empty_small", timeoutTicks = 24000, batch = "city_roads")
    public static void city_roads_lead_through_the_gates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = middle(helper, 21000);
        int east = 130;                                                  // the land goes on towards the neighbours
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rr_road".getBytes()), "Viator"));
        CityState.City[] city = new CityState.City[1];
        SettlementState[] village = new SettlementState[1];
        boolean[] failed = new boolean[1];
        land(helper, mid, (x, z) -> 1 + 9 * Math.exp(-(x * x + z * z) / 9000.0), -99, east, () -> {
            village[0] = DiplomacyGameTests.settlement(level, "greek", "Portopolis" + System.nanoTime() % 10000, mid.offset(290, 1, 30), 1);
            CityService.propose(level, mid.above(11), RADIUS, 0, -1, (d, c) -> {
                city[0] = c;
                failed[0] = c == null;
                if (c == null) return;
                CityMenu.accept(player, c);
                CityService.carryOut(level, c, 5, true);
            });
        });
        helper.succeedWhen(() -> {
            if (failed[0]) throw new IllegalStateException("no plan");
            helper.assertTrue(city[0] != null && city[0].walled && !city[0].working, "city still under construction");
            CityState.City c = city[0];
            finish(level, mid, "city_roads", east, c, () -> {
                try {
                    String key = RoadState.colonyNode(c.colony);
                    RoadState.Road r = RoadService.planNow(level, RoadService.node(level, key).orElseThrow(), RoadService.node(level, RoadState.settlementNode(village[0].id())).orElseThrow(), false)
                            .orElseThrow(() -> new IllegalStateException("no road planned"));
                    for (int n = 0; n < 50 && !r.complete(); n++) RoadService.build(level, 100000);
                    require(r.complete(), "road not laid again");
                    boolean atEnd = r.b.equals(key);
                    int first = atEnd ? r.points() - 1 : 0;
                    require(CityWalls.exits(level, c.colony).stream().anyMatch(e -> Math.abs(e[0] - r.px[first]) <= 1 && Math.abs(e[1] - r.pz[first]) <= 1), "the road does not begin at a gate");
                    check(level, c, "city_roads", false);                // the wall included
                    double[] feet = walk(level, c);
                    int gx = r.px[first] - c.x0, gz = r.pz[first] - c.z0;
                    double at = feet[gz * c.plan.w + gx];
                    require(!Double.isNaN(at), "the end of the main street cannot be reached");
                    for (int n = 0; n < r.points(); n++) {
                        int k = atEnd ? r.points() - 1 - n : n;
                        require(!CityWalls.within(c, r.px[k], r.pz[k], 3), "the road runs through the wall at " + r.px[k] + " " + r.pz[k]);
                        double g = FormationService.ground(level, r.px[k] + 0.5, r.pz[k] + 0.5, at);
                        require(!Double.isNaN(g) && Math.abs(g - at) <= 1.08, "no way on along the road at " + r.px[k] + " " + r.pz[k] + ": " + at + " -> " + g);
                        at = g;
                    }
                    RebuildRome.LOGGER.info("[GameTest] city_roads: walked from the forum through the gate and {} blocks to the neighbours", r.points());
                    RoadState.get(level).roads().remove(r);
                } finally {
                    colonies.deleteColonyForTest(level, c.colony);
                }
            });
        });
    }

    /** A giant mushroom goes as a whole, a tree goes with its leaves, a palisade of stripped trunks stays. */
    @GameTest(template = "empty_small", timeoutTicks = 100)
    public static void felling_takes_mushrooms_and_trees_but_no_palisades(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(1, 1, 1));
        for (int y = 0; y < 4; y++) level.setBlock(o.above(y), Blocks.MUSHROOM_STEM.defaultBlockState(), 2);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setBlock(o.offset(x, 4, z), Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), 2);
        int n = TreeFeller.fell(level, o, l -> false);
        helper.assertTrue(n == 13, "the mushroom has 13 blocks, felled: " + n);
        for (int x = 0; x < 6; x++) for (int y = 0; y < 3; y++) level.setBlock(o.offset(x, y, 3), (x % 2 == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_LOG).defaultBlockState(), 2);
        helper.assertTrue(TreeFeller.fell(level, o.offset(1, 0, 3), l -> false) == 0 && level.getBlockState(o.offset(1, 2, 3)).is(Blocks.SPRUCE_LOG), "the palisade has been felled like a tree");
        for (int x = 0; x < 6; x++) for (int y = 0; y < 3; y++) level.setBlock(o.offset(x, y, 3), Blocks.AIR.defaultBlockState(), 2);
        for (int y = 0; y < 5; y++) level.setBlock(o.above(y), Blocks.OAK_LOG.defaultBlockState(), 2);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) level.setBlock(o.offset(x, 4, z), Blocks.OAK_LEAVES.defaultBlockState(), 2);
        TreeFeller.fell(level, o, l -> false);
        helper.assertTrue(level.getBlockState(o.offset(1, 4, 1)).isAir() && level.getBlockState(o.above(2)).isAir(), "something of the tree is left");
        helper.succeed();
    }

    static BlockPos middle(GameTestHelper helper, int away) { return new BlockPos(away, helper.absolutePos(BlockPos.ZERO).getY(), away); }

    /** Shapes the land around {@code mid}, some rows per tick, and then goes on. {@code east}: so many more blocks stay loaded there. */
    static void land(GameTestHelper helper, BlockPos mid, DoubleBinaryOperator height, int sea, int east, Runnable then) { land(helper, mid, HALF, height, sea, east, then); }

    static void land(GameTestHelper helper, BlockPos mid, int half, DoubleBinaryOperator height, int sea, int east, Runnable then) {
        ServerLevel level = helper.getLevel();
        int x0 = mid.getX() - half, z0 = mid.getZ() - half, size = 2 * half + 1;
        force(level, mid, half, east, true);
        int[] row = {0};
        helper.onEachTick(() -> {
            if (row[0] > size) return;
            if (row[0] == size) {                                        // one tick later, when all blocks have settled
                row[0]++;
                then.run();
                return;
            }
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int n = 0; n < 6 && row[0] < size; n++, row[0]++)
                for (int x = 0; x < size; x++) {
                    int h = (int) Math.round(height.applyAsDouble(x - half, row[0] - half)), top = mid.getY() + h;
                    for (int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x0 + x, z0 + row[0]); y > top; y--)    // the world is kept between runs
                        level.setBlock(p.set(x0 + x, y, z0 + row[0]), Blocks.AIR.defaultBlockState(), 2 | 16);
                    for (int y = Math.max(mid.getY() - 40, top - 14); y <= top; y++)
                        level.setBlock(p.set(x0 + x, y, z0 + row[0]), (y == top ? h < sea ? Blocks.GRAVEL : Blocks.GRASS_BLOCK : y >= top - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
                    for (int y = top + 1; y <= mid.getY() + sea; y++) level.setBlock(p.set(x0 + x, y, z0 + row[0]), Blocks.WATER.defaultBlockState(), 2);
                    if ((x * 7 + row[0] * 13) % 211 == 0 && h >= sea)    // a tree now and then
                        for (int y = 1; y <= 5; y++) level.setBlock(p.set(x0 + x, top + y, z0 + row[0]), Blocks.OAK_LOG.defaultBlockState(), 2);
                }
        });
    }

    static void force(ServerLevel level, BlockPos mid, int east, boolean on) { force(level, mid, HALF, east, on); }

    static void force(ServerLevel level, BlockPos mid, int half, int east, boolean on) {
        for (int cz = (mid.getZ() - half) >> 4; cz <= (mid.getZ() + half + 1) >> 4; cz++)
            for (int cx = (mid.getX() - half) >> 4; cx <= (mid.getX() + half + 1 + east) >> 4; cx++) level.setChunkForced(cx, cz, on);
    }

    /** Runs the checks, keeps a scene of what stands there and lets the land go. */
    private static void finish(ServerLevel level, BlockPos mid, String name, int east, CityState.City c, Runnable checks) {
        try {
            checks.run();
        } catch (IllegalStateException e) {
            RebuildRome.LOGGER.error("[GameTest] {}: {}", name, e.getMessage());
            throw e;
        } finally {
            int r = HALF - 20;
            SceneExporter.export(level, mid.offset(-r, -2, -r), mid.offset(r + east, 75, r), name);
            CityState.get(level).remove(c);
            force(level, mid, east, false);
        }
    }

    static void require(boolean ok, String message) { if (!ok) throw new IllegalStateException(message); }

    /** On foot from the crossing through all streets, at most a step up or down at a time: height of the feet per column. */
    static double[] walk(ServerLevel level, CityState.City c) {
        CityPlan p = c.plan;
        double[] feet = new double[p.w * p.d];
        java.util.Arrays.fill(feet, Double.NaN);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        int start = p.cz * p.w + p.cx;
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
        return feet;
    }

    /** @param empty no buildings stand yet: the sites can be looked at */
    static void check(ServerLevel level, CityState.City c, String name, boolean empty) {
        CityPlan p = c.plan;
        double[] feet = walk(level, c);
        int streets = 0, reached = 0;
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
        // a building must not reach over the edge of its lot onto a street
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        Map<String, Integer> over = new HashMap<>();
        for (int i = 0; i < p.w * p.d; i++) {
            if (p.streetKind[i] < 0) continue;
            BlockState s = level.getBlockState(q.set(c.x0 + i % p.w, p.level[i] + 1, c.z0 + i / p.w));
            if (s.isAir() || !s.blocksMotion() || s.is(BlockTags.WALLS) || s.is(BlockTags.LOGS)) continue;
            int x = i % p.w, z = i / p.w;
            for (Lot l : p.lots) if (l.rect().expand(4).contains(x, z)) over.merge(l.wish().id() + " turned " + l.turns() + " at " + (x - l.rect().minX()) + "," + (z - l.rect().minZ()) + " of " + l.rect().sizeX() + "x" + l.rect().sizeZ() + ": " + s, 1, Integer::sum);
        }
        RebuildRome.LOGGER.info("[GameTest] {}: blocks on streets beside buildings: {}", name, over);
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
        require(reached > streets * 0.95, "only " + reached + " of " + streets + " street columns can be reached");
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
        if (!empty) return;
        // sites are level, nothing hangs in the air, no half trees
        int squares = 0;
        for (int n = 0; n < p.lots.size(); n++) {
            Lot l = p.lots.get(n);
            var r = l.rect();
            if (l.wish().id().startsWith("roma:horti/")) {               // fountains and gardens are there already
                require(c.lot(n) == CityState.Lot.BUILT, l.wish().id() + " has not been laid out");
                squares++;
                continue;
            }
            for (int z = r.minZ(); z <= r.maxZ(); z += 3)
                for (int x = r.minX(); x <= r.maxX(); x += 3) {
                    require(level.getBlockState(at.set(c.x0 + x, l.level(), c.z0 + z)).blocksMotion(), l.wish().id() + ": hole in the site at " + at.toShortString());
                    require(level.getBlockState(at.set(c.x0 + x, l.level() - 1, c.z0 + z)).blocksMotion(), l.wish().id() + ": site hangs in the air at " + at.toShortString());
                    BlockState above = level.getBlockState(at.set(c.x0 + x, l.level() + 1, c.z0 + z));
                    require(!above.blocksMotion(), l.wish().id() + ": " + above + " on the site at " + at.toShortString());
                }
        }
        RebuildRome.LOGGER.info("[GameTest] {}: {} squares and gardens", name, squares);
        require(squares >= (name.equals("city_river") ? 2 : 5), "only " + squares + " squares and gardens");
        int logs = 0;
        for (int i = 0; i < p.w * p.d; i++) {
            int column = i;
            if (p.use[i] == CityPlan.NATURAL || p.lots.stream().anyMatch(l -> l.wish().id().startsWith("roma:horti/") && l.rect().contains(column % p.w, column / p.w))) continue;
            for (int y = 1; y < 12; y++) if (level.getBlockState(at.set(c.x0 + i % p.w, p.level[i] + y, c.z0 + i / p.w)).is(BlockTags.LOGS)) logs++;
        }
        require(logs == 0, logs + " logs left on streets and sites");
    }
}
