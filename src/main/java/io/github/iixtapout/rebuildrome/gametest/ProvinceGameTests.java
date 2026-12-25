package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Tax;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Watch;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Work;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceState;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceWorks;
import io.github.iixtapout.rebuildrome.rome.affairs.Affair;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairState;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.trade.TradeState;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Random;

/** Governing a conquered town: taxes, soldiers, a governor, buildings, a revolt, citizens. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProvinceGameTests {
    private ProvinceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400, batch = "provinces")
    public static void a_province_is_governed_lost_and_won_over(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var p = DiplomacyGameTests.player(level, 0);
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
        p.getInventory().clearContent();
        for (int k = 0; k < 8; k++) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid.offset(700, 0, 0)), town = DiplomacyGameTests.settlement(level, "gallic", "Avaricum" + System.nanoTime() % 1000, mid.offset(300, 0, 0), 3);
        String own = DiplomacyService.playerFaction(p).orElseThrow(), old = town.factionId(), id = town.id().toString();
        DiplomacyState ds = DiplomacyState.get(level);
        Random rnd = new Random(3);
        try {
            ProvinceService.conquered(level, town, old);
            town.setFactionId(own);
            var v = ProvinceService.province(level, town);
            helper.assertTrue(ProvinceService.of(level, own).contains(town) && v.unrest == ProvinceRules.START && v.former.equals(old), "no province");
            ds.takeTribute(own);
            // ---- a usual day brings what it always brought
            ProvinceService.day(level, town, own, List.of(p), 0, 1, 1, rnd);
            helper.assertTrue(ds.tribute(own) == ProvinceRules.PER_RANK * town.rank(), "tribute " + ds.tribute(own));
            // ---- orders
            helper.assertTrue(act(p, id + " tax hard") && act(p, id + " watch legion") && v.tax == Tax.HARD && v.watch == Watch.LEGION && ProvinceService.men(level, town) > 1.5, "orders are not carried out");
            ds.takeTribute(own);
            double unrest = v.unrest;
            ProvinceService.day(level, town, own, List.of(p), 0, 1, 1, rnd);
            helper.assertTrue(ds.tribute(own) == ProvinceRules.income(town.rank(), Tax.HARD, null, v.works, v.loyalty) - Watch.LEGION.pay && v.unrest > unrest, "hard rule: " + ds.tribute(own) + ", unrest " + v.unrest);
            // ---- a governor leaves Rome
            SenateService.member(p).office = 1;
            FigureService.guest(p).rival = Figure.GALLUS;
            helper.assertTrue(!act(p, id + " governor varro") && v.governor == null, "a stranger goes");
            FigureService.guest(p).tie(Figure.VARRO).regard = 60;
            int votes = FigureService.votes(p);
            helper.assertTrue(act(p, id + " governor varro") && v.governor == Figure.VARRO && ProvinceService.away(level, Figure.VARRO) && FigureService.where(level, Figure.VARRO).isEmpty() && FigureService.votes(p) < votes, "he stays in Rome: " + votes + " votes, now " + FigureService.votes(p));
            helper.assertTrue(act(p, id + " governor none") && FigureService.votes(p) > 0, "he does not come back");
            // ---- a temple: paid in coins and stone, finished after some days
            helper.assertTrue(!act(p, id + " build temple"), "built out of nothing");
            for (var e : Work.TEMPLE.goods.entrySet()) for (int n = e.getValue(); n > 0; n -= 64) p.getInventory().add(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(e.getKey())), Math.min(64, n)));
            int coins = p.getInventory().countItem(RRRegistries.DENARIUS.get());
            helper.assertTrue(act(p, id + " build temple") && p.getInventory().countItem(RRRegistries.DENARIUS.get()) < coins && p.getInventory().countItem(Items.STONE_BRICKS) == 0 && !act(p, id + " build baths"), "not begun");
            v.building.put(Work.TEMPLE, DiplomacyService.day(level));
            ProvinceService.day(level, town, own, List.of(p), 0, 1, 1, rnd);
            helper.assertTrue(v.works.contains(Work.TEMPLE) && v.building.isEmpty(), "never finished");
            // ---- taxes in goods lie in the trading house
            v.tax = Tax.USUAL;
            v.watch = Watch.NONE;
            TradeState.get(level).houses().remove(p.getUUID());
            act(p, id + " kind");
            for (int k = 0; k < 3; k++) ProvinceService.day(level, town, own, List.of(p), 0, 1, 1, rnd);
            helper.assertTrue(v.kind && TradeState.get(level).house(p.getUUID()).full() > 0, "no goods, left over " + v.rest);
            v.kind = false;
            // ---- soldiers nobody pays go away
            ds.takeTribute(own);
            v.watch = Watch.LEGION;
            v.tax = Tax.MILD;
            town.setTier(1);
            v.works.clear();
            ProvinceService.day(level, town, own, List.of(p), 0, 1, 1, rnd);
            helper.assertTrue(v.watch == Watch.COHORT, "they serve for nothing: " + v.watch + ", tribute " + ds.tribute(own));
            town.setTier(3);
            // ---- an affair about it
            SenateService.member(p).met = true;
            AffairState.get(level).of(p.getUUID()).now = null;
            v.unrest = 80;
            AffairService.province(p, Affair.UPRISING, town);
            helper.assertTrue(AffairState.get(level).of(p.getUUID()).now == Affair.UPRISING && AffairService.decide(p, "bread") && v.unrest < 60, "the bread does not help: " + v.unrest);
            AffairService.province(p, Affair.UPRISING, town);
            helper.assertTrue(AffairService.decide(p, "go"), "cannot go");
            v.unrest = 80;
            AffairService.deed(p, "pacify");
            helper.assertTrue(v.unrest <= 40.5, "nobody is impressed: " + v.unrest);
            // ---- soldiers put a revolt down, or they do not
            v.unrest = 99;
            v.watch = Watch.LEGION;
            v.tax = Tax.HARD;
            ProvinceService.day(level, town, own, List.of(p), 0, 0, 0, rnd);
            helper.assertTrue(own.equals(town.factionId()) && v.unrest < 80, "not held: " + v.unrest);
            v.unrest = 99;
            v.watch = Watch.NONE;
            ProvinceState copy = ProvinceState.load(ProvinceState.get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertTrue(copy.known(town.id()).tax == Tax.HARD && copy.known(town.id()).former.equals(old) && copy.known(town.id()).unrest == 99, "forgotten when the game is saved");
            ProvinceService.day(level, town, own, List.of(p), 0, 0, 1, rnd);
            helper.assertTrue(!own.equals(town.factionId()) && ds.relation(own, town.factionId()).war() && ProvinceService.of(level, own).isEmpty(), "no revolt: " + town.factionId());
            // ---- conquered again, and governed so well that they become Romans
            ProvinceService.conquered(level, town, town.factionId());
            town.setFactionId(own);
            var w = ProvinceService.province(level, town);
            w.unrest = 5;
            w.loyalty = 99.5;
            w.tax = Tax.MILD;
            helper.assertTrue(ProvinceService.votes(p) == 0, "they vote already");
            ProvinceService.day(level, town, own, List.of(p), 0, 1, 1, rnd);
            helper.assertTrue(w.loyalty == ProvinceRules.CIVITAS && ProvinceService.votes(p) == ProvinceRules.CITIZENS_VOTES, "loyalty " + w.loyalty);
        } finally {
            ProvinceState.get(level).remove(town.id());
            AffairState.get(level).of(p.getUUID()).now = null;
            AffairState.get(level).of(p.getUUID()).pledges.clear();
            SenateService.member(p).office = 0;
            TradeState.get(level).houses().remove(p.getUUID());
            for (SettlementState s : List.of(rome, town)) SettlementManager.get(level).remove(s.id());
            if (before != null) CapitalState.get(level).put(before); else CapitalState.get(level).remove("roman");
            p.getInventory().clearContent();
        }
        helper.succeed();
    }

    private static boolean act(net.minecraft.server.level.ServerPlayer p, String s) { return ProvinceService.act(p, ("province " + s).split(" ")); }

    /** The Romans really build: on free ground beside the town, one thing after the other. */
    @GameTest(template = "empty", timeoutTicks = 6000, batch = "provinceworks")
    public static void roman_buildings_stand_in_the_province(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        CityGameTests.force(level, mid, 144, 0, true);
        SettlementState town = DiplomacyGameTests.settlement(level, "gallic", "Bibracte" + System.nanoTime() % 1000, mid, 3);
        ProvinceState.Province v = ProvinceState.get(level).of(town.id());
        v.works.addAll(List.of(Work.TEMPLE, Work.MARKET, Work.BATHS, Work.ROAD));          // the neighbours of the test field leave no room for a fort
        int[] wait = {0};
        int[][] how = {null};                                         // the temple is broken off once, as if the world had been left
        int[] high = {0, 0};
        helper.onEachTick(() -> {
            if (v.half.get(Work.TEMPLE) != null && v.half.get(Work.TEMPLE)[1] != Integer.MIN_VALUE) how[0] = v.half.get(Work.TEMPLE).clone();
            else if (how[0] != null && high[1] == 0 && !v.half.containsKey(Work.TEMPLE)) {
                high[0] = top(level, v.stands.get(Work.TEMPLE));
                high[1] = 1;
                v.half.put(Work.TEMPLE, how[0]);
            }
            if (wait[0]++ > 60 && wait[0] % 10 == 0) ProvinceWorks.raise(level, town, v);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(v.stands.size() == 3 && v.half.isEmpty() && high[1] == 1 && PlacementQueue.pending() == 0, "stand: " + v.stands.keySet());
            StringBuilder s = new StringBuilder();
            boolean ok = true;
            for (var e : v.stands.entrySet()) {
                int n = 0;
                for (BlockPos q : BlockPos.betweenClosed(e.getValue().offset(-8, 2, -8), e.getValue().offset(8, 12, 8))) if (!level.getBlockState(q).isAir()) n++;
                s.append(e.getKey()).append(' ').append((int) Math.sqrt(e.getValue().distSqr(mid))).append(" blocks away, ").append(n).append(" blocks; ");
                ok &= n > 60;
                for (var o : v.stands.entrySet()) if (o.getKey() != e.getKey()) ok &= o.getValue().distManhattan(e.getValue()) > 20;
            }
            RebuildRome.LOGGER.info("[Province] {} temple {} high, {} after it was broken off", s, high[0], top(level, v.stands.get(Work.TEMPLE)));
            ok &= high[0] == top(level, v.stands.get(Work.TEMPLE));
            CityGameTests.force(level, mid, 144, 0, false);
            ProvinceState.get(level).remove(town.id());
            SettlementManager.get(level).remove(town.id());
            if (!ok) throw new IllegalStateException("not built: " + s);
        });
    }

    private static int top(ServerLevel level, BlockPos p) { return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()); }
}
