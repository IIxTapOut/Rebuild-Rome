package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.captive.CaptiveProbe;
import io.github.iixtapout.rebuildrome.captive.CaptiveState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.retinue.RetinueService;
import io.github.iixtapout.rebuildrome.retinue.RetinueState;
import io.github.iixtapout.rebuildrome.rome.affairs.Affair;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusConsole;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusService;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState;
import io.github.iixtapout.rebuildrome.rome.traces.TraceRules;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The school of gladiators as numbers: buying, hiring, captives, practice, public games, wooden swords. Real fights and monuments: {@link RomeSchool}. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LudusGameTests {
    private LudusGameTests() {}

    private static boolean act(ServerPlayer p, String s) { return LudusService.act(p, ("ludus " + s).split(" ")); }

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ludus")
    public static void a_school_of_his_own(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = CivilGameTests.player(level, "Lentulus");
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid.offset(1500, 0, 0));
        int colony = -1;
        try {
            p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
            var s = LudusConsole.school(p);
            s.men.clear();
            s.stage = 0;
            var m = SenateService.member(p);
            m.met = true;
            FigureService.guest(p).tie(Figure.BROCCHUS).regard = 20;
            // ---- far away he sees the page, but buys nothing
            helper.assertTrue(act(p, "x") == false && LudusService.open(p) && !act(p, "buy") && s.stage == 0, "bought from afar");
            p.moveTo(rome.center().getX(), rome.center().getY(), rome.center().getZ());
            int coins = coins(p);
            helper.assertTrue(act(p, "buy") && s.stage == 1 && coins(p) == coins - LudusRules.price(20) && !act(p, "buy"), "cannot buy the school: " + coins + " -> " + coins(p));
            helper.assertTrue(s.men.size() == 2 && s.market.size() == LudusRules.MARKET && s.offers.size() == LudusRules.OFFERS, s.men.size() + " men, " + s.market.size() + " for hire, " + s.offers.size() + " offers");
            helper.assertTrue(s.market.stream().map(x -> x.kind).distinct().count() == LudusRules.MARKET, "all of them fight alike");
            helper.assertTrue(java.util.stream.Stream.concat(s.men.stream(), s.market.stream()).map(x -> x.name).distinct().count() == 5, "two have the same name");
            // ---- one is hired, then the cells are full
            coins = coins(p);
            helper.assertTrue(act(p, "sign " + s.market.getFirst().id) && s.men.size() == 3 && coins(p) < coins && s.market.size() == 2, "nobody signs");
            helper.assertTrue(!act(p, "sign " + s.market.getFirst().id) && s.men.size() == 3, "four men in three cells");
            helper.assertTrue(act(p, "build") && s.stage == 2 && LudusRules.cells(2) == 5, "cannot build");
            // ---- a captive from his city
            colony = Integrations.colonies().createColonyForTest(level, mid, p, "Castra Lentuli");
            CaptiveProbe.hold(level, colony, "Ambiorix", "gallic", "soldurii", "x", 30, false);
            helper.assertTrue(act(p, "captive " + colony + " " + CaptiveState.get(level).of(colony).getFirst().id()) && CaptiveState.get(level).of(colony).isEmpty(), "the captive stays where he is");
            var gaul = s.men.getLast();
            helper.assertTrue(gaul.name.equals("Ambiorix") && gaul.from.equals("gallic") && gaul.skill[0] > 20, "who is that? " + gaul.name + " " + gaul.from + " " + gaul.skill[0]);
            // ---- practice: what he practises grows most, and it costs
            long day = DiplomacyService.day(level);
            helper.assertTrue(act(p, "craft " + gaul.id + " 2") && gaul.craft == LudusRules.Craft.SHOW, "he does not listen");
            double[] was = gaul.skill.clone();
            s.chest = 500;
            for (int k = 1; k <= 3; k++) LudusConsole.day(level, p, day + k, false);
            helper.assertTrue(gaul.skill[2] - was[2] > 2 * (gaul.skill[0] - was[0]) && gaul.skill[0] > was[0] && s.chest < 500, "practice: " + java.util.Arrays.toString(was) + " " + java.util.Arrays.toString(gaul.skill) + ", chest " + s.chest);
            // ---- without money they learn little
            s.chest = 0;
            p.getInventory().clearContent();
            was = gaul.skill.clone();
            LudusConsole.day(level, p, day + 4, false);
            helper.assertTrue(gaul.skill[2] - was[2] < 2, "hungry men learn as well as others");
            // ---- the public games, while nobody was there
            for (var x : s.men) { x.hurt = 0; x.fought = -99; }
            LudusConsole.day(level, p, day + 5, true);
            long fought = s.men.stream().filter(x -> x.wins + x.losses > 0).count();
            helper.assertTrue(fought == 2 && s.chest > 0, fought + " have fought, chest " + s.chest);
            LudusConsole.day(level, p, day + 5, true);
            helper.assertTrue(s.men.stream().mapToInt(x -> x.wins + x.losses).sum() == 2, "the same games twice");
            // ---- what is written down
            var copy = LudusState.load(LudusState.get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess()).of(p.getUUID());
            var c = copy.man(gaul.id);
            helper.assertTrue(copy.stage == 2 && copy.men.size() == s.men.size() && c.name.equals("Ambiorix") && c.skill[2] == gaul.skill[2] && c.craft == gaul.craft && copy.offers.size() == s.offers.size()
                    && copy.offers.getFirst().foes.equals(s.offers.getFirst().foes) && copy.chest == s.chest, "forgotten when the game is saved");
            // ---- fights need the Colosseum
            helper.assertTrue(!act(p, "fight " + s.offers.getFirst().id + " " + gaul.id), "a fight without a Colosseum");
            // ---- the wooden sword
            for (var x : s.men) { x.hurt = 0; x.wins = 0; x.fame = 10; }
            helper.assertTrue(!act(p, "free " + gaul.id + " home"), "freedom for nothing");
            int people = m.favour(Party.POPULARES);
            gaul.wins = 5;
            gaul.fame = 40;
            helper.assertTrue(act(p, "free " + gaul.id + " teacher") && s.teacher.equals("Ambiorix") && s.lessons > 0.4 && s.man(gaul.id) == null && m.favour(Party.POPULARES) > people && s.freed == 1, "no teacher");
            var guard = s.men.getFirst();
            guard.wins = 6;
            RetinueState.get(level.getServer());
            helper.assertTrue(!RetinueService.hasFreed(p), "somebody is with him already");
            boolean sworn = act(p, "free " + guard.id + " guard");
            var hero = RetinueState.get(level.getServer()).of(p.getUUID(), "rudiarius");
            helper.assertTrue(sworn && RetinueService.hasFreed(p) && hero.past.equals(guard.name) && hero.name.equals(io.github.iixtapout.rebuildrome.retinue.Legend.in("rudiarius", guard.kind).called), "no bodyguard");
            var next = s.men.getFirst();
            next.wins = 6;
            helper.assertTrue(!act(p, "free " + next.id + " guard") && s.man(next.id) != null, "two of them");
            // ---- the people want to see one free
            next.fame = 80;
            helper.assertTrue(LudusService.star(p) == next, "nobody is known");
            AffairService.begin(p, Affair.STAR);
            int size = s.men.size();
            helper.assertTrue(AffairService.decide(p, "sell") && s.men.size() == size - 1 && s.man(next.id) == null, "he is still there");
            // ---- switched off
            RRConfig.ROME_LUDUS.set(false);
            helper.assertTrue(!act(p, "collect") && LudusService.companions(p).isEmpty(), "works although it is switched off");
        } finally {
            RRConfig.ROME_LUDUS.set(true);
            if (colony >= 0) Integrations.colonies().deleteColonyForTest(level, colony);
            LudusConsole.school(p).men.clear();
            LudusConsole.school(p).stage = 0;
            var c = RetinueState.get(level.getServer()).of(p.getUUID(), "rudiarius");
            if (c != null && c.live != null && level.getEntity(c.live) != null) level.getEntity(c.live).discard();
            CivilGameTests.end(level, p, rome, before);
        }
        helper.succeed();
    }

    /** All kinds, words and pieces there are. */
    @GameTest(template = "empty", batch = "ludus")
    public static void monuments_have_words_and_stones(GameTestHelper helper) {
        for (TraceRules.Work w : TraceRules.Work.values()) {
            helper.assertTrue(io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.exists("rebuildrome/rome/via/" + w.piece + ".blueprint"), "no stones for " + w);
            for (String lang : new String[]{"de_de", "en_us"}) {
                String all;
                try (var in = LudusGameTests.class.getResourceAsStream("/assets/rebuildrome/lang/" + lang + ".json")) { all = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); }
                catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
                for (String k : new String[]{"work." + w.id(), "work." + w.id() + ".hint", "work." + w.id() + ".gives", "effect." + w.id(), "talk." + w.id() + ".0", "talk." + w.id() + ".1", "needs.office." + w.office})
                    helper.assertTrue(all.contains("\"rebuildrome.trace." + k + "\""), lang + ": no text " + k);
            }
        }
        helper.succeed();
    }
}
