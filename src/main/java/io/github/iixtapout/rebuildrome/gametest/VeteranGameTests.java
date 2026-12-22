package io.github.iixtapout.rebuildrome.gametest;

import com.mojang.authlib.GameProfile;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.veteran.VeteranRules;
import io.github.iixtapout.rebuildrome.military.veteran.VeteranService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VeteranGameTests {
    private static Mob recruit(GameTestHelper h, FakePlayer p, String id, int x, int z) {
        var role = TacticsGameTests.culture("roman").unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
        Mob m = Garrison.spawnUnit(h.getLevel(), role, h.absolutePos(new BlockPos(x, 1, z)), null);
        h.assertTrue(Integrations.units().hire(m, p), id + " not hired");
        return m;
    }

    private static String unit(Mob m) { return m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("id"); }

    /** Victories make veterans; a Hastatus moves up to Princeps with new gear, a Veles into another body; strangers learn nothing. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void soldiers_become_veterans(GameTestHelper h) {
        var level = h.getLevel();
        FakePlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Legatus"));
        Vec3 at = h.absoluteVec(new Vec3(8, 1, 8));
        p.setPos(at.x, at.y, at.z);
        Mob hastatus = recruit(h, p, "hastati", 6, 6), archer = recruit(h, p, "sagittarii", 7, 6), veles = recruit(h, p, "velites", 9, 6);
        String gauls = Integrations.factions().createAiFaction("Veteran Gauls", "gallic").orElse(null);
        Mob foe = Garrison.spawnUnit(level, TacticsGameTests.culture("gallic").unitRoles().getFirst(), h.absolutePos(new BlockPos(8, 1, 10)), gauls);
        double before = VeteranService.xp(archer);
        foe.hurt(level.damageSources().playerAttack(p), 1000);
        h.assertTrue(VeteranService.xp(archer) > before && VeteranService.rank(archer) == 0, "comrades learn from a victory: " + VeteranService.xp(archer));
        double health = archer.getMaxHealth();
        VeteranService.gain(archer, 1000, p);
        h.assertTrue(VeteranService.rank(archer) == VeteranRules.HIGHEST && unit(archer).equals("sagittarii") && archer.getMaxHealth() >= health + 5.9, "archer: " + unit(archer) + " " + VeteranService.rank(archer) + ", health " + health + " -> " + archer.getMaxHealth());
        h.assertTrue(archer.getCustomName().getString().startsWith("★★★"), "name " + archer.getCustomName().getString());
        Mob princeps = VeteranService.gain(hastatus, 120, p);
        h.assertTrue(princeps == hastatus && unit(princeps).equals("principes") && VeteranService.rank(princeps) == VeteranRules.STARTS_AS, "did not move up: " + unit(princeps));
        h.assertTrue(BuiltInRegistries.ITEM.getKey(princeps.getItemBySlot(EquipmentSlot.CHEST).getItem()).getPath().equals("segmentata"), "old armour: " + princeps.getItemBySlot(EquipmentSlot.CHEST));
        Mob triarius = VeteranService.gain(princeps, 80, p);
        h.assertTrue(unit(triarius).equals("triarii") && BuiltInRegistries.ITEM.getKey(triarius.getMainHandItem().getItem()).getPath().contains("spear"), "no Triarius: " + unit(triarius));
        Mob legionary = VeteranService.gain(veles, 120, p);
        h.assertTrue(legionary != veles && veles.isRemoved() && unit(legionary).equals("hastati") && Integrations.units().isOwnedBy(legionary, p.getUUID()), "the Veles stayed: " + unit(legionary));
        Mob stranger = Garrison.spawnUnit(level, TacticsGameTests.culture("gallic").unitRoles().getFirst(), h.absolutePos(new BlockPos(12, 1, 12)), gauls);
        h.assertTrue(!VeteranService.counts(stranger), "a stranger counts");
        for (Mob m : new Mob[]{archer, triarius, legionary, stranger}) m.discard();
        h.succeed();
    }
}
