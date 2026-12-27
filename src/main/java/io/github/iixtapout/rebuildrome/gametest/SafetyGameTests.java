package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.safety.RepairState;
import io.github.iixtapout.rebuildrome.settlement.safety.SpawnGuard;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Peace inside the walls: no monsters appear, guards hunt those that come, holes are closed again. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SafetyGameTests {
    private static final String CULTURE = "rebuildrome:greek";

    /** A settlement with one house of 10×10 blocks at (10, 10) of the test area. */
    private static SettlementState village(GameTestHelper h) {
        BlockPos o = h.absolutePos(new BlockPos(0, 1, 0));
        SettlementState s = new SettlementState(UUID.randomUUID(), CULTURE, "Testopolis " + o.getX(), o.offset(15, 0, 15), o, 1, null, 0);
        s.plots().add(new SettlementState.PlotState(new Rect(10, 10, 19, 19), "x", 0, 1, false, 1, o.getY() - 1));
        s.setPlaza(new Rect(12, 12, 16, 16));
        s.setFactionId(io.github.iixtapout.rebuildrome.integration.Integrations.factions().createAiFaction(s.name(), CULTURE).orElse(null));
        SettlementManager.get(h.getLevel()).add(s);
        SpawnGuard.refresh();
        return s;
    }

    private static boolean appears(GameTestHelper h, EntityType<? extends Mob> type, int x, int z, MobSpawnType how) {
        Mob m = type.create(h.getLevel());
        Vec3 p = h.absoluteVec(new Vec3(x + 0.5, 1, z + 0.5));
        m.moveTo(p.x, p.y, p.z);
        EventHooks.finalizeMobSpawn(m, h.getLevel(), h.getLevel().getCurrentDifficultyAt(m.blockPosition()), how, null);
        boolean ok = !m.isSpawnCancelled();
        m.discard();
        return ok;
    }

    @GameTest(template = "empty", batch = "safety")                           // by itself: towns of other tests next door are safe ground too
    public static void no_monsters_appear_inside_the_village(GameTestHelper h) {
        village(h);
        h.assertTrue(!appears(h, EntityType.ZOMBIE, 14, 14, MobSpawnType.NATURAL), "zombie in the village");
        h.assertTrue(!appears(h, EntityType.PHANTOM, 14, 14, MobSpawnType.NATURAL), "phantom over the village");
        h.assertTrue(!appears(h, EntityType.CREEPER, 23, 14, MobSpawnType.NATURAL), "creeper three blocks before the houses");
        h.assertTrue(appears(h, EntityType.CREEPER, 27, 14, MobSpawnType.NATURAL), "no creeper seven blocks before the houses");
        h.assertTrue(appears(h, EntityType.COW, 14, 14, MobSpawnType.NATURAL), "cows are welcome");
        h.assertTrue(appears(h, EntityType.ZOMBIE, 14, 14, MobSpawnType.SPAWNER), "spawners go on");
        h.succeed();
    }

    static Mob guard(GameTestHelper h, SettlementState s, String unit, int x, int z) {
        var role = TacticsGameTests.culture("greek").unitRoles().stream().filter(r -> r.id().equals(unit)).findFirst().orElseThrow();
        Mob m = Garrison.spawnUnit(h.getLevel(), role, h.absolutePos(new BlockPos(x, 1, z)), s.factionId());
        CompoundTag t = new CompoundTag();
        t.putString("s", s.id().toString());
        t.putString("role", role.role());
        m.getPersistentData().put(Garrison.GARRISON_KEY, t);
        return m;
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void guards_hunt_monsters(GameTestHelper h) {
        TacticsGameTests.floor(h);
        SettlementState s = village(h);
        Mob one = guard(h, s, "hoplite", 12, 24), two = guard(h, s, "hoplite", 14, 24), three = guard(h, s, "toxotes", 16, 24);
        for (Mob m : List.of(one, two, three)) Duty.guard(m, m.blockPosition());
        List<Mob> monsters = List.of(h.spawn(EntityType.HUSK, 13, 1, 36), h.spawn(EntityType.STRAY, 20, 1, 36), h.spawn(EntityType.CREEPER, 8, 1, 36));
        h.succeedWhen(() -> {
            for (Mob m : monsters) h.assertTrue(!m.isAlive(), m.getType().getDescription().getString() + " is still there, guards after "
                    + List.of(one, two, three).stream().map(g -> g.getTarget() == null ? "nobody" : g.getTarget().getType().getDescription().getString()).toList());
        });
    }

    // (monsters of the tests next door make them wait again and again)
    @GameTest(template = "empty", timeoutTicks = 3600)
    public static void villagers_close_the_holes_of_a_creeper(GameTestHelper h) {
        TacticsGameTests.floor(h);
        var level = h.getLevel();
        SettlementState s = village(h);
        for (int x = 10; x < 20; x++) for (int y = 1; y < 4; y++) h.setBlock(x, y, 10, Blocks.OAK_PLANKS);
        h.setBlock(15, 1, 11, Blocks.CHEST);
        ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(15, 1, 11)))).setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 5));
        Mob man = guard(h, s, "hoplite", 24, 24);
        Duty.guard(man, man.blockPosition());
        Vec3 c = h.absoluteVec(new Vec3(15.5, 1.5, 11.8));
        level.explode(null, c.x, c.y, c.z, 4, Level.ExplosionInteraction.MOB);
        int holes = RepairState.get(level).open(s.id());
        h.assertTrue(holes > 10, "holes noted: " + holes);
        int gone = 0;
        for (int x = 10; x < 20; x++) for (int y = 1; y < 4; y++) if (h.getBlockState(new BlockPos(x, y, 10)).isAir()) gone++;
        h.assertTrue(gone > 2, "the wall still stands");
        h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(h.absolutePos(new BlockPos(15, 1, 11))).inflate(8)).isEmpty(), "something dropped");
        h.succeedWhen(() -> {
            h.assertTrue(RepairState.get(level).open(s.id()) == 0, "holes left: " + RepairState.get(level).open(s.id()));
            for (int x = 10; x < 20; x++) for (int y = 1; y < 4; y++) h.assertBlockPresent(Blocks.OAK_PLANKS, x, y, 10);
            h.assertBlockPresent(Blocks.GRASS_BLOCK, 15, 0, 11);
            var chest = level.getBlockEntity(h.absolutePos(new BlockPos(15, 1, 11)));
            h.assertTrue(chest instanceof net.minecraft.world.level.block.entity.ChestBlockEntity b && b.getItem(3).getCount() == 5, "the bread is gone");
            h.assertTrue(man.distanceToSqr(c) < 18 * 18, "nobody walked over: " + Math.sqrt(man.distanceToSqr(c)));
        });
    }
}
