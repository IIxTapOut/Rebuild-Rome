package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.Formation;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.FormationState;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

/** Archers behind a formation shoot over the heads of their own men at an enemy who is still far away. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArcherSupportTests {
    private ArcherSupportTests() {}

    @GameTest(template = "empty", timeoutTicks = 2000, batch = "archers_wall")
    public static void archers_shoot_over_the_shield_wall(GameTestHelper h) { run(h, Tactic.SHIELDWALL); }

    @GameTest(template = "empty", timeoutTicks = 2000, batch = "archers_testudo")
    public static void archers_shoot_over_the_testudo(GameTestHelper h) { run(h, Tactic.TESTUDO); }

    private static void run(GameTestHelper h, Tactic t) {
        TacticsGameTests.floor(h);
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        Vec3 at = h.absoluteVec(new Vec3(22, 1, 9));
        player.moveTo(at.x, at.y, at.z, 0, 0);
        FactionAccess fa = Integrations.factions();
        String gauls = fa.createAiFaction("Pfeilziel " + t.id(), "gallic").orElseThrow(), rome = fa.createAiFaction("Pfeile " + t.id(), "roman").orElseThrow();
        fa.setRelation(rome, gauls, FactionAccess.Relation.ENEMY);
        List<Mob> men = TacticsGameTests.troop(h, "roman", rome, 16, 3, "hastati", 6, "principes", 6, "sagittarii", 6);
        for (Mob m : men) Integrations.units().hire(m, player);
        for (Mob m : men) fa.assignToFaction(m, rome);
        int[] n = new int[4];                                          // arrows, hits on the enemy, hits on friends, stopped by friendly shields
        Consumer<EntityJoinLevelEvent> shot = e -> { if (e.getEntity() instanceof AbstractArrow a && a.getOwner() instanceof Mob m && men.contains(m)) n[0]++; };
        Consumer<LivingIncomingDamageEvent> hit = e -> {
            if (!(e.getSource().getDirectEntity() instanceof AbstractArrow) || !(e.getSource().getEntity() instanceof Mob m) || !men.contains(m)) return;
            if (e.getEntity() instanceof Mob x && men.contains(x)) n[2]++; else n[1]++;
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, shot);
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, hit);
        List<Mob>[] foes = new List[]{List.of()};
        h.startSequence().thenIdle(10).thenExecute(() -> TacticsOrders.order(player, t.id()))
                .thenWaitUntil(() -> { Formation f = FormationState.get(level).ownedBy(player.getUUID()); h.assertTrue(f != null && f.cohesion() >= 0.95, "not closed"); })
                .thenIdle(80).thenExecute(() -> {
                    foes[0] = TacticsGameTests.troop(h, "gallic", gauls, 16, 34, "warrior", 8);
                    foes[0].forEach(m -> { m.setNoAi(true); m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(900); m.setHealth(900); });
                })
                .thenIdle(500).thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(shot);
                    NeoForge.EVENT_BUS.unregister(hit);
                    var archers = men.stream().filter(m -> "archer".equals(UnitOutfitter.type(m))).toList();
                    RebuildRome.LOGGER.info("[Archers] {}: {} arrows in 25 s from 6 archers, {} hit the enemy, {} hit their own men; targets {}; at {} blocks", t.id(), n[0], n[1], n[2],
                            archers.stream().filter(m -> m.getTarget() != null).count(), String.format(java.util.Locale.ROOT, "%.1f", archers.stream().mapToDouble(m -> m.distanceTo(foes[0].get(0))).average().orElse(0)));
                    FormationService.dissolve(level, FormationState.get(level).ownedBy(player.getUUID()));
                    men.forEach(Mob::discard);
                    foes[0].forEach(Mob::discard);
                    h.assertTrue(n[1] >= 30, t.id() + ": only " + n[1] + " arrows reached the enemy");
                    h.assertTrue(n[2] <= n[0] / 20, t.id() + ": " + n[2] + " arrows in the backs of their own men");
                }).thenSucceed();
    }
}
