package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.Formation;
import io.github.iixtapout.rebuildrome.military.tactics.FormationLayout;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.FormationState;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Every Roman unit in every formation of the player: who stands where, and whether each bonus really arrives. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FormationRosterTests {
    private FormationRosterTests() {}

    private static final Object[] ARMY = {"velites", 2, "auxiliarii", 6, "hastati", 4, "principes", 4, "triarii", 4, "sagittarii", 3, "centurio", 1, "aquilifer", 1, "praetoriani", 3,
            "equites", 2, "equites_singulares", 2};

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "tactics_roster_testudo")
    public static void every_unit_in_the_testudo(GameTestHelper h) { run(h, Tactic.TESTUDO); }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "tactics_roster_wall")
    public static void every_unit_in_the_shield_wall(GameTestHelper h) { run(h, Tactic.SHIELDWALL); }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "tactics_roster_phalanx")
    public static void every_unit_in_the_phalanx(GameTestHelper h) { run(h, Tactic.PHALANX); }

    private static void run(GameTestHelper h, Tactic t) {
        TacticsGameTests.floor(h);
        ServerLevel level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        Vec3 at = h.absoluteVec(new Vec3(22, 1, 20));
        player.moveTo(at.x, at.y, at.z, 0, 0);
        List<Mob> men = TacticsGameTests.troop(h, "roman", null, 16, 4, ARMY);
        for (Mob m : men) {
            h.assertTrue(Integrations.units().hire(m, player), "not hired");
            if (TacticsGameTests.rider(m) && !m.isPassenger()) TacticsGameTests.horse(h, m);
        }
        int[] n = {0};
        h.startSequence().thenIdle(10).thenExecute(() -> n[0] = TacticsOrders.order(player, t.id()))
                .thenWaitUntil(() -> {
                    Formation f = FormationState.get(level).ownedBy(player.getUUID());
                    h.assertTrue(f != null && f.tactic == t, t + " refused, " + n[0] + " men");
                    h.assertTrue(f.cohesion() >= 0.97, t + " not closed: " + f.cohesion());
                })
                .thenIdle(90).thenExecute(() -> wounded(level, player, men).forEach(m -> m.setHealth(m.getMaxHealth() * 0.4f)))
                .thenIdle(30).thenExecute(() -> {
                    Formation f = FormationState.get(level).ownedBy(player.getUUID());
                    Map<String, int[]> where = new TreeMap<>();
                    double depth = 0, half = 0;
                    for (Mob m : men) {
                        var s = f.place(m.getUUID());
                        if (s != null) { depth = Math.min(depth, s.forward()); half = Math.max(half, Math.abs(s.right())); }
                    }
                    StringBuilder strays = new StringBuilder();
                    for (Mob m : men) {
                        String id = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("id");
                        var s = f.place(m.getUUID());
                        int[] w = where.computeIfAbsent(id, k -> new int[]{0, 0, 0});
                        w[s != null ? 0 : f.support.contains(m.getUUID()) ? 1 : 2]++;
                        double dx = m.getX() - f.x, dz = m.getZ() - f.z, r = Math.toRadians(f.yaw), forward = -Math.sin(r) * dx + Math.cos(r) * dz, right = -Math.cos(r) * dx - Math.sin(r) * dz;
                        if (s != null) {
                            double[] p = FormationLayout.world(s, f.x, f.z, f.yaw);
                            if (Math.hypot(m.getX() - p[0], m.getZ() - p[1]) > 0.6) strays.append(id).append(" off his place; ");
                        } else if (TacticsGameTests.rider(m) ? Math.abs(right) < half + 1.5 : forward > depth - 1.5) strays.append(String.format(java.util.Locale.ROOT, "%s at %.1f/%.1f; ", id, right, forward));
                    }
                    StringBuilder b = new StringBuilder();
                    where.forEach((k, v) -> b.append(k).append(' ').append(v[0] > 0 ? "in the ranks" : v[1] > 0 ? "beside it" : "LEFT OUT").append(v[0] > 0 && v[1] > 0 ? " (some beside)" : "").append(", "));
                    RebuildRome.LOGGER.info("[Roster] {}: {} men in {} ranks | {}| strays: {}", t.id(), f.men.size(), (int) Math.round(-depth) + 1, b, strays);
                    where.forEach((k, v) -> h.assertTrue(v[2] == 0, k + " left out of the " + t.id()));
                    try {
                        bonuses(h, level, f, men, t);
                    } finally {
                        FormationService.dissolve(level, f);
                        men.forEach(m -> { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); });
                    }
                    h.assertTrue(strays.isEmpty(), t.id() + ": " + strays);
                }).thenSucceed();
    }

    /** Four men of the rear ranks who are badly hurt: the centurion has to steady them. */
    private static List<Mob> wounded(ServerLevel level, net.minecraft.world.entity.player.Player player, List<Mob> men) {
        Formation f = FormationState.get(level).ownedBy(player.getUUID());
        return men.stream().filter(m -> f.place(m.getUUID()) != null && f.place(m.getUUID()).rank() > 0 && !m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getBoolean("officer")).limit(4).toList();
    }

    private static void bonuses(GameTestHelper h, ServerLevel level, Formation f, List<Mob> men, Tactic t) {
        Mob man = men.stream().filter(m -> f.place(m.getUUID()) != null && f.place(m.getUUID()).rank() == 0 && !"centurio".equals(m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("id"))).findFirst().orElseThrow();
        List<Mob> line = men.stream().filter(m -> f.place(m.getUUID()) != null && !m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getBoolean("officer")).toList();
        // the centurion steadies those who are hurt, and only them; the eagle lifts the fourteen nearest
        boolean rally = line.stream().allMatch(m -> m.hasEffect(MobEffects.DAMAGE_RESISTANCE) == m.getHealth() < m.getMaxHealth() * 0.6f) && line.stream().anyMatch(m -> m.hasEffect(MobEffects.DAMAGE_RESISTANCE));
        boolean eagle = line.stream().filter(m -> m.hasEffect(MobEffects.DAMAGE_BOOST)).count() >= Math.min(12, line.size() - 1);
        Mob foe = EntityType.ZOMBIE.create(level);
        double[] in = new double[3], arrows = new double[3], out = new double[3], loose = new double[2];
        double[] angles = {0, 90, 180};
        for (int k = 0; k < 3; k++) {
            double r = Math.toRadians(f.yaw + angles[k]);
            foe.moveTo(f.x - Math.sin(r) * 9, f.y, f.z + Math.cos(r) * 9);
            in[k] = blow(level, foe, man);
            arrows[k] = missiles(level, foe, man);
        }
        double dealt = blow(level, man, foe);
        Mob horse = EntityType.HORSE.create(level), rider = EntityType.ZOMBIE.create(level);
        rider.moveTo(foe.position());
        horse.moveTo(foe.position());
        level.addFreshEntity(horse);
        level.addFreshEntity(rider);
        rider.startRiding(horse, true);
        double dealtRider = blow(level, man, rider);
        FormationService.dissolve(level, f);                             // the same blows on the same man out of the ranks
        for (int k = 0; k < 3; k++) {
            double r = Math.toRadians(f.yaw + angles[k]);
            foe.moveTo(f.x - Math.sin(r) * 9, f.y, f.z + Math.cos(r) * 9);
            out[k] = blow(level, foe, man);
        }
        loose[0] = blow(level, man, foe);
        loose[1] = blow(level, man, rider);
        rider.discard();
        horse.discard();
        RebuildRome.LOGGER.info(String.format(java.util.Locale.ROOT, "[Roster] %s: damage taken front %.2f flank %.2f rear %.2f | arrows stopped front %.0f%% flank %.0f%% rear %.0f%% | damage dealt %.2f, against riders %.2f | centurion %s, eagle %s",
                t.id(), in[0] / out[0], in[1] / out[1], in[2] / out[2], arrows[0] * 100, arrows[1] * 100, arrows[2] * 100, dealt / loose[0], dealtRider / loose[1], rally, eagle));
        double flank = t == Tactic.TESTUDO ? 0.8 : t == Tactic.SHIELDWALL ? 1 : 1.15, front = t == Tactic.TESTUDO ? 0.8 : t == Tactic.SHIELDWALL ? 0.7 : 0.62, rear = t == Tactic.TESTUDO ? 1.2 : t == Tactic.SHIELDWALL ? 1.15 : 1.3;
        h.assertTrue(Math.abs(in[0] / out[0] - front) < 0.06, t.id() + " front " + in[0] / out[0]);
        h.assertTrue(Math.abs(in[1] / out[1] - flank) < 0.06, t.id() + " flank " + in[1] / out[1]);
        h.assertTrue(Math.abs(in[2] / out[2] - rear) < 0.08, t.id() + " rear " + in[2] / out[2]);
        h.assertTrue(Math.abs(dealt / loose[0] - (t == Tactic.TESTUDO ? 0.7 : 1)) < 0.05, t.id() + " dealt " + dealt / loose[0]);
        h.assertTrue(Math.abs(dealtRider / loose[1] - (t == Tactic.TESTUDO ? 0.7 : t == Tactic.PHALANX ? 1.15 : 1)) < 0.06, t.id() + " against riders " + dealtRider / loose[1]);
        h.assertTrue(Math.abs(arrows[0] - (t == Tactic.TESTUDO ? 0.97 : t == Tactic.SHIELDWALL ? 0.7 : 0.35)) < 0.12, t.id() + " arrows " + arrows[0]);
        h.assertTrue(rally && eagle, "aura of centurion " + rally + ", eagle " + eagle);
    }

    /** What a blow of 10 takes off him. */
    private static double blow(ServerLevel level, Mob by, Mob on) {
        on.removeAllEffects();
        by.removeAllEffects();
        on.stopUsingItem();
        on.setHealth(on.getMaxHealth());
        on.invulnerableTime = 0;
        float before = on.getHealth();
        on.hurt(level.damageSources().mobAttack(by), 6);
        double d = before - on.getHealth();
        on.setHealth(on.getMaxHealth());
        return d;
    }

    private static double missiles(ServerLevel level, Mob by, Mob on) {
        int stopped = 0;
        for (int i = 0; i < 300; i++) {
            on.setHealth(on.getMaxHealth());
            on.invulnerableTime = 0;
            float before = on.getHealth();
            on.hurt(level.damageSources().arrow(new Arrow(level, by, new ItemStack(Items.ARROW), null), by), 6);
            if (on.getHealth() >= before) stopped++;
        }
        on.setHealth(on.getMaxHealth());
        return stopped / 300.0;
    }

}
