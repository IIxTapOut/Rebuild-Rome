package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.trade.MarketRules;
import io.github.iixtapout.rebuildrome.trade.SettlementMarket;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Limits of the economy: stock of the merchants, replacement of fallen soldiers. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EconomyGameTests {

    /** What was traded today stays traded, whatever the prices do; tomorrow the merchant has new stock. */
    @GameTest(template = "empty")
    public static void merchant_has_a_daily_stock(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementState s = DiplomacyGameTests.settlement(level, "greek", "Emporion" + System.nanoTime() % 1000, h.absolutePos(new BlockPos(2, 1, 2)), 2);
        var greek = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "greek")).orElseThrow();
        var t = SettlementMarket.spawnTrader(level, s, h.absolutePos(new BlockPos(2, 1, 2))).orElseThrow();
        SettlementMarket.restock(t, SettlementMarket.offers(greek, 1, 2), 7);
        var first = t.getOffers().get(0);
        for (int i = 0; i < MarketRules.dealsPerDay(2); i++) {
            h.assertTrue(!first.isOutOfStock(), "sold out after " + i);
            first.increaseUses();
        }
        h.assertTrue(first.isOutOfStock(), "endless stock");
        SettlementMarket.restock(t, SettlementMarket.offers(greek, 0.75, 2), 7);
        h.assertTrue(t.getOffers().get(0).isOutOfStock() && !t.getOffers().get(1).isOutOfStock(), "stock refilled by reopening the shop");
        SettlementMarket.restock(t, SettlementMarket.offers(greek, 1, 2), 8);
        h.assertTrue(!t.getOffers().get(0).isOutOfStock(), "no new stock on the next day");
        t.discard();
        SettlementManager.get(level).all().remove(s);
        h.succeed();
    }

    /** A quarter of the garrison comes back per day. */
    @GameTest(template = "empty", timeoutTicks = 3000, batch = "economy_muster")
    public static void fallen_garrison_is_replaced_day_by_day(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
        force(level, at, true);
        SettlementState s = DiplomacyGameTests.settlement(level, "gallic", "Avaricon" + System.nanoTime() % 1000, at, 3);
        int size = 148;
        boolean[] streets = new boolean[size * size];
        for (int i = 20; i < size - 20; i++) for (int w = -1; w <= 1; w++) {
            streets[(74 + w) * size + i] = true;
            streets[i * size + 74 + w] = true;
        }
        s.setRoads(size, size, streets);
        int full = Garrison.footSoldiers(3) + Garrison.riders(3);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(SettlementGrowthService.entitiesLoaded(level, at), "area not loaded")).thenExecute(() -> {
            long now = level.getGameTime();
            h.assertTrue(SettlementGrowthService.muster(level, s, now) == 0, "new men without a roll call");
            int first = SettlementGrowthService.muster(level, s, now + 24000);
            h.assertTrue(first == Math.ceil(full * 0.25), "first day: " + first + " of " + full);
            h.assertTrue(SettlementGrowthService.muster(level, s, now + 24600) == 0, "a second roll call on the same day");
        }).thenIdle(20).thenExecute(() -> {
            long now = level.getGameTime();
            SettlementGrowthService.muster(level, s, now + 6 * 24000);
        }).thenIdle(20).thenExecute(() -> {
            int[] g = Garrison.count(level, at, s.id());
            RebuildRome.LOGGER.info("[GameTest] garrison after some days: {} foot, {} riders of {}", g[0], g[1], full);
            h.assertTrue(g[0] + g[1] == full, "garrison not complete: " + g[0] + "+" + g[1] + " of " + full);
            level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(110, 64, 110), m -> m.getTeam() != null || m.getPersistentData().contains(io.github.iixtapout.rebuildrome.military.cavalry.RiderService.HORSE_KEY)).forEach(Mob::discard);
            SettlementManager.get(level).all().remove(s);
            force(level, at, false);
        }).thenSucceed();
    }

    private static void force(ServerLevel level, BlockPos c, boolean on) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) level.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, on);
    }
}
