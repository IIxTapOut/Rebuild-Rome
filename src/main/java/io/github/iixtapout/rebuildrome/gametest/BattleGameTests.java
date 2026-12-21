package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.combat.PilumEntity;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Unit abilities (pilum throw) and the mild counter bonus. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BattleGameTests {

    private static io.github.iixtapout.rebuildrome.culture.CultureDefinition.UnitRole role(String culture, String id) {
        return CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, culture)).orElseThrow()
                .unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void praetorians_throw_pila_then_close_in(GameTestHelper helper) {
        var level = helper.getLevel();
        Mob praetorian = Garrison.spawnUnit(level, role("roman", "praetoriani"), helper.absolutePos(new BlockPos(5, 1, 20)), null);
        helper.assertTrue(praetorian != null, "no praetorian");
        var t = praetorian.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        helper.assertTrue("pilum".equals(t.getString("ability")) && t.getInt("ammo") == 4, "ability not set: " + t);
        Mob dummy = EntityType.ZOMBIE.spawn(level, helper.absolutePos(new BlockPos(17, 1, 20)), MobSpawnType.COMMAND);
        dummy.setNoAi(true);
        dummy.setPersistenceRequired();
        praetorian.setTarget(dummy);
        helper.succeedWhen(() -> {
            praetorian.setTarget(dummy);
            int ammo = praetorian.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getInt("ammo");
            boolean flying = !level.getEntitiesOfClass(PilumEntity.class, new AABB(praetorian.blockPosition()).inflate(30)).isEmpty();
            helper.assertTrue(ammo < 4 && (flying || dummy.getHealth() < dummy.getMaxHealth()), "no pilum thrown, ammo " + ammo);
            praetorian.discard();
            dummy.discard();
        });
    }

    @GameTest(template = "empty_small")
    public static void pikes_hurt_riders_more(GameTestHelper helper) {
        var level = helper.getLevel();
        Mob pike = Garrison.spawnUnit(level, role("greek", "phalangite"), helper.absolutePos(new BlockPos(1, 1, 1)), null);
        Mob rider = Garrison.spawnUnit(level, role("roman", "equites"), helper.absolutePos(new BlockPos(3, 1, 3)), null);
        Mob foot = Garrison.spawnUnit(level, role("roman", "hastati"), helper.absolutePos(new BlockPos(5, 1, 5)), null);
        for (Mob m : new Mob[]{rider, foot}) {
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) m.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
            m.setHealth(m.getMaxHealth());
        }
        float r0 = rider.getHealth(), f0 = foot.getHealth();
        rider.hurt(level.damageSources().mobAttack(pike), 4f);
        foot.hurt(level.damageSources().mobAttack(pike), 4f);
        float lostRider = r0 - rider.getHealth(), lostFoot = f0 - foot.getHealth();
        RebuildRome.LOGGER.info("[GameTest] counter: pike vs rider {} / vs swordsman {}", lostRider, lostFoot);
        helper.assertTrue(lostRider > lostFoot, "pike not better against riders: " + lostRider + " vs " + lostFoot);
        helper.assertTrue(lostRider <= 4f * 1.25f + 0.01f, "bonus too big: " + lostRider);
        pike.discard(); rider.discard(); foot.discard();
        helper.succeed();
    }
}
