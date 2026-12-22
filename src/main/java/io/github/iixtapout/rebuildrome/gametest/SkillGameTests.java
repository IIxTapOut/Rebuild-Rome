package io.github.iixtapout.rebuildrome.gametest;

import com.mojang.authlib.GameProfile;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.skill.SkillRegistry;
import io.github.iixtapout.rebuildrome.skill.SkillRules;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SkillGameTests {
    /** A fake player that can be hurt. */
    private static final class Hero extends FakePlayer {
        Hero(GameTestHelper h) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "Hero"));
            Vec3 p = h.absoluteVec(new Vec3(2, 1, 2));
            setPos(p.x, p.y, p.z);
        }

        @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s) { return false; }

        void learn(String id, int ranks) {
            for (int i = 0; i < ranks; i++) {
                var a = SkillService.learn(this, id);
                if (a != SkillRules.Answer.OK) throw new net.minecraft.gametest.framework.GameTestAssertException(id + ": " + a);
            }
        }
    }

    @GameTest(template = "empty")
    public static void skill_tree_is_complete(GameTestHelper h) {
        var reg = SkillRegistry.INSTANCE;
        h.assertTrue(reg.branches().size() == 6, "branches: " + reg.branches().size());
        for (var b : reg.branches()) {
            var places = new java.util.HashSet<Integer>();
            h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(b.icon())), "no such icon: " + b.icon());
            for (var s : b.skills()) {
                h.assertTrue(places.add(s.row() * 10 + s.column()), "two skills in one place: " + s.id());
                h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(s.icon())), "no such icon: " + s.icon());
                if (s.effect().equals("attribute"))
                    h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.containsKey(net.minecraft.resources.ResourceLocation.parse(s.attribute())), "no attribute " + s.attribute());
                for (String r : s.requires()) h.assertTrue(reg.skills().containsKey(r) && reg.skills().get(r).row() < s.row(), s.id() + " needs " + r);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void victories_bring_glory_and_skills(GameTestHelper h) {
        Hero p = new Hero(h);
        var role = TacticsGameTests.culture("gallic").unitRoles().getFirst();
        for (int i = 0; i < 3; i++) {
            Mob foe = Garrison.spawnUnit(h.getLevel(), role, h.absolutePos(new BlockPos(3, 1, 3)), null);
            foe.hurt(h.getLevel().damageSources().playerAttack(p), 1000);
            h.assertTrue(!foe.isAlive(), "still alive");
        }
        LivingEntity sheep = h.spawn(EntityType.SHEEP, 3, 1, 3);
        sheep.hurt(h.getLevel().damageSources().playerAttack(p), 1000);
        var d = SkillService.data(p);
        h.assertTrue(d.glory() == 30 && d.free() == 1, "glory " + d.glory() + ", free " + d.free());
        h.assertTrue(SkillService.learn(p, "robur") == SkillRules.Answer.LOCKED, "robur without constitutio");
        p.learn("constitutio", 1);
        h.assertTrue(p.getMaxHealth() == 22 && SkillService.data(p).free() == 0, "health " + p.getMaxHealth());
        h.assertTrue(SkillService.learn(p, "constitutio") == SkillRules.Answer.NO_POINTS, "a second rank without a point");
        // all back for denarii
        h.assertTrue(!SkillService.reset(p), "reset without money");
        p.getInventory().add(new ItemStack(RRRegistries.DENARIUS.get(), 30));
        h.assertTrue(SkillService.reset(p) && p.getMaxHealth() == 20 && SkillService.data(p).free() == 1
                && p.getInventory().countItem(RRRegistries.DENARIUS.get()) == 5, "reset");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void skills_do_what_they_say(GameTestHelper h) {
        var level = h.getLevel();
        Hero p = new Hero(h);
        SkillService.setGlory(p, 100000);
        p.learn("ars_gladii", 5);
        p.learn("celeritas", 1);
        p.learn("sanguis", 4);
        p.setHealth(10);
        LivingEntity cow = h.spawn(EntityType.COW, 3, 1, 3);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        cow.setHealth(100);
        cow.hurt(level.damageSources().playerAttack(p), 10);
        h.assertTrue(Math.abs(cow.getHealth() - 88) < 0.01, "sword skill: " + cow.getHealth());
        h.assertTrue(Math.abs(p.getHealth() - (10 + 12 * 0.08)) < 0.01, "life steal: " + p.getHealth());
        p.learn("ars_sagittandi", 5);
        cow.invulnerableTime = 0;
        cow.setHealth(100);
        var arrow = new net.minecraft.world.entity.projectile.Arrow(level, p, new ItemStack(net.minecraft.world.item.Items.ARROW), new ItemStack(net.minecraft.world.item.Items.BOW));
        cow.hurt(level.damageSources().arrow(arrow, p), 10);
        h.assertTrue(Math.abs(cow.getHealth() - 87) < 0.01, "bow skill: " + cow.getHealth());
        // armour and the last breath
        p.learn("armatura", 5);
        h.assertTrue(p.getArmorValue() == 2, "armour " + p.getArmorValue());
        p.learn("constitutio", 5);
        p.learn("recreatio", 1);
        p.learn("robur", 4);
        p.learn("spiritus_ultimus", 1);
        h.assertTrue(p.getMaxHealth() == 34, "health " + p.getMaxHealth());
        p.setHealth(0);                                                 // a fake player does not die by itself, so the event is sent by hand
        var deadly = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p, level.damageSources().generic());
        h.assertTrue(net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(deadly).isCanceled() && p.getHealth() == 4, "last breath: " + p.getHealth());
        h.assertTrue(!net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p, level.damageSources().generic()))
                .isCanceled(), "a second last breath right after the first");
        // the commander: his men strike harder beside him
        p.learn("exemplum", 5);
        Mob man = Garrison.spawnUnit(level, TacticsGameTests.culture("roman").unitRoles().getFirst(), h.absolutePos(new BlockPos(4, 1, 2)), null);
        h.assertTrue(SkillService.worth(man, p) == 8, "a velites is worth " + SkillService.worth(man, p));
        man.discard();
        h.succeed();
    }
}
