package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.tactics.BattleMind;
import io.github.iixtapout.rebuildrome.military.tactics.Formation;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.FormationState;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsAI;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** The wedge attacks, rallies and cuts its way out by itself; groups obey on their own; "hold" is never disobeyed. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WedgeGameTests {
    private WedgeGameTests() {}

    private record Field(ServerPlayer player, String rome, String gauls) {}

    private static Field field(GameTestHelper h, String name, double z) { return field(h, name, z, FakePlayerFactory.getMinecraft(h.getLevel())); }

    private static Field field(GameTestHelper h, String name, double z, ServerPlayer player) {
        TacticsGameTests.floor(h);
        Vec3 at = h.absoluteVec(new Vec3(22, 1, z));
        player.moveTo(at.x, at.y, at.z, 0, 0);
        FactionAccess fa = Integrations.factions();
        String rome = fa.createAiFaction("Keil Rom " + name, "roman").orElseThrow(), gauls = fa.createAiFaction("Keil Feind " + name, "gallic").orElseThrow();
        fa.setRelation(rome, gauls, FactionAccess.Relation.ENEMY);
        return new Field(player, rome, gauls);
    }

    private static List<Mob> own(GameTestHelper h, Field f, int x, int z, Object... units) {
        List<Mob> men = TacticsGameTests.troop(h, "roman", f.rome, x, z, units);
        for (Mob m : men) {
            h.assertTrue(Integrations.units().hire(m, f.player), "not hired");
            Integrations.factions().assignToFaction(m, f.rome);
            if (TacticsGameTests.rider(m) && !m.isPassenger()) TacticsGameTests.horse(h, m);
        }
        return men;
    }

    private static void clear(GameTestHelper h, List<Mob> a, List<Mob> b) {
        for (var side : List.of(a, b)) for (Mob m : side) { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); }
        for (boolean riders : new boolean[]{false, true}) {
            Formation f = FormationState.get(h.getLevel()).ownedBy(FakePlayerFactory.getMinecraft(h.getLevel()).getUUID(), riders);
            if (f != null) FormationService.dissolve(h.getLevel(), f);
        }
    }

    private static long alive(List<Mob> men) { return men.stream().filter(Mob::isAlive).count(); }

    /** Runs a battle and hands on the acts the leader went through; the verdict is empty if {@code after} had nothing to complain about. */
    /** How close the men have come to their commander since they were driven off. */
    private static double back;

    private static void battle(GameTestHelper h, String[] verdict, Field f, List<Mob> men, List<Mob> foes, boolean riders, int most, java.util.function.Consumer<Set<BattleMind.Act>> after) {
        Set<BattleMind.Act> seen = EnumSet.noneOf(BattleMind.Act.class);
        StringBuilder log = new StringBuilder();
        BattleMind.Act[] last = {null};
        long start = h.getTick();
        back = Double.MAX_VALUE;
        TacticsGameTests.loop(() -> {
            if (seen.contains(BattleMind.Act.RETREAT)) back = Math.min(back, men.stream().filter(Mob::isAlive).mapToDouble(m -> m.distanceTo(f.player)).average().orElse(Double.MAX_VALUE));
            Formation x = FormationState.get(h.getLevel()).ownedBy(f.player.getUUID(), riders);
            if (x != null && x.mode == Formation.Mode.ATTACK && x.act() != last[0]) {
                last[0] = x.act();
                seen.add(x.act());
                log.append(String.format(java.util.Locale.ROOT, "%s@%d(%d:%d) ", x.act().id(), h.getTick() - start, alive(men), alive(foes)));
            }
            if (alive(men) > 0 && alive(foes) > 0 && h.getTick() - start < most) return false;
            RebuildRome.LOGGER.info("[Wedge] {} left {} : {} after {} ticks | {}", riders ? "riders" : "foot", alive(men), alive(foes), h.getTick() - start, log);
            try {
                after.accept(seen);
                verdict[0] = "";
            } catch (net.minecraft.gametest.framework.GameTestAssertException e) {
                verdict[0] = e.getMessage();                           // only the sequence of the test may end it
            }
            return true;
        });
    }

    @GameTest(template = "empty", timeoutTicks = 3000, batch = "wedge_attack")
    public static void the_wedge_breaks_the_line_and_comes_again(GameTestHelper h) {
        String[] verdict = {null};
        Field f = field(h, "a", 6);
        List<Mob> men = own(h, f, 16, 3, "principes", 9, "centurio", 1);
        h.startSequence().thenIdle(10).thenExecute(() -> h.assertTrue(TacticsOrders.order(f.player, "wedge") == 10, "no wedge")).thenIdle(60).thenExecute(() -> {
            List<Mob> foes = TacticsGameTests.troop(h, "gallic", f.gauls, 17, 34, "warrior", 9);
            battle(h, verdict, f, men, foes, false, 1500, seen -> {
                boolean won = alive(foes) <= 2 && alive(men) >= 4;
                clear(h, men, foes);
                h.assertTrue(seen.contains(BattleMind.Act.CLOSE) && seen.contains(BattleMind.Act.THROUGH), "it did not attack: " + seen);
                h.assertTrue(won, "ten legionaries in a wedge lost against nine warriors");
            });
        }).thenWaitUntil(() -> h.assertTrue(verdict[0] != null, "the fight goes on")).thenExecute(() -> h.assertTrue(verdict[0].isEmpty(), verdict[0])).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 3000, batch = "wedge_ring")
    public static void a_surrounded_wedge_cuts_its_way_out(GameTestHelper h) { ring(h, "b", false); }

    /** The only gap in the ring leads against a wall: they must not stand in front of it until everybody has caught up. */
    @GameTest(template = "empty", timeoutTicks = 3000, batch = "wedge_wall")
    public static void a_wall_does_not_hold_up_the_way_out(GameTestHelper h) { ring(h, "w", true); }

    private static void ring(GameTestHelper h, String name, boolean wall) {
        String[] verdict = {null};
        var there = new PlayerBalanceTests.Duelist(h.getLevel());          // a commander who is really in the world: they come back to him
        Field f = field(h, name, 5, there);
        h.getLevel().addNewPlayer(there);
        List<Mob> men = own(h, f, 18, 16, "principes", 8);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            Vec3 mid = h.absoluteVec(new Vec3(22, 1, 24));
            h.assertTrue(TacticsOrders.order(f.player, "wedge", mid, 0) == 8, "no wedge");
        }).thenIdle(60).thenExecute(() -> {
            List<Mob> foes = new ArrayList<>(TacticsGameTests.troop(h, "gallic", f.gauls, 12, 33, "warrior", 16));
            for (int i = 0; i < foes.size(); i++) {
                double a = wall ? Math.PI * (0.7 + 1.6 * i / (foes.size() - 1)) : Math.PI * 2 * i / foes.size();       // with a wall: open to the south
                Vec3 p = h.absoluteVec(new Vec3(22 + Math.cos(a) * 8, 1, 23 + Math.sin(a) * 8));
                foes.get(i).moveTo(p.x, p.y, p.z);
            }
            if (wall) for (int x = 0; x < 45; x++) for (int y = 1; y < 5; y++) h.setBlock(new net.minecraft.core.BlockPos(x, y, 35), net.minecraft.world.level.block.Blocks.STONE_BRICKS);
            battle(h, verdict, f, men, foes, false, 560, seen -> {
                RebuildRome.LOGGER.info("[Wedge] {} survivors, they came within {} blocks of the commander", alive(men), (int) back);
                if (wall) for (int x = 0; x < 45; x++) for (int y = 1; y < 5; y++) h.setBlock(new net.minecraft.core.BlockPos(x, y, 35), net.minecraft.world.level.block.Blocks.AIR);
                clear(h, men, foes);
                h.getLevel().removePlayerImmediately(there, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                h.assertTrue(seen.contains(BattleMind.Act.RETREAT), "it stayed in the ring: " + seen);
                h.assertTrue(back < 9, "they did not come back: " + back);
            });
        }).thenWaitUntil(() -> h.assertTrue(verdict[0] != null, "the fight goes on")).thenExecute(() -> h.assertTrue(verdict[0].isEmpty(), verdict[0])).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 3000, batch = "wedge_riders")
    public static void a_squadron_rides_down_archers(GameTestHelper h) {
        String[] verdict = {null};
        Field f = field(h, "c", 5);
        List<Mob> men = own(h, f, 14, 3, "equites", 7, "sagittarii", 3);
        List<Mob> riders = men.stream().filter(TacticsGameTests::rider).toList(), bows = men.stream().filter(m -> !TacticsGameTests.rider(m)).toList();
        h.startSequence().thenIdle(20).thenExecute(() -> {
            TacticsOrders.order(f.player, "shooters/hold");
            h.assertTrue(TacticsOrders.order(f.player, "riders/wedge") == 7, "no squadron");
        }).thenIdle(100).thenExecute(() -> {
            Formation x = FormationState.get(h.getLevel()).ownedBy(f.player.getUUID(), true);
            h.assertTrue(x != null && x.cohesion() > 0.7, "squadron not formed: " + (x == null ? "none" : x.cohesion()));
            List<Vec3> stood = bows.stream().map(Mob::position).toList();
            List<Mob> foes = TacticsGameTests.troop(h, "gallic", f.gauls, 16, 34, "slinger", 9);
            // Hold means: do not go after the enemy. Once a foe is upon an archer he may step back from him, that is not disobedience.
            double[] strayed = {0};
            Set<Mob> pressed = new java.util.HashSet<>();
            TacticsGameTests.loop(() -> {
                for (int i = 0; i < bows.size(); i++) {
                    Mob bow = bows.get(i);
                    if (!bow.isAlive() || pressed.contains(bow)) continue;
                    if (foes.stream().anyMatch(e -> e.isAlive() && e.distanceTo(bow) < 9)) pressed.add(bow);
                    else strayed[0] = Math.max(strayed[0], bow.position().distanceTo(stood.get(i)));
                }
                return verdict[0] != null;
            });
            battle(h, verdict, f, riders, foes, true, 1200, seen -> {
                double moved = strayed[0];
                long left = alive(foes), own = alive(riders);
                clear(h, men, foes);
                RebuildRome.LOGGER.info("[Wedge] archers on hold moved {} blocks before anybody came near", String.format(java.util.Locale.ROOT, "%.1f", moved));
                h.assertTrue(seen.contains(BattleMind.Act.THROUGH), "no charge: " + seen);
                h.assertTrue(left <= 2 && own >= 4, "riders " + own + " slingers " + left);
                h.assertTrue(moved < 6, "the archers were told to hold but went " + moved);
            });
        }).thenWaitUntil(() -> h.assertTrue(verdict[0] != null, "the fight goes on")).thenExecute(() -> h.assertTrue(verdict[0].isEmpty(), verdict[0])).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "wedge_hold")
    public static void hold_means_hold_and_an_advance_attacks(GameTestHelper h) {
        Field f = field(h, "d", 6);
        List<Mob> men = own(h, f, 17, 3, "hastati", 10);
        List<Mob>[] foes = new List[]{List.of()};
        Vec3[] stood = new Vec3[1];
        h.startSequence().thenIdle(10).thenExecute(() -> TacticsOrders.order(f.player, "shieldwall")).thenIdle(80).thenExecute(() -> {
            foes[0] = TacticsGameTests.troop(h, "gallic", f.gauls, 17, 24, "warrior", 4);
            foes[0].forEach(m -> { m.setNoAi(true); m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); m.setHealth(400); });
            Formation x = FormationState.get(h.getLevel()).ownedBy(f.player.getUUID());
            stood[0] = new Vec3(x.x, x.y, x.z);
        }).thenIdle(160).thenExecute(() -> {
            Formation x = FormationState.get(h.getLevel()).ownedBy(f.player.getUUID());
            double went = Math.hypot(x.x - stood[0].x, x.z - stood[0].z);
            h.assertTrue(went < 1.5, "told to hold, went " + went);
            Vec3 to = h.absoluteVec(new Vec3(22, 1, 38));
            x.march(to.x, to.y, to.z);
        }).thenWaitUntil(() -> h.assertTrue(foes[0].stream().anyMatch(m -> m.getHealth() < 380), "the advance passes the enemy by")).thenExecute(() -> clear(h, men, foes[0])).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "wedge_roof")
    public static void the_wall_closes_its_roof_under_arrows(GameTestHelper h) {
        Field f = field(h, "e", 6);
        List<Mob> men = own(h, f, 17, 3, "principes", 10);
        List<Mob>[] foes = new List[]{List.of()};
        h.startSequence().thenIdle(10).thenExecute(() -> TacticsOrders.order(f.player, "shieldwall")).thenIdle(80)
                .thenExecute(() -> foes[0] = TacticsGameTests.troop(h, "scythian", f.gauls, 16, 34, "archer", 9))
                .thenWaitUntil(() -> { Formation x = FormationState.get(h.getLevel()).ownedBy(f.player.getUUID()); h.assertTrue(x != null && x.tactic == Tactic.TESTUDO, "still a shield wall"); })
                .thenExecute(() -> { RebuildRome.LOGGER.info("[Wedge] roof closed after {} ticks", h.getTick()); clear(h, men, foes[0]); }).thenSucceed();
    }

    static { TacticsAI.enabled = true; }
}
