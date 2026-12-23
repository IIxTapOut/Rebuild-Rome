package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.military.Garrison;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The player's soldiers get well by themselves, but only when the fighting is over; the new Roman units have what they should. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecoveryGameTests {
    private RecoveryGameTests() {}

    private static final int COLONY = 987_001;

    @GameTest(template = "empty_small", timeoutTicks = 700, batch = "recovery")
    public static void soldiers_recover_when_the_battle_is_over(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        Mob man = Garrison.spawnUnit(level, role("hastati"), at, null), rider = Garrison.spawnUnit(level, role("equites_singulares"), at.offset(2, 0, 2), null);
        Mob stranger = Garrison.spawnUnit(level, role("auxiliarii"), at.offset(1, 0, 0), null);
        for (Mob m : new Mob[]{man, rider, stranger}) { m.setNoAi(true); m.setHealth(5); }
        man.hurt(level.damageSources().mobAttack(stranger), 3);          // struck a moment ago
        man.setHealth(5);
        EmpireState empire = EmpireState.get(level);
        float[] horse = new float[1];
        h.runAfterDelay(5, () -> {
            h.assertTrue(rider.getVehicle() instanceof LivingEntity, "the horse guard has no horse");
            ((LivingEntity) rider.getVehicle()).setHealth(horse[0] = 6);
        });
        h.runAfterDelay(130, () -> h.assertTrue(man.getHealth() <= 5, "he recovers in the middle of a fight: " + man.getHealth()));
        for (int t = 10; t < 500; t += 10) h.runAfterDelay(t, () -> {                    // there is no such colony: the city service strikes it off again and again
            empire.addSoldier(COLONY, man.getUUID());
            empire.addSoldier(COLONY, rider.getUUID());
        });
        h.runAfterDelay(120, () -> man.setTarget(null));                 // the stranger has gone
        h.runAfterDelay(500, () -> {
            float a = man.getHealth() / man.getMaxHealth(), b = rider.getHealth() / rider.getMaxHealth(), c = ((LivingEntity) rider.getVehicle()).getHealth();
            RebuildRome.LOGGER.info("[GameTest] recovery after 25 s: {}, rider {}, horse {} → {}, stranger {}", a, b, horse[0], c, stranger.getHealth());
            h.assertTrue(a > 0.3 && b > 0.4 && c > horse[0] + 5, "too slow: " + a + " " + b + " " + c);
            for (Mob m : new Mob[]{man, rider, stranger}) { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); }
            empire.forgetColony(COLONY);
            h.succeed();
        });
    }

    private static io.github.iixtapout.rebuildrome.culture.CultureDefinition.UnitRole role(String id) {
        return TacticsGameTests.culture("roman").unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
    }
}
