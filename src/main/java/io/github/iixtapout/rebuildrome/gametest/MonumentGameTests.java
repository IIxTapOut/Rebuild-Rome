package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.monument.Bonus;
import io.github.iixtapout.rebuildrome.monument.HouseService;
import io.github.iixtapout.rebuildrome.monument.HouseState;
import io.github.iixtapout.rebuildrome.monument.MonumentRegistry;
import io.github.iixtapout.rebuildrome.monument.MonumentService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** M10: a finished Roma prestige building is recognised and its bonus reaches the recruitment board. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MonumentGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void monument_gives_bonus_and_is_lost_when_destroyed(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        helper.assertTrue(!MonumentRegistry.INSTANCE.all().isEmpty(), "no monument definitions loaded");
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Monumentalis");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        MonumentState.get(level).forgetColony(id);
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(-6, 0, 0), "townhall", 1, player), "town hall");
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(6, 0, 0), "barracks", 1, player), "barracks");
            CityTierService.update(level);
            BlockPos board = center.offset(0, 0, -4);
            level.setBlockAndUpdate(board, RRRegistries.RECRUITMENT_BOARD.get().defaultBlockState());
            int limitBefore = RecruitmentService.offer(player, board).orElseThrow().getInt("armyLimit");

            // an order that was cancelled: nothing stands there → no bonus
            BlockPos site = center.offset(8, 0, 8);
            var empty = new MonumentState.Site("military/turris_limitis", site);
            helper.assertTrue(!MonumentService.finish(level, id, "Roma Monumentalis", empty), "empty site counted as built");

            // the builder finished the watchtower (placed by our placer, rotated like a builder might)
            var bp = BlueprintLocator.load("rebuildrome/roma/military/turris_limitis.blueprint").orElseThrow();
            BlueprintPlacer.place(level, bp, site, Rotation.CLOCKWISE_90);
            double done = MonumentService.measure(level, empty);
            RebuildRome.LOGGER.info("[GameTest] watchtower completeness {}", done);
            helper.assertTrue(MonumentService.finish(level, id, "Roma Monumentalis", empty), "built watchtower not recognised: " + done);
            helper.assertTrue(MonumentService.bonus(level, id, Bonus.ARMY_LIMIT) == 1, "army bonus " + MonumentService.bonuses(level, id));
            helper.assertTrue(MonumentService.bonus(level, id, Bonus.PRESTIGE) == 1, "prestige " + MonumentService.bonuses(level, id));
            int limitAfter = RecruitmentService.offer(player, board).orElseThrow().getInt("armyLimit");
            helper.assertTrue(limitAfter == limitBefore + 1, "army limit " + limitBefore + " -> " + limitAfter);

            // destroyed: the daily check removes it
            int r = Math.max(bp.sizeX(), bp.sizeZ());
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    for (int y = -3; y < bp.sizeY(); y++)
                        level.setBlock(site.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            helper.assertTrue(MonumentService.measure(level, empty) < 0.5, "destroyed tower still measured as standing");
            helper.succeed();
        } finally {
            MonumentState.get(level).forgetColony(id);
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
        }
    }

    /** The mint turns gold from the warehouse into denarii and leaves the reserve. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void the_mint_strikes_denarii(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Moneta");
        helper.assertTrue(id >= 0, "colony not created");
        var st = MonumentState.get(level);
        st.forgetColony(id);
        EmpireState.get(level).forgetColony(id);
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(8, 0, 0), "warehouse", 1, player), "no warehouse");
            var gold = net.minecraft.world.item.Items.GOLD_INGOT;
            var coin = io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get();
            colonies.putInStorage(level, id, new net.minecraft.world.item.ItemStack(gold, 20));
            helper.assertTrue(io.github.iixtapout.rebuildrome.trade.MintService.strike(level, id) == 0, "coins without a mint");
            st.addBuilt(id, new MonumentState.Site("civic/moneta", center.offset(0, 0, 12)));
            EmpireState.get(level).setTierOrder(id, 1);
            int struck = io.github.iixtapout.rebuildrome.trade.MintService.strike(level, id);
            helper.assertTrue(struck == 48 && colonies.countInStorage(level, id, coin) == 48 && colonies.countInStorage(level, id, gold) == 14,
                    "struck " + struck + ", coins " + colonies.countInStorage(level, id, coin) + ", gold " + colonies.countInStorage(level, id, gold));
            io.github.iixtapout.rebuildrome.trade.MintService.strike(level, id);
            io.github.iixtapout.rebuildrome.trade.MintService.strike(level, id);
            helper.assertTrue(colonies.countInStorage(level, id, gold) == 8, "the reserve was struck: " + colonies.countInStorage(level, id, gold));
            helper.succeed();
        } finally {
            st.forgetColony(id);
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
        }
    }

    /** Town houses grow with the city: recognised in any orientation, ordered from the builders once the tier allows it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void houses_grow_with_the_city(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Domestica");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        HouseState.get(level).forgetColony(id);
        try {
            EmpireState.get(level).setTierOrder(id, 0);
            // the builders have finished a domus of level 1, turned by 90 degrees
            var bp = BlueprintLocator.load("rebuildrome/roma/civil/domus1.blueprint").orElseThrow();
            int[] a = bp.anchor();
            BlockPos origin = helper.absolutePos(new BlockPos(6, 1, 12)), door = origin.offset(bp.sizeZ() - 1 - a[2], a[1], a[0]);
            var entry = new HouseState.Entry(door, "civil/domus", 0, 1, "Roma", 1);
            HouseState.get(level).put(id, entry);
            HouseService.update(level);
            helper.assertTrue(HouseState.get(level).of(id).isEmpty(), "a cancelled order became a house");
            HouseState.get(level).put(id, entry);
            BlueprintPlacer.place(level, bp, origin, Rotation.CLOCKWISE_90);
            HouseService.update(level);
            var house = HouseState.get(level).at(id, door);
            helper.assertTrue(house != null && house.level() == 1 && house.ordered() == 0, "domus not recognised: " + house);

            helper.assertTrue(HouseService.upgrade(level, id) == 0, "a village may not build level 2");
            EmpireState.get(level).setTierOrder(id, 2);
            helper.assertTrue(HouseService.upgrade(level, id) == 1, "no upgrade in a municipium");
            var orders = colonies.structureOrders(level, id);
            helper.assertTrue(orders.size() == 1 && orders.get(0).path().contains("domus3") && orders.get(0).pos().equals(door) && orders.get(0).orientation() == 1,
                    "wrong order: " + orders);
            HouseService.update(level);
            house = HouseState.get(level).at(id, door);
            helper.assertTrue(house.level() == 1 && house.ordered() == 3, "order not followed: " + house);
            helper.assertTrue(HouseService.upgrade(level, id) == 0, "ordered twice");
            // the old house does not pass for the new one, the new one does
            helper.assertTrue(HouseService.share(level, house, 3, 1) < 0.5, "level 1 taken for level 3: " + HouseService.share(level, house, 3, 1));
            BlueprintPlacer.place(level, BlueprintLocator.load("rebuildrome/roma/civil/domus3.blueprint").orElseThrow(), origin, Rotation.CLOCKWISE_90);
            double done = HouseService.share(level, house, 3, 1);
            RebuildRome.LOGGER.info("[GameTest] domus 3 on the place of domus 1: {}", done);
            helper.assertTrue(done > 0.85, "level 3 not recognised: " + done);
            helper.succeed();
        } finally {
            HouseState.get(level).forgetColony(id);
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
        }
    }

    /** Offices: the colony's tier gives the owner a title in front of the name. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void office_title_in_front_of_name(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Roma Officiorum");
        helper.assertTrue(id >= 0, "colony not created");
        EmpireState.get(level).forgetColony(id);
        try {
            CityTierService.update(level);
            var office = io.github.iixtapout.rebuildrome.empire.OfficeService.officeTier(player);
            helper.assertTrue(office.isPresent() && office.get().officeKey().equals("rebuildrome.office.magister_vici"),
                    "office " + office.map(o -> o.officeKey()).orElse("none"));
            player.refreshDisplayName();
            String name = player.getDisplayName().getString();
            RebuildRome.LOGGER.info("[GameTest] display name: {}", name);
            helper.assertTrue(name.contains("Magister") || name.contains("magister_vici"), "no title in name: " + name);
            helper.succeed();
        } finally {
            EmpireState.get(level).forgetColony(id);
            colonies.deleteColonyForTest(level, id);
            player.refreshDisplayName();
        }
    }
}
