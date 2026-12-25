package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.rome.affairs.Affair;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairState;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules.Side;
import io.github.iixtapout.rebuildrome.rome.civil.CivilService;
import io.github.iixtapout.rebuildrome.rome.civil.CivilState;
import io.github.iixtapout.rebuildrome.rome.civil.CivilConsole;
import io.github.iixtapout.rebuildrome.rome.civil.General;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.senate.Rubicon;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Random;

/** The civil war: letters and promises, the war as numbers, a battle in the field, the cares of an emperor. The fight for the city itself: {@link RomeWar}. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CivilGameTests {
    private CivilGameTests() {}

    static ServerPlayer player(ServerLevel level, String name) {
        ServerPlayer p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
        p.getInventory().clearContent();
        for (int k = 0; k < 30; k++) p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 64));
        return p;
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "civil")
    public static void generals_choose_and_emperors_worry(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(level, "Crassus");
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid.offset(1500, 0, 0));
        String own = DiplomacyService.playerFaction(p).orElseThrow();
        var m = SenateService.member(p);
        Random rnd = new Random(5);
        try {
            CivilState.get(level).forget(p.getUUID());
            var w = CivilService.war(p);
            m.met = true;
            m.office = Office.QUAESTOR.ordinal();
            for (int i = 0; i < 3; i++) m.favour[i] = 0;
            FigureService.guest(p).rival = Figure.GALLUS;
            // ---- a quaestor does not write to generals
            helper.assertTrue(CivilService.open(p) && !act(p, "gift labienus") && !act(p, "promise labienus"), "a quaestor writes to generals");
            m.office = Office.CONSUL.ordinal();
            int coins = coins(p);
            helper.assertTrue(act(p, "gift labienus") && coins(p) < coins && !act(p, "gift labienus"), "no present, or two at once");
            helper.assertTrue(act(p, "promise labienus") && !act(p, "promise labienus") && w.tie(General.LABIENUS).promised, "no promise");
            FigureService.guest(p).tie(Figure.VARRO).regard = 80;
            helper.assertTrue(side(p, General.VARRO) == Side.YOURS && side(p, General.LABIENUS) == Side.WAITS, "varro " + side(p, General.VARRO) + ", labienus " + side(p, General.LABIENUS));
            // ---- the senate sees the army; he refuses
            AffairService.begin(p, Affair.ULTIMATUM);
            helper.assertTrue(AffairService.decide(p, "refuse"), "cannot refuse");
            helper.assertTrue(m.crossed && w.on && w.army != null && w.army.men >= 12 && w.army.captain != General.VARRO && DiplomacyState.get(level).relation(own, rome.factionId()).war(), "no war");
            helper.assertTrue(Math.hypot(w.army.at.getX() - rome.center().getX(), w.army.at.getZ() - rome.center().getZ()) > 150, "the army stands in the city");
            // ---- what has been written down
            CivilState copy = CivilState.load(CivilState.get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            var c = copy.of(p.getUUID());
            helper.assertTrue(c.on && c.army.captain == w.army.captain && c.army.men == w.army.men && c.tie(General.LABIENUS).promised && c.tie(General.VARRO).known == Side.YOURS, "forgotten when the game is saved");
            // ---- won battles move those who wait
            double lean = CivilConsole.lean(p, General.CAECINA);
            CivilService.march(level, rome, -77, true);                                         // somebody else's city
            helper.assertTrue(w.won == 0, "a victory of others counts");
            CivilConsole.won(p);
            helper.assertTrue(w.won == 1 && CivilConsole.lean(p, General.CAECINA) > lean + 15, "nobody is impressed");
            CivilConsole.lost(p);
            CivilConsole.lost(p);
            CivilConsole.lost(p);
            helper.assertTrue(CivilService.mercy(p, Rubicon.MERCY) == Rubicon.MERCY / 2, "no cheaper peace after three lost battles");
            // ---- mercy
            SenateService.act(p, "rubicon");
            helper.assertTrue(!m.crossed && !w.on && w.army == null && m.office == Office.QUAESTOR.ordinal() && !w.tie(General.LABIENUS).promised, "no peace");
            // ---- once more, and this time he wins
            m.office = Office.CONSUL.ordinal();
            for (General g : General.values()) w.tie(g).own = 0;
            act(p, "promise ventidius");
            act(p, "promise caecina");
            SenateService.act(p, "rubicon");
            helper.assertTrue(w.on && w.army != null, "no second war");
            CivilConsole.crown(level, p, rome);
            helper.assertTrue(m.emperor && !w.on && w.army == null && own.equals(rome.factionId()) && w.tie(General.VENTIDIUS).due > 0, "no emperor");
            helper.assertTrue(AffairState.get(level).of(p.getUUID()).now == Affair.VICTORY && AffairService.decide(p, "lists") && w.lists, "no decision about the defeated");
            // ---- a day of rule
            DiplomacyState.get(level).takeTribute(own);
            int people = m.favour(Party.POPULARES);
            helper.assertTrue(act(p, "tax 2") && act(p, "dole 2") && act(p, "pay 0") && w.tax == 2 && w.dole == 2 && w.pay == 0, "nobody listens to the emperor");
            RRConfig.CIVIL_USURPERS.set(0.0);
            long day = DiplomacyService.day(level);
            for (int k = 1; k <= 4; k++) CivilConsole.day(level, p, day, rnd);
            helper.assertTrue(DiplomacyState.get(level).tribute(own) == 4 * (CivilRules.TAX[2] - CivilRules.SPENT[2] - CivilRules.SPENT[1]), "taxes: " + DiplomacyState.get(level).tribute(own));
            helper.assertTrue(m.favour(Party.POPULARES) >= people, "grain for nothing: " + people + " -> " + m.favour(Party.POPULARES));
            helper.assertTrue(act(p, "keep caecina") && w.tie(General.CAECINA).kept && !act(p, "keep caecina"), "cannot keep his word");
            // ---- a broken promise
            double loyal = w.tie(General.VENTIDIUS).own;
            CivilConsole.day(level, p, w.tie(General.VENTIDIUS).due + 1, rnd);
            helper.assertTrue(!w.tie(General.VENTIDIUS).promised && w.tie(General.VENTIDIUS).own < loyal - 50, "he forgives everything");
            // ---- and what comes of it
            CivilConsole.rise(level, p, General.VENTIDIUS, day);
            helper.assertTrue(w.army != null && !w.army.faction.isEmpty() && DiplomacyState.get(level).relation(own, w.army.faction).war() && !act(p, "gift ventidius"), "no usurper");
            CivilConsole.day(level, p, day + CivilRules.PATIENCE, rnd);
            helper.assertTrue(w.army.near, "he never comes");
            DiplomacyState.get(level).takeTribute(own);
            DiplomacyState.get(level).addTribute(own, 100);
            CivilConsole.day(level, p, day + CivilRules.PATIENCE + 1, rnd);
            helper.assertTrue(DiplomacyState.get(level).tribute(own) < 100, "taxes come in through a siege");
            CivilService.open(p);
        } finally {
            RRConfig.CIVIL_USURPERS.set(1.0);
            end(level, p, rome, before);
        }
        helper.succeed();
    }

    /** An army draws up when he comes near, his friends join him, and it breaks when enough have fallen. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "civilfield")
    public static void a_battle_before_rome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(level, "Sulla");
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        CityGameTests.force(level, mid, 144, 0, true);
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid.offset(1500, 0, 0));
        var m = SenateService.member(p);
        CivilState.get(level).forget(p.getUUID());
        var w = CivilService.war(p);
        m.met = true;
        m.office = Office.CONSUL.ordinal();
        FigureService.guest(p).rival = Figure.GALLUS;
        w.tie(General.VENTIDIUS).own = 60;
        w.tie(General.CAECINA).own = 80;
        int[] step = {0}, men = {0, 0};
        helper.succeedWhen(() -> {
            if (step[0] == 0) {
                SenateService.act(p, "rubicon");
                helper.assertTrue(w.army != null, "no army");
                w.army.at = mid;
                CivilService.observer = p;
                p.moveTo(mid.getX() + 60.5, mid.getY(), mid.getZ() + 0.5);
                step[0] = 1;
            }
            if (step[0] == 1) {
                helper.assertTrue(w.army.here && w.came != 0, "nobody there");
                men[0] = w.army.soldiers.size();
                men[1] = w.allies.size();
                helper.assertTrue(men[0] >= 12 && men[1] >= 8, "army " + men[0] + ", friends " + men[1]);
                long high = w.army.soldiers.stream().map(level::getEntity).filter(e -> e != null && Math.abs(e.getY() - mid.getY()) > 6).count();
                helper.assertTrue(high == 0, high + " men stand somewhere else");
                boolean named = w.army.leader != null && level.getEntity(w.army.leader) instanceof Mob q && q.getMaxHealth() >= 80;
                helper.assertTrue(named, "nobody leads them");
                int k = 0;
                for (var u : java.util.List.copyOf(w.army.soldiers)) if (level.getEntity(u) instanceof Mob q && k++ < men[0] * 8 / 10) q.kill();
                step[0] = 2;
            }
            if (step[0] == 2) {
                helper.assertTrue(w.army == null, "it does not break: " + (w.army == null ? 0 : w.army.soldiers.size()));
                helper.assertTrue(w.won == 1 && w.on && w.section == 0 && w.allies.isEmpty(), "no victory");
                RebuildRome.LOGGER.info("[Civil] field battle: {} against {} friends of the player, camp left: {}", men[0], men[1], CivilState.get(level).left.size());
                step[0] = 3;
            }
            CityGameTests.force(level, mid, 144, 0, false);
            end(level, p, rome, before);
        });
    }

    /** Whoever burns the note is visited at night. */
    @GameTest(template = "empty", timeoutTicks = 1600, batch = "civilnight")
    public static void murderers_come_at_night(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(level, "Caesar");
        BlockPos mid = helper.absolutePos(new BlockPos(22, 1, 22));
        CityGameTests.force(level, mid, 80, 0, true);
        CapitalState.Capital before = CapitalState.get(level).of("roman");
        SettlementState rome = SenateGameTests.rome(level, mid.offset(1500, 0, 0));
        long time = level.getDayTime();
        var w = CivilService.war(p);
        int[] step = {0};
        helper.succeedWhen(() -> {
            if (step[0] == 0) {
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
                level.setDayTime(time / 24000 * 24000 + 14500);
                SenateService.member(p).emperor = true;
                AffairService.begin(p, Affair.CONSPIRACY);
                helper.assertTrue(AffairService.decide(p, "nothing") && w.daggers > 0, "nobody is on his way");
                w.night = 0;
                CivilService.observer = p;
                step[0] = 1;
            }
            if (step[0] == 1) {
                helper.assertTrue(!w.murderers.isEmpty(), "they do not come");
                RebuildRome.LOGGER.info("[Civil] {} murderers", w.murderers.size());
                for (var u : java.util.List.copyOf(w.murderers)) if (level.getEntity(u) instanceof Mob q) q.kill();
                step[0] = 2;
            }
            helper.assertTrue(w.murderers.isEmpty() && w.daggers == 0, "still there");
            level.setDayTime(time);
            CityGameTests.force(level, mid, 80, 0, false);
            end(level, p, rome, before);
        });
    }

    static void end(ServerLevel level, ServerPlayer p, SettlementState rome, CapitalState.Capital before) {
        CivilService.observer = null;
        CivilConsole.stop(level, p);
        CivilState.get(level).forget(p.getUUID());
        var m = SenateService.member(p);
        m.crossed = m.emperor = false;
        m.office = 0;
        AffairState.get(level).of(p.getUUID()).now = null;
        SettlementManager.get(level).remove(rome.id());
        if (before != null) CapitalState.get(level).put(before); else CapitalState.get(level).remove("roman");
        p.getInventory().clearContent();
    }

    private static Side side(ServerPlayer p, General g) { return CivilRules.side(CivilConsole.lean(p, g)); }

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    private static boolean act(ServerPlayer p, String s) { return CivilService.act(p, ("civil " + s).split(" ")); }
}
