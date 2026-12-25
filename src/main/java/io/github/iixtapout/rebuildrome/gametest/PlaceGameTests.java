package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.raid.RaidService;
import io.github.iixtapout.rebuildrome.military.raid.RaidState;
import io.github.iixtapout.rebuildrome.military.veteran.VeteranService;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Mission;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Trait;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertService;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertState;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertState.Expert;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.places.Boons;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.God;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Offering;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Scroll;
import io.github.iixtapout.rebuildrome.rome.places.PlaceService;
import io.github.iixtapout.rebuildrome.rome.places.PlaceState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tavern, baths, temple and library of Rome, and the experts one finds there: what they cost, what they bring, and what is remembered. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlaceGameTests {
    private PlaceGameTests() {}

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    private static void purse(ServerPlayer p, int denarii) {
        p.getInventory().clearContent();
        for (int left = denarii; left > 0; left -= 64) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left)));
    }

    private static boolean act(ServerPlayer p, String s) { return PlaceService.act(p, ("place " + s).split(" ")); }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "places")
    public static void the_places_of_rome_are_good_for_something(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("hospes".getBytes()), "Hospes"));
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid);
        PlaceState st = PlaceState.get(level);
        BanditState.Camp camp = new BanditState.Camp(java.util.UUID.randomUUID(), mid.offset(60, 0, 0), 0);
        BanditState.get(level).add(camp);
        long day = DiplomacyService.day(level);
        try {
            purse(p, 200);
            helper.assertTrue(!act(p, "library homer") && st.of(p.getUUID()).copies.isEmpty(), "reads without going there");
            PlaceService.anywhere = true;
            // ---- the library: paid, copied, brought by a messenger, kept for ever
            double glory = SkillService.value(p, "glory");
            helper.assertTrue(act(p, "library homer") && coins(p) < 200 && !act(p, "library livius"), "copies " + st.of(p.getUUID()).copies);
            PlaceService.deliver(level, st, p);
            helper.assertTrue(st.of(p.getUUID()).read.isEmpty(), "the copyists cannot be that fast");
            st.of(p.getUUID()).copies.put(Scroll.HOMER, level.getDayTime());
            PlaceService.deliver(level, st, p);
            helper.assertTrue(st.of(p.getUUID()).read.contains(Scroll.HOMER) && Math.abs(SkillService.value(p, "glory") - glory - 0.08) < 1e-6 && !act(p, "library homer"), "nothing learnt: " + SkillService.value(p, "glory"));
            // ---- the temple: nothing without an offering, one sacrifice a day, three days
            helper.assertTrue(!PlaceService.sacrifice(p, God.MARS, Offering.GOLD, 0.1) && !PlaceService.sacrifice(p, God.MARS, Offering.ANIMAL, 0.1), "the gods take promises");
            p.getInventory().add(new ItemStack(Items.GOLD_INGOT, 5));
            double might = Boons.value(p, "troop_damage");
            helper.assertTrue(PlaceService.sacrifice(p, God.MARS, Offering.GOLD, 0.1) && p.getInventory().countItem(Items.GOLD_INGOT) == 1, "gold left: " + p.getInventory().countItem(Items.GOLD_INGOT));
            helper.assertTrue(Math.abs(Boons.value(p, "troop_damage") - might - 0.08) < 1e-6 && !act(p, "temple jupiter gold"), "Mars does not help");
            st.of(p.getUUID()).until = level.getDayTime();
            PlaceService.deliver(level, st, p);
            helper.assertTrue(st.of(p.getUUID()).god == null && Boons.value(p, "troop_damage") == might, "Mars stays for ever");
            st.of(p.getUUID()).sacrifice = -9;
            Mob cow = EntityType.COW.create(level);
            cow.moveTo(p.position());
            level.addFreshEntity(cow);
            cow.setLeashedTo(p, false);
            helper.assertTrue(PlaceService.sacrifice(p, God.CERES, Offering.ANIMAL, 0.999) && cow.isRemoved() && st.of(p.getUUID()).god == null, "a bad omen brings a god");
            // ---- the baths
            p.setHealth(4);
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
            Figure f = PlaceRules.bathers(level.getSeed(), day).getFirst();
            var loved = PlaceRules.topics(f, level.getSeed(), day).stream().filter(t -> PlaceRules.taste(f, t) > 0).findFirst().orElseThrow();
            helper.assertTrue(!act(p, "baths talk " + f.id() + " " + loved.id()), "talks at the door");
            int money = coins(p);
            helper.assertTrue(act(p, "baths bathe") && p.getHealth() == p.getMaxHealth() && !p.hasEffect(MobEffects.POISON) && coins(p) == money - PlaceRules.FEE && !act(p, "baths bathe"), "not refreshed: " + p.getHealth());
            helper.assertTrue(act(p, "baths talk " + f.id() + " " + loved.id()), "does not talk");
            int regard = FigureService.regard(p, f);
            helper.assertTrue(regard >= PlaceRules.LOVED && !act(p, "baths talk " + f.id() + " " + loved.id()) && FigureService.regard(p, f) == regard, f + " " + regard);
            // ---- the tavern: a rumour is true, a round is drunk once, dice pay double
            money = coins(p);
            helper.assertTrue(act(p, "tavern rumour camp") && camp.discovered && coins(p) < money && !act(p, "tavern rumour camp"), "the camp is not on the map");
            helper.assertTrue(act(p, "tavern round") && !act(p, "tavern round"), "two rounds on one day");
            money = coins(p);
            helper.assertTrue(act(p, "tavern dice 10") && coins(p) == money - 10 && !act(p, "tavern dice 10") && !act(p, "tavern dice 11"), "stake: " + (money - coins(p)));
            PlaceService.fix(p, new int[]{6, 6, 6}, new int[]{1, 2, 3});
            helper.assertTrue(act(p, "tavern throw 0") && coins(p) >= money && !act(p, "tavern throw 0"), "three sixes: " + (coins(p) - money));
            for (int k = 1; k < PlaceRules.GAMES; k++) helper.assertTrue(act(p, "tavern dice 5") && act(p, "tavern throw 7"), "game " + k);
            helper.assertTrue(!act(p, "tavern dice 5"), "plays all night");
            // ---- nothing is forgotten when the game is saved
            PlaceState copy = PlaceState.load(st.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            var a = st.of(p.getUUID());
            var b = copy.of(p.getUUID());
            helper.assertTrue(b.read.equals(a.read) && b.tastes.equals(a.tastes) && b.talked.equals(a.talked) && b.bath == a.bath && b.games == a.games && b.rumours.equals(a.rumours), "something is forgotten");
        } finally {
            PlaceService.anywhere = false;
            st.guests().remove(p.getUUID());
            BanditState.get(level).remove(camp.id);
            SettlementManager.get(level).remove(rome.id());
            if (before != null) CapitalState.get(level).put(before); else CapitalState.get(level).remove("roman");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "places")
    public static void experts_work_for_their_wages(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = DiplomacyGameTests.player(level, 0);
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid.offset(900, 0, 0)), foe = DiplomacyGameTests.settlement(level, "gallic", "Gergovia" + System.nanoTime() % 1000, mid.offset(400, 0, 0), 2),
                other = DiplomacyGameTests.settlement(level, "germanic", "Mattium" + System.nanoTime() % 1000, mid.offset(500, 0, 0), 2);
        ExpertState st = ExpertState.get(level);
        st.employers().remove(p.getUUID());
        int colony = -1;
        java.util.List<Mob> men = new java.util.ArrayList<>();
        try {
            colony = Integrations.colonies().createColonyForTest(level, mid, p, "Roma Peritorum");
            helper.assertTrue(colony >= 0, "no colony");
            purse(p, 300);
            // ---- three offers, one place for a tribune
            ExpertService.act(p, new String[]{"expert"});
            var e = ExpertService.employer(p);
            helper.assertTrue(e.offers.size() == ExpertRules.OFFERS && e.offers.stream().map(x -> x.craft).distinct().count() == ExpertRules.OFFERS, "offers " + e.offers.size());
            Expert first = e.offers.getFirst();
            helper.assertTrue(ExpertService.act(p, new String[]{"expert", "hire", "" + first.id}) && e.staff.isEmpty(), "hired from far away");
            PlaceService.anywhere = true;
            int money = coins(p);
            ExpertService.act(p, new String[]{"expert", "hire", "" + first.id});
            helper.assertTrue(e.staff.contains(first) && coins(p) == money - ExpertService.wage(first) * ExpertRules.ADVANCE, "not hired, paid " + (money - coins(p)));
            helper.assertTrue(ExpertService.level(level, colony, first.craft) == (first.craft == Craft.SPY ? first.level : first.level) && ExpertService.level(level, colony + 1000, first.craft) == 0, "he does not work");
            // ---- what the others bring
            e.staff.clear();
            Expert centurio = new Expert(9001, Craft.CENTURIO, Trait.PLAIN, "Gaius Crastinus", 3, 1), spy = new Expert(9002, Craft.SPY, Trait.LOYAL, "Lykos", 2, 2);
            e.staff.add(centurio);
            e.staff.add(spy);
            Mob man = Garrison.spawnUnit(level, BattleGameTests.role("roman", "hastati"), mid.offset(2, 0, 0), null);
            men.add(man);
            Integrations.units().hire(man, p);
            ExpertService.enlisted(level, colony, man);
            helper.assertTrue(VeteranService.rank(man) == 1, "a recruit of the best centurion has " + VeteranService.xp(man));
            // ---- wages: out of the purse; without money nobody works, and in the end they leave
            money = coins(p);
            ExpertService.payday(level, p, e);
            helper.assertTrue(coins(p) == money - ExpertService.wage(centurio) - ExpertService.wage(spy), "wages " + (money - coins(p)));
            purse(p, 0);
            ExpertService.payday(level, p, e);
            helper.assertTrue(centurio.unpaid == 1 && ExpertService.level(level, colony, Craft.CENTURIO) == 0, "works for nothing");
            for (int k = 0; k < ExpertRules.PATIENCE; k++) ExpertService.payday(level, p, e);
            helper.assertTrue(!e.staff.contains(centurio) && e.staff.contains(spy), "who stays: " + e.staff.stream().map(x -> x.name).toList());
            purse(p, 200);
            ExpertService.payday(level, p, e);
            helper.assertTrue(spy.unpaid == 0, "still angry");
            // ---- the spy
            String own = DiplomacyService.playerFaction(p).orElseThrow();
            helper.assertTrue(ExpertService.act(p, new String[]{"expert", "send", "burn", foe.id().toString()}) && spy.away() && ExpertService.level(level, colony, Craft.SPY) == 0, "does not go");
            RaidState.Raid raid = RaidService.announce(level, colony, foe, DiplomacyService.day(level));
            helper.assertTrue(ExpertService.finish(level, p, spy, Mission.BURN, foe, 0, 0) && foe.lastDefeat() == DiplomacyService.day(level) && !RaidState.get(level).raids().contains(raid), "nothing burns");
            int rep = DiplomacyState.get(level).relation(own, foe.factionId()).reputation();
            helper.assertTrue(!ExpertService.finish(level, p, spy, Mission.BURN, foe, 0.99, 0) && DiplomacyState.get(level).relation(own, foe.factionId()).reputation() == rep - ExpertRules.SCANDAL && spy.back > level.getDayTime(), "nobody minds");
            int peace = DiplomacyState.get(level).relation(foe.factionId(), other.factionId()).reputation();
            ExpertService.finish(level, p, spy, Mission.DISCORD, foe, 0, 0);
            helper.assertTrue(SettlementManager.get(level).all().stream().anyMatch(s -> s.factionId() != null && DiplomacyState.get(level).relation(foe.factionId(), s.factionId()).reputation() <= -ExpertRules.DISCORD) || DiplomacyState.get(level).relation(foe.factionId(), other.factionId()).reputation() < peace, "they still like each other");
            spy.mission = null;
            spy.back = level.getDayTime();
            ExpertService.returns(level, p, spy);
            helper.assertTrue(!spy.away() && ExpertService.level(level, colony, Craft.SPY) == 2, "he hides for ever");
            ExpertState copy = ExpertState.load(st.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertTrue(copy.of(p.getUUID()).of(Craft.SPY) != null && copy.of(p.getUUID()).of(Craft.SPY).name.equals("Lykos") && copy.of(p.getUUID()).offers.size() == e.offers.size() && copy.of(p.getUUID()).colonies.length == e.colonies.length, "forgotten");
        } finally {
            PlaceService.anywhere = false;
            men.forEach(Mob::discard);
            st.employers().remove(p.getUUID());
            if (colony >= 0) Integrations.colonies().deleteColonyForTest(level, colony);
            for (SettlementState s : java.util.List.of(rome, foe, other)) SettlementManager.get(level).remove(s.id());
            if (before != null) CapitalState.get(level).put(before); else CapitalState.get(level).remove("roman");
        }
        helper.succeed();
    }
}
