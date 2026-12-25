package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.raid.RaidState;
import io.github.iixtapout.rebuildrome.rome.affairs.Affair;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairState;
import io.github.iixtapout.rebuildrome.rome.affairs.Option;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.skill.Deeds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The people of Rome and what happens there: gifts, votes, debts, the rival, and every way out of every affair. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FigureGameTests {
    private FigureGameTests() {}

    private static void coins(ServerPlayer p, int n) {
        p.getInventory().clearContent();
        for (int left = n; left > 0; left -= 64) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left)));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "figures")
    public static void people_and_affairs_of_rome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("amicus".getBytes()), "Amicus"));
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid);
        SettlementState other = DiplomacyGameTests.settlement(level, "gallic", "Gergovia" + System.nanoTime() % 1000, mid.offset(600, 0, 0), 3);
        int colony = -1;
        int raids = RaidState.get(level).raids().size();
        int wait = io.github.iixtapout.rebuildrome.core.RRConfig.SENATE_WAIT.get();
        try {
            io.github.iixtapout.rebuildrome.core.RRConfig.SENATE_WAIT.set(0);
            helper.assertTrue(FigureService.on(level) && AffairService.on(level), "nobody lives in Rome");
            SenateService.open(p);
            var m = SenateService.member(p);
            String own = DiplomacyService.playerFaction(p).orElseThrow();
            // ---- gifts make friends, once every two days
            p.getAbilities().instabuild = true;                          // nobody has to stand beside him here
            var g = FigureService.guest(p);
            int was = FigureService.regard(p, Figure.RULLUS);
            FigureService.act(p, "rullus", "gift");
            int now = FigureService.regard(p, Figure.RULLUS);
            helper.assertTrue(now >= was + 3 && g.tie(Figure.RULLUS).met, "a gift without thanks: " + was + " -> " + now);
            FigureService.act(p, "rullus", "gift");
            helper.assertTrue(FigureService.regard(p, Figure.RULLUS) == now, "two gifts on one day");
            // ---- the rival comes by himself, stands against him and can be paid off
            g.rival = Figure.VARRO;
            g.power = 50;
            m.standing = 45;
            m.nextVote = 0;
            colony = Integrations.colonies().createColonyForTest(level, mid.offset(14, 0, 14), p, "Colonia Amica");
            io.github.iixtapout.rebuildrome.empire.EmpireState.get(level).setTierOrder(colony, 1);
            SenateService.act(p, "stand");
            helper.assertTrue(m.ballot != null, "no election");
            int plain = SenateService.expected(p), against = FigureService.against(p, m);
            helper.assertTrue(against > 10, "the rival does not stand: " + against);
            g.tie(Figure.GALLUS).regard = 50;
            g.tie(Figure.GALLUS).met = true;
            int friends = SenateService.expected(p);
            helper.assertTrue(friends >= plain + 8, "a friend brings no votes: " + plain + " -> " + friends);
            FigureService.act(p, "gallus", "vote");
            helper.assertTrue(g.sworn.contains(Figure.GALLUS) && SenateService.expected(p) > friends, "he does not keep his word: " + SenateService.expected(p));
            FigureService.act(p, "naso", "speech");
            helper.assertTrue(g.speech > 0, "no speech");
            int held = SenateService.expected(p);
            FigureService.act(p, "varro", "steps");
            helper.assertTrue(g.steps && SenateService.expected(p) == held + against, "he still stands: " + held + " -> " + SenateService.expected(p));
            SenateService.act(p, "vote");
            helper.assertTrue(m.ballot == null && g.sworn.isEmpty() && g.speech == 0 && !g.steps, "words last longer than the vote");
            // ---- a loan has to be paid back, or it grows
            p.getAbilities().instabuild = false;
            coins(p, 0);
            p.getAbilities().instabuild = true;
            FigureService.act(p, "corvus", "loan");
            int debt = g.debt;
            helper.assertTrue(debt > 60 && p.getInventory().countItem(RRRegistries.DENARIUS.get()) > 60, "no loan: " + debt);
            FigureService.act(p, "corvus", "repay");
            helper.assertTrue(g.debt == 0, "still in debt: " + g.debt);
            // ---- every way out of every affair
            p.getAbilities().instabuild = false;
            DiplomacyService.set(level, own, other.factionId(), DiplomacyState.get(level).relation(own, other.factionId()).withFlags(false, false, false).withReputation(-10));
            var desk = AffairState.get(level).of(p.getUUID());
            for (Affair a : Affair.values()) for (Option o : a.options) {
                m.loan = null;
                m.standing = 60;
                g.tie(Figure.GALLUS).regard = 30;
                desk.pledges.clear();
                coins(p, 640);
                for (Option.Line l : o.lines) if (l.kind() == Option.Kind.GOODS) for (int left = l.by(); left > 0; left -= 16) p.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(l.what())), Math.min(16, left)));
                int[] favour = m.favour.clone();
                for (int i = 0; i < 3; i++) m.favour[i] = 0;
                AffairService.begin(p, a);
                helper.assertTrue(desk.now == a && AffairService.waiting(p), a + " does not begin");
                helper.assertTrue(AffairService.open(p), a + " has no page");
                AffairService.decide(p, "nonsense");
                helper.assertTrue(desk.now == a, a + " is over without a decision");
                AffairService.decide(p, o.id);
                helper.assertTrue(desk.now == null, a + "/" + o.id + " cannot be chosen");
                for (Option.Line l : o.lines) switch (l.kind()) {
                    case FAVOUR -> helper.assertTrue(m.favour(SenateRules.Party.valueOf(l.what())) == l.by(), a + "/" + o.id + ": favour " + m.favour(SenateRules.Party.valueOf(l.what())) + " instead of " + l.by());
                    case GOODS -> helper.assertTrue(p.getInventory().countItem(BuiltInRegistries.ITEM.get(ResourceLocation.parse(l.what()))) == 0, a + "/" + o.id + ": the goods are still there");
                    case COST -> helper.assertTrue(p.getInventory().countItem(RRRegistries.DENARIUS.get()) < 640, a + "/" + o.id + " costs nothing");
                    case MONEY -> helper.assertTrue(p.getInventory().countItem(RRRegistries.DENARIUS.get()) > 640, a + "/" + o.id + " brings nothing");
                    case PRICES -> helper.assertTrue(Math.abs(AffairService.prices(level) - 1 - l.by() / 100.0) < 1e-6, "prices " + AffairService.prices(level));
                    case LENT -> helper.assertTrue(m.loan != null && m.loan.of == l.by(), "no legionaries");
                    case FOLLOW -> helper.assertTrue(desk.later.stream().anyMatch(q -> q.affair().name().equals(l.what())), "nothing follows");
                    case RAID -> helper.assertTrue(RaidState.get(level).raids().size() > raids, "no raid");
                    default -> {}
                }
                System.arraycopy(favour, 0, m.favour, 0, 3);
                if (l(o, Option.Kind.DEED)) {                            // a promise, kept
                    helper.assertTrue(desk.pledges.size() == 1, "nothing promised");
                    double standing = m.standing;
                    String deed = o.lines.stream().filter(q -> q.kind() == Option.Kind.DEED).findFirst().orElseThrow().what();
                    if (deed.equals("camps")) Deeds.count(p, deed); else AffairService.deed(p, deed);
                    helper.assertTrue(desk.pledges.isEmpty() && m.standing >= standing + 3, a + " kept for nothing: " + standing + " -> " + m.standing);
                }
            }
            // ---- whoever does not decide gets the last way out
            AffairService.begin(p, Affair.VETERANS);
            helper.assertTrue(desk.now == Affair.VETERANS && desk.until > DiplomacyService.day(level), "no time to think");
            helper.succeed();
        } finally {
            io.github.iixtapout.rebuildrome.core.RRConfig.SENATE_WAIT.set(wait);
            p.getAbilities().instabuild = false;
            p.getInventory().clearContent();
            var desk = AffairState.get(level).of(p.getUUID());
            desk.now = null;
            desk.pledges.clear();
            desk.later.clear();
            for (var r : java.util.List.copyOf(RaidState.get(level).raids())) if (r.attacker.equals(other.id())) RaidState.get(level).remove(r);
            level.getEntitiesOfClass(Mob.class, new AABB(mid).inflate(40), e -> Integrations.units().isOwnedBy(e, p.getUUID())).forEach(Mob::discard);
            SenateState.get(level).forget(p.getUUID());
            SettlementManager.get(level).remove(rome.id());
            SettlementManager.get(level).remove(other.id());
            if (colony >= 0) Integrations.colonies().deleteColonyForTest(level, colony);
            if (before != null) CapitalState.get(level).put(before); else CapitalState.get(level).remove("roman");
        }
    }

    private static boolean l(Option o, Option.Kind k) { return o.lines.stream().anyMatch(q -> q.kind() == k); }
}
