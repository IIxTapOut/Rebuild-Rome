package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.trade.TradeRules;
import io.github.iixtapout.rebuildrome.rome.trade.TradeService;
import io.github.iixtapout.rebuildrome.rome.trade.TradeState;
import io.github.iixtapout.rebuildrome.rome.trade.Ware;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanService;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

/** The trading house in Rome: selling, buying, a train from one's own city and back, robbers, customers, and nothing gets lost in between. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradeGameTests {
    private TradeGameTests() {}

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "trade")
    public static void the_trading_house_buys_sells_and_sends(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("mercator".getBytes()), "Mercator"));
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
        p.getInventory().clearContent();
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid);
        int colony = -1;
        BanditState.Camp camp = null;
        try {
            helper.assertTrue(TradeService.on(level), "the trading house is closed");
            helper.assertTrue(TradeService.act(p, new String[]{"trade"}), "nobody opens");
            var h = TradeService.house(p);
            var st = TradeState.get(level);
            Ware iron = Ware.Registry.INSTANCE.of("iron"), wheat = Ware.Registry.INSTANCE.of("wheat");
            helper.assertTrue(Ware.Registry.INSTANCE.all().size() >= 12 && st.quote("iron").past.size() == TradeRules.DAYS, "no books");
            // ---- selling out of the pocket: paid at once, and the price falls
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 3 * iron.pack() + 5));
            double glut = st.quote("iron").glut;
            int got = TradeService.sell(p, iron, 99, true);
            helper.assertTrue(got > 0 && coins(p) == got && p.getInventory().countItem(Items.IRON_INGOT) == 5 && st.quote("iron").glut > glut, "sold for " + got + ", has " + coins(p) + " and " + p.getInventory().countItem(Items.IRON_INGOT));
            helper.assertTrue(TradeService.sell(p, wheat, 1, true) == 0 && TradeService.sell(p, wheat, 1, false) == 0, "sold what he has not");
            // ---- buying, more rooms, taking along
            p.getInventory().clearContent();
            for (int k = 0; k < 8; k++) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
            int all = coins(p), n = TradeService.buy(p, wheat, 99);
            helper.assertTrue(n == TradeRules.ROOM[0] && h.stock("wheat") == n && coins(p) < all, "bought " + n);
            TradeService.act(p, new String[]{"trade", "room"});
            helper.assertTrue(h.rooms == 1 && h.free() == TradeRules.ROOM[1] - n, "no room rented");
            TradeService.act(p, new String[]{"trade", "take", "wheat", "2"});
            helper.assertTrue(p.getInventory().countItem(Items.WHEAT) == 2 * wheat.pack() && h.stock("wheat") == n - 2, "not taken along");
            TradeService.act(p, new String[]{"trade", "stow", "wheat", "99"});
            helper.assertTrue(p.getInventory().countItem(Items.WHEAT) == 0 && h.stock("wheat") == n, "not put back");
            // ---- a train to his city
            BlockPos hall = mid.offset(1000, 3, 0);
            colony = Integrations.colonies().createColonyForTest(level, hall, p, "Roma Mercatoria");
            helper.assertTrue(colony >= 0, "no colony");
            IndustryState.get(level).of(colony).goods.clear();
            var c = TradeService.send(p, colony, false, 0, Map.of("wheat", 4)).orElse(null);
            helper.assertTrue(c != null && h.stock("wheat") == n - 4 && !c.toRome, "no train");
            CaravanState copy = roundTrip(level);
            var same = copy.caravans().stream().filter(x -> x.id.equals(c.id)).findFirst().orElseThrow();
            helper.assertTrue(p.getUUID().equals(same.owner) && same.cargo.equals(c.cargo) && !same.toRome, "the train is forgotten when the game is saved");
            CaravanService.arrive(level, c, rome);
            double there = IndustryState.get(level).of(colony).goods.getOrDefault("minecraft:wheat", 0.0) + Integrations.colonies().countInStorage(level, colony, Items.WHEAT);
            helper.assertTrue(there == 4 * wheat.pack(), "in the city: " + there);
            // ---- and one back, more than there is room for: the clerk sells the rest
            IndustryState.get(level).of(colony).goods.put("minecraft:iron_ingot", 20.0 * iron.pack());
            int free = h.free();
            var back = TradeService.send(p, colony, true, 2, Map.of("iron", 24)).orElse(null);
            helper.assertTrue(back != null && back.cargo.get("iron") == 20 && back.guards == 2, "no train to Rome");
            CaravanService.arrive(level, back, rome);
            helper.assertTrue(h.stock("iron") == Math.min(20, free) && (free >= 20 || h.till > 0), "in Rome: " + h.stock("iron") + " of 20, room for " + free + ", till " + h.till);
            int purse = coins(p), till = h.till;
            TradeService.act(p, new String[]{"trade"});
            helper.assertTrue(coins(p) == purse + till && h.till == 0, "the clerk keeps the money");
            // ---- robbers by the road take a train without guards sooner or later
            camp = new BanditState.Camp(java.util.UUID.randomUUID(), mid.offset(500, 0, 0), 0);
            BanditState.get(level).add(camp);
            int robbed = 0;
            for (int k = 0; k < 12; k++) {
                IndustryState.get(level).of(colony).goods.put("minecraft:iron_ingot", 8.0);
                var x = TradeService.send(p, colony, true, 0, Map.of("iron", 1)).orElseThrow();
                IndustryState.get(level).of(colony).goods.clear();
                var y = shift(level, x);
                CaravanService.update(level);
                if (CaravanState.get(level).caravans().contains(y)) CaravanState.get(level).remove(y); else robbed++;
            }
            helper.assertTrue(robbed > 1 && robbed < 11, "robbed " + robbed + " of 12");
            // ---- a customer
            TradeState.Order o = new TradeState.Order(999, "varro", "iron", 2, 50, 6, 5);
            h.orders.add(o);
            int regard = FigureService.regard(p, Figure.VARRO), money = coins(p);
            h.goods.put("iron", 3);
            TradeService.act(p, new String[]{"trade", "accept", "999"});
            helper.assertTrue(o.taken(), "not accepted");
            TradeService.act(p, new String[]{"trade", "deliver", "999"});
            helper.assertTrue(coins(p) == money + 50 && h.stock("iron") == 1 && FigureService.regard(p, Figure.VARRO) == regard + 6 && !h.orders.contains(o), "delivered: " + (coins(p) - money) + ", regard " + regard + " to " + FigureService.regard(p, Figure.VARRO));
            // ---- days go by: prices stay within reason and the glut is eaten up
            long day = DiplomacyService.day(level);
            for (int d = 1; d < 60; d++) {
                TradeService.onNewDay(level, day + d);
                for (Ware w : Ware.Registry.INSTANCE.all()) {
                    var q = st.quote(w.id());
                    double r = TradeRules.price(1, q.mood, q.want, q.glut);
                    helper.assertTrue(r > 0.4 && r < 2.4, w.id() + " on day " + d + ": " + r);
                }
            }
            helper.assertTrue(Math.abs(st.quote("iron").glut) < 0.01, "Rome never gets over the iron");
        } finally {
            if (camp != null) BanditState.get(level).remove(camp.id);
            if (colony >= 0) { IndustryState.get(level).of(colony).goods.clear(); Integrations.colonies().deleteColonyForTest(level, colony); }
            SettlementManager.get(level).remove(rome.id());
            if (before != null) CapitalState.get(level).put(before); else CapitalState.get(level).remove("roman");
            TradeState.get(level).houses().remove(p.getUUID());
        }
        helper.succeed();
    }

    /** Puts a train half way along its road. */
    private static CaravanState.Caravan shift(ServerLevel level, CaravanState.Caravan x) {
        CaravanState st = CaravanState.get(level);
        st.remove(x);
        long half = (x.end - x.start) / 2;
        var y = new CaravanState.Caravan(x.id, x.from, x.to, x.toColony, x.fromPos, x.toPos, x.start - half, x.end - half);
        y.owner = x.owner; y.toRome = x.toRome; y.guards = x.guards; y.cargo.putAll(x.cargo);
        st.add(y);
        return y;
    }

    private static CaravanState roundTrip(ServerLevel level) {
        HolderLookup.Provider r = level.registryAccess();
        return CaravanState.load(CaravanState.get(level).save(new CompoundTag(), r), r);
    }
}
