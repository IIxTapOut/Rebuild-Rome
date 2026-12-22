package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.industry.Industry;
import io.github.iixtapout.rebuildrome.industry.IndustryRules;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Resource buildings and the state storehouse in a real colony. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IndustryGameTests {
    private IndustryGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void every_industry_has_its_blueprint_and_known_goods(GameTestHelper helper) {
        var all = Industry.Registry.INSTANCE.all();
        helper.assertTrue(all.size() == 6, "industries: " + all.size());
        for (Industry i : all) {
            helper.assertTrue(IndustryGameTests.class.getResource("/blueprints/rebuildrome/roma/" + i.blueprint() + ".blueprint") != null, "no blueprint " + i.blueprint());
            helper.assertTrue(i.products().size() <= 5, i.id() + " has more goods than fit into the menu");
            for (String id : i.products().keySet())
                helper.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id)), i.id() + " brings unknown " + id);
        }
        helper.assertTrue(IndustryGameTests.class.getResource("/blueprints/rebuildrome/roma/" + IndustryService.STOREHOUSE + ".blueprint") != null, "no storehouse blueprint");
        helper.succeed();
    }

    /** One day of quarry: the goods lie in the store, the warehouse is filled by itself, the player takes some out, a horreum makes room. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void the_quarry_fills_store_and_warehouse(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Lapicidina");
        helper.assertTrue(id >= 0, "colony not created");
        var monuments = MonumentState.get(level);
        var state = IndustryState.get(level);
        monuments.forgetColony(id);
        EmpireState.get(level).forgetColony(id);
        state.forget(id);
        player.getInventory().clearContent();
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(8, 0, 0), "warehouse", 1, player), "no warehouse");
            var c = colonies.colonies(level).stream().filter(x -> x.id() == id).findFirst().orElseThrow();
            String bricks = "minecraft:stone_bricks";
            var store = state.of(id);
            store.until = level.getDayTime() - IndustryRules.DAY;
            IndustryService.produce(level, id);
            helper.assertTrue(store.goods.isEmpty(), "goods without a quarry");
            monuments.addBuilt(id, new MonumentState.Site("industry/lapicidina", center.offset(0, 0, 12)));
            store.until = level.getDayTime() - IndustryRules.DAY;
            IndustryService.produce(level, id);
            helper.assertTrue(Math.abs(store.goods.getOrDefault(bricks, 0.0) - 768) < 1, "a day brought " + store.goods);

            int keep = IndustryRules.keep(1);
            helper.assertTrue(IndustryService.refill(level, c) > 0, "nothing was brought to the warehouse");
            int inside = colonies.countInStorage(level, id, Items.STONE_BRICKS);
            helper.assertTrue(inside == keep, "stone bricks in the warehouse: " + inside);
            helper.assertTrue(Math.abs(store.goods.get(bricks) - (768 - keep)) < 1, "left in the store: " + store.goods.get(bricks));
            helper.assertTrue(IndustryService.refill(level, c) == 0, "the full warehouse was filled again");

            int taken = IndustryService.take(player, id, bricks, 320);
            helper.assertTrue(taken == 320 && player.getInventory().countItem(Items.STONE_BRICKS) == 320, "taken " + taken);
            helper.assertTrue(IndustryService.take(player, id, "minecraft:diamond", 64) == 0, "diamonds from nowhere");

            for (int d = 0; d < 10; d++) { store.until = level.getDayTime() - IndustryRules.DAY; IndustryService.produce(level, id); }
            helper.assertTrue(store.goods.get(bricks) == IndustryRules.AT_THE_SITES, "without a storehouse: " + store.goods.get(bricks));
            monuments.addBuilt(id, new MonumentState.Site(IndustryService.STOREHOUSE, center.offset(0, 0, -14)));
            for (int d = 0; d < 10; d++) { store.until = level.getDayTime() - IndustryRules.DAY; IndustryService.produce(level, id); }
            helper.assertTrue(store.goods.get(bricks) > 9000, "with a storehouse: " + store.goods.get(bricks));
            var menu = IndustryService.menu(level, c);
            helper.assertTrue(menu.getInt("capacity") == IndustryRules.STOREHOUSE && menu.getList("works", 10).size() == 6, "menu: " + menu);
            helper.succeed();
        } finally {
            player.getInventory().clearContent();
            monuments.forgetColony(id);
            EmpireState.get(level).forgetColony(id);
            state.forget(id);
            colonies.deleteColonyForTest(level, id);
        }
    }

    /** The market: only for members and with a market square; pays from pocket and warehouse, delivers to the store or the pocket. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void the_market_sells_for_denarii(GameTestHelper helper) {
        var level = helper.getLevel();
        var colonies = Integrations.colonies();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos center = helper.absolutePos(new BlockPos(22, 1, 22));
        int id = colonies.createColonyForTest(level, center, player, "Mercatus");
        helper.assertTrue(id >= 0, "colony not created");
        var monuments = MonumentState.get(level);
        var state = IndustryState.get(level);
        var coin = io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get();
        monuments.forgetColony(id);
        EmpireState.get(level).forgetColony(id);
        state.forget(id);
        player.getInventory().clearContent();
        try {
            helper.assertTrue(colonies.addBuildingForTest(level, center.offset(8, 0, 0), "warehouse", 1, player), "no warehouse");
            var groups = io.github.iixtapout.rebuildrome.trade.market.MarketGroup.Registry.INSTANCE.all();
            helper.assertTrue(groups.size() == 5, "counters: " + groups.size());
            for (var g : groups) {
                helper.assertTrue(g.lots().size() <= 18, g.id() + " does not fit into the menu");
                for (var l : g.lots()) helper.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(l.item())), g.id() + " sells unknown " + l.item());
            }
            player.getInventory().add(new net.minecraft.world.item.ItemStack(coin, 5));
            colonies.putInStorage(level, id, new net.minecraft.world.item.ItemStack(coin, 30));
            var stone = groups.getFirst();
            int bricks = 0;
            while (!stone.lots().get(bricks).item().equals("minecraft:stone_bricks")) bricks++;
            helper.assertTrue(io.github.iixtapout.rebuildrome.trade.market.CityMarket.buy(player, id, stone.id(), bricks, 8, false) == 0, "bought without a market");
            BlockPos site = center.offset(0, 0, 12);
            monuments.addBuilt(id, new MonumentState.Site("civic/mercatus", site));
            int n = io.github.iixtapout.rebuildrome.trade.market.CityMarket.buy(player, id, stone.id(), bricks, 8, false);
            helper.assertTrue(n == 512 && state.of(id).goods.get("minecraft:stone_bricks") == 512, "bought " + n + ", store " + state.of(id).goods);
            helper.assertTrue(player.getInventory().countItem(coin) == 0 && colonies.countInStorage(level, id, coin) == 27, "paid: pocket " + player.getInventory().countItem(coin)
                    + ", warehouse " + colonies.countInStorage(level, id, coin));
            n = io.github.iixtapout.rebuildrome.trade.market.CityMarket.buy(player, id, stone.id(), bricks, 2, true);
            helper.assertTrue(n == 128 && player.getInventory().countItem(Items.STONE_BRICKS) == 128, "into the pocket: " + n);
            var metal = groups.stream().filter(g -> g.id().equals("metal")).findFirst().orElseThrow();
            for (int i = 0; i < metal.lots().size(); i++) if (metal.lots().get(i).tier() > 0)
                helper.assertTrue(io.github.iixtapout.rebuildrome.trade.market.CityMarket.buy(player, id, "metal", i, 1, true) == 0, "sold too early: " + metal.lots().get(i));
            // the merchant comes to his lectern and stays the only one
            level.setBlock(site.offset(2, 0, 0), net.minecraft.world.level.block.Blocks.LECTERN.defaultBlockState(), 3);
            var m = io.github.iixtapout.rebuildrome.trade.market.CityMarket.merchant(level, id, site);
            helper.assertTrue(m.isPresent() && m.get().distanceToSqr(site.getCenter().add(2, 0, 0)) < 4, "no merchant at the lectern");
            helper.assertTrue(io.github.iixtapout.rebuildrome.trade.market.CityMarket.merchant(level, id, site).orElseThrow() == m.get(), "a second merchant");
            m.get().discard();
            helper.succeed();
        } finally {
            player.getInventory().clearContent();
            monuments.forgetColony(id);
            EmpireState.get(level).forgetColony(id);
            state.forget(id);
            colonies.deleteColonyForTest(level, id);
        }
    }
}
