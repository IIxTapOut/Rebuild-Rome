package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.elephant.ElephantRules;
import io.github.iixtapout.rebuildrome.military.elephant.WarElephants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** War elephants: orders, charge, shying horses, panic, and an animal without its mahout. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ElephantGameTests {
    private ElephantGameTests() {}

    private static Mob beast(GameTestHelper h, Mob rider) {
        h.assertTrue(rider.getVehicle() instanceof Mob b && WarElephants.is(b), "the mahout has no elephant");
        return (Mob) rider.getVehicle();
    }

    private static String[] sides(GameTestHelper h, String name) {
        TacticsGameTests.floor(h);
        FactionAccess fa = Integrations.factions();
        String punic = fa.createAiFaction("Elefant " + name, "carthaginian").orElseThrow(), rome = fa.createAiFaction("Elefant Rom " + name, "roman").orElseThrow();
        fa.setRelation(punic, rome, FactionAccess.Relation.ENEMY);
        return new String[]{punic, rome};
    }

    private static void clear(List<Mob> a, List<Mob> b, Mob... more) {
        for (var side : List.of(a, b, List.of(more))) for (Mob m : side) { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); }
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "elephant_orders")
    public static void the_elephant_goes_where_its_mahout_is_sent(GameTestHelper h) {
        TacticsGameTests.floor(h);
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        List<Mob> men = TacticsGameTests.troop(h, "carthaginian", null, 8, 8, "war_elephant", 1);
        Integrations.units().hire(men.get(0), player);
        Mob beast = beast(h, men.get(0));
        BlockPos post = h.absolutePos(new BlockPos(34, 1, 34));
        float[] hp = {beast.getMaxHealth()};
        h.startSequence().thenIdle(20).thenExecute(() -> Integrations.units().holdPosition(men.get(0), post))
                .thenWaitUntil(() -> h.assertTrue(beast.position().distanceTo(Vec3.atBottomCenterOf(post)) < 5, "still " + (int) beast.position().distanceTo(Vec3.atBottomCenterOf(post)) + " blocks away"))
                .thenExecute(() -> {
                    RebuildRome.LOGGER.info("[Elephant] at its post after {} ticks, health {}, size {}", h.getTick(), hp[0], beast.getBbWidth());
                    h.assertTrue(hp[0] == ElephantRules.HEALTH, "health " + hp[0]);
                    clear(men, List.of());
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "elephant_charge")
    public static void the_elephant_charges_and_tramples(GameTestHelper h) {
        String[] f = sides(h, "a");
        List<Mob> punic = TacticsGameTests.troop(h, "carthaginian", f[0], 21, 6, "war_elephant", 1), romans = TacticsGameTests.troop(h, "roman", f[1], 17, 34, "hastati", 5);
        Mob beast = beast(h, punic.get(0));
        int[] done = {0, 0};
        long[] fell = {0};
        TacticsGameTests.loop(() -> {
            int[] r = WarElephants.report(beast);
            done[0] = Math.max(done[0], r[0]);
            done[1] = Math.max(done[1], r[1]);
            fell[0] = romans.stream().filter(m -> !m.isAlive()).count();
            return beast.isRemoved() || !beast.isAlive();
        });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(fell[0] >= 3 || !beast.isAlive(), "the fight goes on: " + fell[0] + " down, trunk " + done[0] + ", trampled " + done[1]))
                .thenExecute(() -> {
                    RebuildRome.LOGGER.info("[Elephant] {} of 5 hastati down after {} ticks; {} blows with the trunk, {} men trampled, health {}", fell[0], h.getTick(), done[0], done[1], beast.getHealth());
                    clear(punic, romans, beast);
                    h.assertTrue(done[0] > 0 && done[1] > 0, "trunk " + done[0] + ", trampled " + done[1]);
                    h.assertTrue(fell[0] >= 3, "five hastati are too many for one elephant");
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "elephant_panic")
    public static void fire_makes_it_bolt_and_a_lost_one_can_be_caught(GameTestHelper h) {
        String[] f = sides(h, "b");
        List<Mob> punic = TacticsGameTests.troop(h, "carthaginian", f[0], 21, 20, "war_elephant", 1);
        Mob rider = punic.get(0), beast = beast(h, rider);
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        Vec3[] was = {null};
        h.startSequence().thenIdle(20).thenExecute(() -> { was[0] = beast.position(); beast.igniteForSeconds(4); }).thenIdle(60).thenExecute(() -> {
            double ran = beast.position().distanceTo(was[0]);
            RebuildRome.LOGGER.info("[Elephant] on fire: ran {} blocks in 3 s", String.format(java.util.Locale.ROOT, "%.1f", ran));
            h.assertTrue(ran > 5, "it does not care about fire: " + ran);
            beast.clearFire();
            rider.kill();
        }).thenIdle(20).thenExecute(() -> {
            touch(player, beast);
            h.assertFalse(((TamableAnimal) beast).isTame(), "caught in the middle of its panic");
        }).thenIdle(560).thenExecute(() -> {
            h.assertTrue(beast.isAlive() && !beast.isVehicle(), "gone");
            touch(player, beast);
            h.assertTrue(player.getUUID().equals(((TamableAnimal) beast).getOwnerUUID()) && !WarElephants.is(beast), "not caught");
            clear(List.of(), List.of(), beast);
        }).thenSucceed();
    }

    private static void touch(net.minecraft.server.level.ServerPlayer player, Mob beast) {
        player.setPos(beast.position());
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, beast));
    }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "elephant_horses")
    public static void horses_shy_at_elephants(GameTestHelper h) {
        String[] f = sides(h, "c");
        List<Mob> punic = TacticsGameTests.troop(h, "carthaginian", f[0], 21, 6, "war_elephant", 1), romans = TacticsGameTests.troop(h, "roman", f[1], 18, 34, "equites", 4);
        for (Mob m : romans) TacticsGameTests.horse(h, m);
        Mob beast = beast(h, punic.get(0));
        double[] nearest = {99};
        int[] close = {0, 0};
        TacticsGameTests.loop(() -> {
            if (beast.isRemoved() || !beast.isAlive()) return true;
            for (Mob m : romans) if (m.isAlive()) { double d = m.distanceTo(beast); nearest[0] = Math.min(nearest[0], d); close[1]++; if (d < 5) close[0]++; }
            return false;
        });
        h.startSequence().thenIdle(700).thenExecute(() -> {
            RebuildRome.LOGGER.info("[Elephant] riders: nearest {}, {} % of the time within 5 blocks; {} of 4 left, elephant {}", String.format(java.util.Locale.ROOT, "%.1f", nearest[0]),
                    100 * close[0] / Math.max(1, close[1]), romans.stream().filter(Mob::isAlive).count(), beast.getHealth());
            clear(punic, romans, beast);
            h.assertTrue(close[0] * 2 < close[1], "the horses do not shy");
        }).thenSucceed();
    }
}
