package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.cavalry.RiderService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Riders in battle: circling horse archers, charges that ride through and wheel, horses that are not left behind. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RiderGameTests {

    private static List<Mob> riders(GameTestHelper h, String culture, String faction, int x, int z, String unit, int n) {
        List<Mob> r = TacticsGameTests.troop(h, culture, faction, x, z, unit, n);
        r.forEach(m -> TacticsGameTests.horse(h, m));
        return r;
    }

    private static String[] enemies(String a, String ca, String b, String cb) {
        var f = Integrations.factions();
        String fa = f.createAiFaction(a, ca).orElseThrow(), fb = f.createAiFaction(b, cb).orElseThrow();
        f.setRelation(fa, fb, FactionAccess.Relation.ENEMY);
        return new String[]{fa, fb};
    }

    private static void sturdy(Mob m, double health) {
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        m.setHealth((float) health);
    }

    @GameTest(template = "empty", timeoutTicks = 1700, batch = "riders_archers")
    public static void horse_archers_circle_and_shoot(GameTestHelper h) {
        TacticsGameTests.floor(h);
        String[] f = enemies("Horda Orbis", "scythian", "Cohors Orbis", "roman");
        List<Mob> archers = riders(h, "scythian", f[0], 18, 8, "horse_archer", 4), foot = TacticsGameTests.troop(h, "roman", f[1], 18, 24, "hastati", 4);
        foot.forEach(m -> sturdy(m, 200));
        double[] sum = new double[3];                                  // distance, samples, most ridden
        for (int t = 100; t <= 500; t += 10) h.runAfterDelay(t, () -> {
            for (Mob a : archers) {
                double d = foot.stream().filter(Mob::isAlive).mapToDouble(x -> x.distanceTo(a)).min().orElse(99);
                sum[0] += d;
                sum[1]++;
                double[] r = RiderService.report(a);
                if (r != null) sum[2] = Math.max(sum[2], r[0]);
            }
        });
        h.runAfterDelay(510, () -> {
            double lost = foot.stream().mapToDouble(m -> 200 - (m.isAlive() ? m.getHealth() : 0)).sum(), mean = sum[0] / sum[1];
            long mounted = archers.stream().filter(m -> m.isAlive() && m.getVehicle() != null).count();
            RebuildRome.LOGGER.info("[GameTest] horse archers: mean distance {}, ridden {}, mounted {}, damage {}",
                    String.format("%.1f", mean), (int) sum[2], mounted, (int) lost);
            h.assertTrue(mounted >= 3, "riders lost: " + mounted);
            h.assertTrue(mean > 7, "too near the enemy: " + mean);
            h.assertTrue(sum[2] > 80, "they stand about: " + sum[2]);
            h.assertTrue(lost > 20, "they hardly shoot: " + lost);
            archers.forEach(m -> { if (m.isAlive()) sturdy(m, 400); });      // from here on it is about the quiver, not about who survives with the sword in his hand
        });
        // the quiver runs out: they draw the sword and come within reach, until there are new arrows
        boolean[] sword = new boolean[2];
        int[] drawn = new int[archers.size()], back = new int[archers.size()];
        for (int t = 520; t <= 1590; t += 10) {
            int now = t;
            h.runAfterDelay(t, () -> {
                for (int i = 0; i < archers.size(); i++) {
                    Mob a = archers.get(i);
                    if (!a.isAlive()) continue;
                    boolean bow = a.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem;
                    if (!bow && drawn[i] == 0) { sword[0] = true; drawn[i] = now; }
                    else if (bow && drawn[i] > 0 && back[i] == 0) { sword[1] = true; back[i] = now; }
                }
            });
        }
        h.runAfterDelay(1600, () -> {
            RebuildRome.LOGGER.info("[GameTest] horse archers: sword drawn at {}, bow again at {}, health {}, enemies {}", java.util.Arrays.toString(drawn), java.util.Arrays.toString(back),
                    archers.stream().map(m -> (int) m.getHealth()).toList(), foot.stream().filter(Mob::isAlive).count());
            h.assertTrue(sword[0], "their arrows never run out");
            h.assertTrue(sword[1], "they never get new arrows");
            for (int i = 0; i < drawn.length; i++)                         // also those whose horse has been killed meanwhile
                h.assertTrue(!archers.get(i).isAlive() || drawn[i] == 0 || drawn[i] > 1000 || back[i] > 0, "one keeps the sword for good: " + java.util.Arrays.toString(back));
            clear(archers, foot);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "riders_charge")
    public static void lancers_charge_ride_through_and_wheel(GameTestHelper h) {
        TacticsGameTests.floor(h);
        String[] f = enemies("Ala Impetus", "scythian", "Cohors Impetus", "roman");
        List<Mob> lancers = riders(h, "scythian", f[0], 20, 6, "cataphract", 2), foot = TacticsGameTests.troop(h, "roman", f[1], 22, 24, "hastati", 1);
        foot.forEach(m -> sturdy(m, 600));
        double[] most = new double[2];                                 // charges, distance after a charge
        for (int t = 20; t <= 600; t += 5) h.runAfterDelay(t, () -> {
            for (Mob l : lancers) {
                double[] r = RiderService.report(l);
                if (r == null) continue;
                most[0] = Math.max(most[0], r[1]);
                if (r[1] > 0) most[1] = Math.max(most[1], l.distanceTo(foot.get(0)));
            }
        });
        h.runAfterDelay(610, () -> {
            RebuildRome.LOGGER.info("[GameTest] lancers: {} charges in 30 s, rode {} blocks past, damage {}", (int) most[0], (int) most[1],
                    (int) (600 - foot.get(0).getHealth()));
            h.assertTrue(most[0] >= 3, "only " + most[0] + " charges");
            h.assertTrue(most[1] >= 9, "did not ride through: " + most[1]);
            h.assertTrue(lancers.stream().allMatch(m -> m.isAlive() && m.getVehicle() != null), "riders on foot");
            clear(lancers, foot);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1400, batch = "riders_remount")
    public static void rider_gets_back_on_his_horse(GameTestHelper h) {
        TacticsGameTests.floor(h);
        String side = Integrations.factions().createAiFaction("Ala Amissa", "gallic").orElseThrow();
        List<Mob> men = riders(h, "gallic", side, 10, 10, "noble_rider", 2);
        Mob walker = men.get(0), fallen = men.get(1);
        var own = walker.getVehicle();
        h.runAfterDelay(45, () -> {
            walker.stopRiding();
            own.teleportTo(walker.getX() + 14, walker.getY(), walker.getZ() + 8);
        });
        h.startSequence().thenIdle(60).thenWaitUntil(() -> h.assertTrue(walker.getVehicle() == own, "not back on his horse"))
                .thenExecute(() -> {                                   // his horse dies, his comrade falls: he takes the spare one
                    var spare = fallen.getVehicle();
                    own.discard();
                    fallen.kill();
                    walker.getPersistentData().putUUID("test_spare", spare.getUUID());
                })
                .thenWaitUntil(() -> h.assertTrue(walker.getVehicle() != null
                        && walker.getVehicle().getUUID().equals(walker.getPersistentData().getUUID("test_spare")), "did not take the spare horse"))
                .thenExecute(() -> clear(men, List.of())).thenSucceed();
    }

    private static void clear(List<Mob> a, List<Mob> b) {
        for (List<Mob> l : List.of(a, b)) for (Mob m : l) {
            if (m.getVehicle() != null) m.getVehicle().discard();
            m.discard();
        }
    }
}
