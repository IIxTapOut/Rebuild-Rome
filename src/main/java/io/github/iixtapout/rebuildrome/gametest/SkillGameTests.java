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
        h.assertTrue(reg.branches().size() == 14, "branches: " + reg.branches().size());
        var texts = texts("de_de");
        var english = texts("en_us");
        for (var b : reg.branches()) {
            var places = new java.util.HashSet<Integer>();
            h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(b.icon())), "no such icon: " + b.icon());
            for (var s : b.skills()) {
                h.assertTrue(places.add(s.row() * 10 + s.column()), "two skills in one place: " + s.id());
                h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(s.icon())), "no such icon: " + s.icon());
                if (s.effect().equals("attribute"))
                    h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.containsKey(net.minecraft.resources.ResourceLocation.parse(s.attribute())), "no attribute " + s.attribute());
                for (var t : java.util.List.of(texts, english)) for (String k : java.util.List.of("rebuildrome.skill." + s.id(), "rebuildrome.skill." + s.id() + ".desc"))
                    h.assertTrue(t.has(k), "no text " + k);
                if (s.earned()) h.assertTrue(texts.has("rebuildrome.deed." + s.deed()) && b.page().equals("deeds"), "deed " + s.deed());
                int above = b.skills().stream().filter(o -> o.row() < s.row()).mapToInt(io.github.iixtapout.rebuildrome.skill.Skill::ranks).sum();
                h.assertTrue(above >= b.gate(s.row()), s.id() + " can never be reached");
                for (String r : s.requires()) h.assertTrue(reg.skills().containsKey(r) && reg.skills().get(r).row() < s.row(), s.id() + " needs " + r);
            }
        }
        h.succeed();
    }

    private static com.google.gson.JsonObject texts(String lang) {
        try (var in = new java.io.InputStreamReader(SkillGameTests.class.getResourceAsStream("/assets/rebuildrome/lang/" + lang + ".json"), java.nio.charset.StandardCharsets.UTF_8)) {
            return com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Every active skill does its work, then rests; only one way of life can be followed. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void active_skills_and_ways(GameTestHelper h) {
        var level = h.getLevel();
        Hero p = new Hero(h);
        Vec3 at = h.absoluteVec(new Vec3(12, 1, 12));
        p.setPos(at.x, at.y, at.z);
        p.setYRot(0);                                                    // looks south (+z)
        p.setXRot(0);
        String gauls = Integrations.factions().createAiFaction("Skill Gauls", "gallic").orElse(null);
        java.util.function.Function<BlockPos, Mob> foe = o -> {
            Mob m = Garrison.spawnUnit(level, TacticsGameTests.culture("gallic").unitRoles().getFirst(), h.absolutePos(o), gauls);
            m.setNoAi(true);
            return m;
        };
        SkillService.setGlory(p, 900);
        h.assertTrue(SkillService.learn(p, "turbo") == SkillRules.Answer.POINTS, "a way without points");
        SkillService.setGlory(p, 1e6);
        p.learn("turbo", 1);
        h.assertTrue(SkillService.learn(p, "signum") == SkillRules.Answer.WAY, "two ways at once");
        h.assertTrue(SkillService.learn(p, "plausus") == SkillRules.Answer.LOCKED, "plausus first");
        h.assertTrue(SkillService.data(p).slot(0).equals("turbo"), "first key: " + SkillService.data(p).slots());
        // whirl: hits all around, then rests
        Mob front = foe.apply(new BlockPos(12, 1, 14)), back = foe.apply(new BlockPos(12, 1, 10));
        LivingEntity sheep = h.spawn(EntityType.SHEEP, 13, 1, 12);
        float a = front.getHealth(), b = back.getHealth(), wool = sheep.getHealth();
        h.assertTrue(io.github.iixtapout.rebuildrome.skill.ActiveSkills.use(p, 0), "whirl");
        h.assertTrue(front.getHealth() < a && back.getHealth() < b, "whirl missed: " + front.getHealth() + ", " + back.getHealth());
        h.assertTrue(sheep.getHealth() == wool, "the sheep did nothing");
        h.assertTrue(!io.github.iixtapout.rebuildrome.skill.ActiveSkills.use(p, 0) && io.github.iixtapout.rebuildrome.skill.ActiveSkills.pause(p, "turbo") == 22 * 20, "no pause");
        // shield bash: only in front, only with a shield
        var run = (java.util.function.BiPredicate<String, Double>) (e, v) -> io.github.iixtapout.rebuildrome.skill.ActiveSkills.run(p, e, v);
        h.assertTrue(!run.test("shield_bash", 9.0), "bash without a shield");
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        front.invulnerableTime = back.invulnerableTime = 0;
        a = front.getHealth(); b = back.getHealth();
        h.assertTrue(run.test("shield_bash", 9.0) && front.getHealth() < a && back.getHealth() == b, "bash");
        h.assertTrue(front.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "not dazed");
        h.assertTrue(run.test("war_cry", 5.0) && back.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) && p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "war cry");
        p.setHealth(5);
        h.assertTrue(run.test("bandage", 8.0) && p.getHealth() == 13, "bandage " + p.getHealth());
        h.assertTrue(!run.test("thunder", 5.0) && !run.test("eagle_call", 5.0), "horse and men are missing");
        h.assertTrue(run.test("pila", 4.0) && run.test("arrow_rain", 12.0) && run.test("charge", 1.5), "throwing, shooting, charging");
        // keys: next key, off after the last
        for (int i = 1; i < 4; i++) SkillService.nextSlot(p, "turbo");
        h.assertTrue(SkillService.data(p).slot(3).equals("turbo"), "fourth key");
        SkillService.nextSlot(p, "turbo");
        h.assertTrue(!SkillService.data(p).slots().contains("turbo"), "off");
        h.runAfterDelay(40, () -> {
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class, p.getBoundingBox().inflate(30)).size() >= 10, "no arrows came down");
            level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class, p.getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
            h.succeed();
        });
    }

    /** Deeds and practice bring ranks without points, and stay when the points are given back. */
    @GameTest(template = "empty")
    public static void deeds_bring_ranks(GameTestHelper h) {
        Hero p = new Hero(h);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        var role = TacticsGameTests.culture("gallic").unitRoles().getFirst();
        for (int i = 0; i < 10; i++) {
            Mob foe = Garrison.spawnUnit(h.getLevel(), role, h.absolutePos(new BlockPos(3, 1, 3)), null);
            foe.hurt(h.getLevel().damageSources().playerAttack(p), 1000);
        }
        var d = SkillService.data(p);
        h.assertTrue(d.deeds().get("practice_sword") == 60, "practice " + d.deeds());
        h.assertTrue(d.deeds().get("streak") == 2, "twice five in a row: " + d.deeds());
        h.assertTrue(Math.abs(SkillService.value(p, "mastery_sword") - 0.015) < 1e-9, "one rank: " + SkillService.value(p, "mastery_sword"));
        h.assertTrue(SkillService.learn(p, "usus_gladii") == SkillRules.Answer.EARNED, "bought practice");
        io.github.iixtapout.rebuildrome.skill.Deeds.count(p, "riders", 30);
        h.assertTrue(Math.abs(SkillService.value(p, "vs_mounted") - 0.10) < 1e-9, "30 riders: " + SkillService.value(p, "vs_mounted"));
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
        double each = io.github.iixtapout.rebuildrome.skill.SkillRules.glory(true, false, false, false, false, 20, 0, 0);
        h.assertTrue(d.glory() >= 3 * each && d.glory() < 60 && d.free() >= 1, "glory " + d.glory() + ", free " + d.free());
        SkillService.setGlory(p, 20);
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
        p.learn("recreatio", 3);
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
        h.assertTrue(SkillService.worth(man, p) >= 8 && SkillService.worth(man, p) <= 14, "a velites is worth " + SkillService.worth(man, p));
        man.discard();
        h.succeed();
    }

    /** Glory for every monster and soldier (log lines {@code [Worth]}, table in docs/systeme/balance.md); the stronger, the more. */
    @GameTest(template = "empty")
    public static void everybody_is_worth_his_strength(GameTestHelper h) {
        var level = h.getLevel();
        Hero p = new Hero(h);
        var worth = new java.util.TreeMap<String, Double>();
        for (EntityType<?> t : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            if (t.getCategory() != net.minecraft.world.entity.MobCategory.MONSTER) continue;
            if (!(t.create(level) instanceof Mob m)) continue;
            worth.put(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t).toString(), SkillService.worth(m, p));
        }
        for (var c : io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.all().entrySet())
            for (var r : c.getValue().unitRoles()) {
                Mob m = Garrison.spawnUnit(level, r, h.absolutePos(new BlockPos(4, 1, 4)), null);
                worth.put("~" + c.getKey().getPath() + "/" + r.id(), SkillService.worth(m, p));
                m.discard();
            }
        worth.forEach((k, v) -> RebuildRome.LOGGER.info("[Worth] {} {}", k, v));
        double zombie = worth.get("minecraft:zombie"), enderman = worth.get("minecraft:enderman"), warden = worth.get("minecraft:warden");
        h.assertTrue(zombie >= 4 && zombie < enderman && enderman < warden, zombie + " " + enderman + " " + warden);
        h.assertTrue(worth.get("~roman/velites") > zombie && worth.get("~roman/praetoriani") > 1.8 * worth.get("~roman/velites"), "soldiers");
        h.succeed();
    }
}
