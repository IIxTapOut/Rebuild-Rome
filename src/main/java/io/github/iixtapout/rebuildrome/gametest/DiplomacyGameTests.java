package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.ConquestService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.diplomacy.WarSimulation;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.trade.SettlementMarket;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Random;
import java.util.UUID;

/** M6: diplomacy actions + Recruits sync, merchants, conquest + tribute, background wars. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiplomacyGameTests {

    /** A settlement record with its own Recruits faction (no buildings needed for diplomacy). */
    public static SettlementState settlement(ServerLevel level, String culture, String name, BlockPos center, int tier) {
        String faction = Integrations.factions().createAiFaction(name, culture).orElseThrow();
        SettlementState s = new SettlementState(UUID.randomUUID(), culture, name, center, center.offset(-74, 0, -74), tier, faction, 0);
        SettlementManager.get(level).add(s);
        return s;
    }

    static FakePlayer player(ServerLevel level, int denarii) {
        FakePlayer p = FakePlayerFactory.getMinecraft(level);
        p.getInventory().clearContent();
        for (int left = denarii; left > 0; left -= 64) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left)));
        return p;
    }

    @GameTest(template = "empty_small")
    public static void diplomacy_actions_sync_with_recruits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var p = player(level, 100);
        String suffix = Long.toString(System.nanoTime() % 100000);
        SettlementState a = settlement(level, "greek", "Diplopolis" + suffix, helper.absolutePos(new BlockPos(2, 1, 2)), 2);
        SettlementState kin = settlement(level, "greek", "Kinopolis" + suffix, helper.absolutePos(new BlockPos(2, 1, 2)).offset(300, 0, 0), 1);
        String pf = DiplomacyService.playerFaction(p).orElseThrow();
        helper.assertTrue(Integrations.factions().factionExists(pf), "player faction not created in Recruits");

        for (int i = 0; i < 3; i++) helper.assertTrue(DiplomacyService.act(p, a.id(), DiplomacyRules.Action.GIFT), "gift " + i);
        helper.assertTrue(DiplomacyService.relation(p, a).reputation() == 24, "rep after gifts " + DiplomacyService.relation(p, a).reputation());
        helper.assertTrue(p.getInventory().countItem(RRRegistries.DENARIUS.get()) == 70, "gifts not paid");
        helper.assertFalse(DiplomacyService.act(p, a.id(), DiplomacyRules.Action.TRADE_AGREEMENT), "trade treaty below 25");

        DiplomacyService.set(level, pf, a.factionId(), DiplomacyService.relation(p, a).withReputation(65));
        helper.assertTrue(DiplomacyService.act(p, a.id(), DiplomacyRules.Action.TRADE_AGREEMENT), "trade treaty");
        helper.assertTrue(DiplomacyService.act(p, a.id(), DiplomacyRules.Action.ALLIANCE), "alliance");
        helper.assertTrue(Integrations.factions().getRelation(pf, a.factionId()) == FactionAccess.Relation.ALLY, "Recruits not ALLY");

        int kinBefore = DiplomacyService.relation(p, kin).reputation();
        helper.assertTrue(DiplomacyService.act(p, a.id(), DiplomacyRules.Action.DECLARE_WAR), "war");
        helper.assertTrue(Integrations.factions().getRelation(pf, a.factionId()) == FactionAccess.Relation.ENEMY, "Recruits not ENEMY");
        helper.assertTrue(DiplomacyService.relation(p, kin).reputation() == kinBefore - DiplomacyRules.WAR_PENALTY_SAME_CULTURE, "kin not offended");

        helper.assertTrue(DiplomacyService.act(p, a.id(), DiplomacyRules.Action.BUY_PEACE), "buy peace");
        helper.assertTrue(p.getInventory().countItem(RRRegistries.DENARIUS.get()) == 70 - DiplomacyRules.peacePrice(2), "peace not paid");
        helper.assertTrue(Integrations.factions().getRelation(pf, a.factionId()) == FactionAccess.Relation.NEUTRAL, "Recruits not NEUTRAL after peace");
        helper.assertTrue(DiplomacyState.get(level).chronicle().size() >= 3, "chronicle empty");
        SettlementManager.get(level).all().removeIf(s -> s == a || s == kin);
        helper.succeed();
    }

    /** Every people has wares, Rome included (Finn, 27.12.: "Der Händler macht nichts wenn ich auf ihn klicke"), and nobody hires soldiers of others by a click. */
    @GameTest(template = "empty_small")
    public static void every_merchant_trades_and_no_soldier_is_for_hire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var p = player(level, 500);
        BlockPos at = helper.absolutePos(new BlockPos(4, 1, 4));
        for (String people : java.util.List.of("roman", "greek", "gallic", "germanic", "thracian", "scythian", "carthaginian", "egyptian", "illyrian")) {
            SettlementState s = settlement(level, people, "Forum" + System.nanoTime() % 100000, at, 1);
            var trader = SettlementMarket.spawnTrader(level, s, at).orElseThrow();
            var click = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, trader);
            SettlementMarket.onInteract(click);
            helper.assertTrue(!click.isCanceled() && trader.getOffers().size() >= 5, people + " merchant has " + trader.getOffers().size() + " offers");
            trader.discard();
            var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, people)).orElseThrow();
            var soldier = io.github.iixtapout.rebuildrome.military.Garrison.spawnUnit(level, culture.unitRoles().getFirst(), at, s.factionId());
            var hire = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, soldier);
            io.github.iixtapout.rebuildrome.military.NotForHire.onInteract(hire);
            helper.assertTrue(hire.isCanceled() && !Integrations.units().owned(soldier), people + " soldier can be hired by a click");
            soldier.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty_small")
    public static void merchant_prices_follow_diplomacy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var p = player(level, 0);
        SettlementState s = settlement(level, "greek", "Emporion" + System.nanoTime() % 100000, helper.absolutePos(new BlockPos(4, 1, 4)), 1);
        var trader = SettlementMarket.spawnTrader(level, s, helper.absolutePos(new BlockPos(4, 1, 4))).orElseThrow();
        String pf = DiplomacyService.playerFaction(p).orElseThrow();
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "greek")).orElseThrow();

        var ev = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, trader);
        SettlementMarket.onInteract(ev);
        helper.assertFalse(ev.isCanceled(), "neutral trade refused");
        int neutralPrice = trader.getOffers().get(0).getBaseCostA().getCount();
        helper.assertTrue(trader.getOffers().size() == culture.marketSell().size() + culture.marketBuy().size(), "offers " + trader.getOffers().size());

        DiplomacyService.set(level, pf, s.factionId(), Relation.NEUTRAL.withReputation(80).withFlags(false, true, true));
        SettlementMarket.onInteract(new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, trader));
        int allyPrice = trader.getOffers().get(0).getBaseCostA().getCount();
        helper.assertTrue(allyPrice < neutralPrice, "alliance discount missing: " + neutralPrice + " -> " + allyPrice);

        DiplomacyService.set(level, pf, s.factionId(), Relation.NEUTRAL.withFlags(true, false, false));
        var warEv = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, trader);
        SettlementMarket.onInteract(warEv);
        helper.assertTrue(warEv.isCanceled(), "merchant trades with an enemy");
        RebuildRome.LOGGER.info("[GameTest] merchant: neutral {} D, alliance {} D, war refused", neutralPrice, allyPrice);
        trader.discard();
        SettlementManager.get(level).all().removeIf(x -> x == s);
        helper.succeed();
    }

    @GameTest(template = "empty_small")
    public static void conquest_makes_a_province_that_pays_tribute(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var p = player(level, 0);
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        SettlementState s = settlement(level, "greek", "Capta" + System.nanoTime() % 100000, center, 2);
        String pf = DiplomacyService.playerFaction(p).orElseThrow();
        p.setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        helper.assertTrue(ConquestService.check(level, List.of(p)) == 0, "conquered without war");
        DiplomacyService.set(level, pf, s.factionId(), Relation.NEUTRAL.withFlags(true, false, false));
        p.getInventory().clearContent();
        int n = ConquestService.check(level, List.of(p));
        helper.assertTrue(p.getInventory().countItem(RRRegistries.DENARIUS.get()) == io.github.iixtapout.rebuildrome.diplomacy.WarSpoils.treasury(2),
                "treasury: " + p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        p.getInventory().clearContent();
        helper.assertTrue(n == 1, "not conquered although at war, no garrison and on the agora (player at " + p.blockPosition()
                + ", centre " + center + ", war " + DiplomacyState.get(level).relation(pf, s.factionId()).war() + ")");
        helper.assertTrue(pf.equals(s.factionId()), "settlement did not join the player faction");
        DiplomacyState.get(level).takeTribute(pf);
        ConquestService.payTribute(level, java.util.Set.of(pf));
        helper.assertTrue(DiplomacyState.get(level).tribute(pf) == ConquestService.TRIBUTE_PER_TIER * 2, "tribute " + DiplomacyState.get(level).tribute(pf));
        int got = DiplomacyService.collectTribute(p);
        helper.assertTrue(got == 20 && p.getInventory().countItem(RRRegistries.DENARIUS.get()) == 20, "tribute not handed out");
        p.getInventory().clearContent();
        SettlementManager.get(level).all().removeIf(x -> x == s);
        helper.succeed();
    }

    @GameTest(template = "empty_small")
    public static void ai_settlements_wage_background_wars(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String sfx = Long.toString(System.nanoTime() % 100000);
        BlockPos c = helper.absolutePos(new BlockPos(2, 1, 2));
        // only these two take part: remove other settlements of earlier tests from the simulation for a moment
        var others = new java.util.ArrayList<>(SettlementManager.get(level).all());
        SettlementManager.get(level).all().clear();
        SettlementState a = settlement(level, "greek", "Sparte" + sfx, c, 3);
        SettlementState b = settlement(level, "gallic", "Alesia" + sfx, c.offset(500, 0, 0), 2);
        DiplomacyService.set(level, a.factionId(), b.factionId(), Relation.NEUTRAL.withReputation(-90));
        int chronicleBefore = DiplomacyState.get(level).chronicle().size();
        Random rnd = new Random(7);
        boolean war = false;
        int events = 0;
        for (int day = 0; day < 200 && events < 4; day++) {
            events += WarSimulation.simulate(level, 1000 + day, rnd);
            war |= DiplomacyState.get(level).relation(a.factionId(), b.factionId()).war();
        }
        RebuildRome.LOGGER.info("[GameTest] background war: {} events, chronicle +{}", events, DiplomacyState.get(level).chronicle().size() - chronicleBefore);
        helper.assertTrue(war, "no war between hostile neighbours in 200 days");
        helper.assertTrue(events >= 2, "too few war events: " + events);
        SettlementManager.get(level).all().clear();
        others.forEach(SettlementManager.get(level)::add);
        helper.succeed();
    }
}
