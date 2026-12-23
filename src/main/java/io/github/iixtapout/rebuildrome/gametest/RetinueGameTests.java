package io.github.iixtapout.rebuildrome.gametest;

import com.mojang.authlib.GameProfile;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.retinue.RetinueNetwork;
import io.github.iixtapout.rebuildrome.retinue.RetinueRegistry;
import io.github.iixtapout.rebuildrome.retinue.RetinueRules;
import io.github.iixtapout.rebuildrome.retinue.RetinueService;
import io.github.iixtapout.rebuildrome.retinue.RetinueState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RetinueGameTests {
    private static final class Master extends FakePlayer {
        Master(GameTestHelper h, double x, double z) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "Imperator"));
            Vec3 p = h.absoluteVec(new Vec3(x, 1, z));
            setPos(p.x, p.y, p.z);
            setOnGround(true);
            getAbilities().instabuild = true;                             // no town here: creative masters pay nothing
        }

        /** Fake players cannot ride; for the guards it is enough that he seems to. */
        net.minecraft.world.entity.Entity seat;

        @Override public net.minecraft.world.entity.Entity getVehicle() { return seat; }
        @Override public boolean isCreative() { return true; }
        @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource s) { return false; }
    }

    private static LivingEntity live(ServerLevel l, RetinueState.Companion c) {
        return RetinueService.live(l.getServer(), c);
    }

    /** Definitions, texts and gear exist; every trait can be reached. */
    @GameTest(template = "empty")
    public static void retinue_is_complete(GameTestHelper h) {
        var all = RetinueRegistry.INSTANCE.all();
        h.assertTrue(all.size() == 4 && RetinueRegistry.INSTANCE.horse() != null, "places: " + all.size());
        for (String lang : new String[]{"de_de", "en_us"}) {
            com.google.gson.JsonObject t;
            try (var in = new java.io.InputStreamReader(RetinueGameTests.class.getResourceAsStream("/assets/rebuildrome/lang/" + lang + ".json"), java.nio.charset.StandardCharsets.UTF_8)) {
                t = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            for (var b : io.github.iixtapout.rebuildrome.retinue.MountBreed.Registry.INSTANCE.all()) {
                for (String x : new String[]{"", ".short", ".desc"}) h.assertTrue(t.has("rebuildrome.mount." + b.id() + x), "no text " + b.id() + x);
                for (String x : b.peoples()) h.assertTrue(t.has("rebuildrome.stable.at." + x), "no seller " + x);
                h.assertTrue(b.bonus().keySet().stream().allMatch(x -> RetinueRegistry.INSTANCE.byId(b.mount()).trait(x) != null), "unknown trait of " + b.id());
            }
            for (var d : all) {
                h.assertTrue(t.has("rebuildrome.retinue." + d.id()), "no name " + d.id());
                for (var x : d.traits()) h.assertTrue(t.has("rebuildrome.retinue.trait." + x.id()) && t.has("rebuildrome.retinue.trait." + x.id() + ".desc"), "no text " + x.id());
            }
        }
        for (var d : all) {
            int ranks = 0;
            for (var x : d.traits()) {
                ranks += x.ranks();
                h.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(x.icon())), "no icon " + x.icon());
                h.assertTrue(x.level() <= RetinueRules.MAX_LEVEL, x.id() + " can never be learnt");
            }
            h.assertTrue(ranks > RetinueRules.MAX_LEVEL, d.id() + ": there must be something to choose");
            for (var g : d.gear()) for (String s : g.loadout()) {
                String spec = s.replace("{dye}", "purple").replace("{hex}", "5B1F6B");
                h.assertTrue(!io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.stack(spec).isEmpty(), "no gear " + spec);
                for (var deco : io.github.iixtapout.rebuildrome.military.gear.GearSpec.parse(spec).decorations())
                    h.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(deco.item())), "no decoration " + deco.item());
            }
        }
        h.succeed();
    }

    /** A deadly blow only wounds a bodyguard: he leaves the field, mends, and is there again when called. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void bodyguards_do_not_die(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Master p = new Master(h, 12, 12);
        var c = RetinueService.hire(p, "custos_scuti").orElseThrow(() -> new GameTestAssertException("not hired"));
        h.assertTrue(RetinueService.hire(p, "custos_scuti").isEmpty(), "the same guard twice");
        Mob g = (Mob) live(level, c);
        h.assertTrue(g != null && g.getMaxHealth() == 80 && Integrations.units().isOwnedBy(g, p.getUUID()), "guard: " + g);
        UUID first = g.getUUID();
        g.hurt(level.damageSources().generic(), 1000);
        h.runAfterDelay(3, () -> {
            h.assertTrue(c.wounded() && live(level, c) == null && level.getEntity(first) == null, "still there");
            h.assertTrue(g.getHealth() >= 1, "he died: " + g.getHealth());
            h.assertTrue(!RetinueService.call(p, c), "a wounded man came");
            c.healedAt = level.getServer().overworld().getGameTime();                 // time flies
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(!c.wounded(), "not healed");
            RetinueService.call(p, c);
            Mob again = (Mob) live(level, c);
            h.assertTrue(again != null && again.distanceTo(p) < 12 && Integrations.units().isOwnedBy(again, p.getUUID()), "did not come: " + again);
            h.assertTrue(again.getHealth() == again.getMaxHealth(), "health " + again.getHealth() + " of " + again.getMaxHealth());
            h.assertTrue(!again.getMainHandItem().isEmpty() && !again.getOffhandItem().isEmpty(), "lost his gear");
            again.discard();
            h.succeed();
        });
    }

    /** The shield guard takes part of the blow, victories bring ranks, traits change him, old copies vanish. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bodyguards_protect_and_learn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Master p = new Master(h, 12, 12);
        var c = RetinueService.hire(p, "custos_scuti").orElseThrow(() -> new GameTestAssertException("not hired"));
        Mob g = (Mob) live(level, c);
        String gauls = Integrations.factions().createAiFaction("Retinue Gauls", "gallic").orElse(null);
        Mob foe = Garrison.spawnUnit(level, TacticsGameTests.culture("gallic").unitRoles().getFirst(), h.absolutePos(new BlockPos(14, 1, 14)), gauls);
        foe.setNoAi(true);
        g.setNoAi(true);
        g.moveTo(p.getX() + 1, p.getY(), p.getZ());
        float before = g.getHealth();
        var ev = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(foe), 20));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(ev);
        h.assertTrue(Math.abs(ev.getAmount() - 18) < 0.01 && g.getHealth() < before, "shield: " + ev.getAmount() + ", guard " + g.getHealth());
        h.assertTrue(RetinueService.learn(level.getServer(), c, "robur") == RetinueRules.Answer.OK && g.getMaxHealth() == 90, "robur: " + g.getMaxHealth());
        h.assertTrue(RetinueService.learn(level.getServer(), c, "robur") == RetinueRules.Answer.NO_POINTS, "a point too many");
        RetinueService.gain(level.getServer(), c, 40);
        h.assertTrue(c.level() == 2 && g.getMaxHealth() == 94, "rank 2: " + g.getMaxHealth());
        foe.hurt(level.damageSources().playerAttack(p), 1000);                   // half of his master's victories count for him
        h.assertTrue(c.xp > 43, "no experience: " + c.xp);
        RetinueService.unlearn(level.getServer(), c, "robur");
        h.assertTrue(g.getMaxHealth() == 84 && RetinueRules.free(c.level(), c.ranks) == 2, "unlearn: " + g.getMaxHealth());
        // a copy from an unloaded chunk is not let in
        var tag = new net.minecraft.nbt.CompoundTag();
        g.saveAsPassenger(tag);
        RetinueService.dismiss(p, c);
        h.assertTrue(live(level, c) == null, "still there after dismissal");
        tag.putUUID("UUID", UUID.randomUUID());
        var copy = EntityType.loadEntityRecursive(tag, level, e -> e);
        level.addFreshEntity(copy);
        h.assertTrue(level.getEntity(copy.getUUID()) == null, "an old copy came in");
        h.assertTrue(!RetinueNetwork.menu(p).getList("places", 10).isEmpty(), "menu");
        h.succeed();
    }

    /** The guards mount with their master, stay in the saddle, and get off with him; their horses are gone then. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void bodyguards_ride_with_their_master(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Master p = new Master(h, 12, 12);
        java.util.List<RetinueState.Companion> guards = new java.util.ArrayList<>();
        for (String id : new String[]{"custos_scuti", "custos_gladii"}) guards.add(RetinueService.hire(p, id).orElseThrow(() -> new GameTestAssertException("not hired")));
        for (var c : guards) h.assertTrue(live(level, c).getPersistentData().getCompound("rebuildrome_unit").getString("ability").equals("pilum"), c.id + " has no pila");
        Horse own = h.spawn(EntityType.HORSE, 13, 1, 13);
        own.setTamed(true);
        h.runAfterDelay(5, () -> {
            p.seat = own;
            RetinueService.ride(p);
            for (var c : guards) h.assertTrue(live(level, c).getVehicle() instanceof Horse x && !x.getBodyArmorItem().isEmpty(), c.id + " on foot");
        });
        h.runAfterDelay(80, () -> {
            for (var c : guards) h.assertTrue(live(level, c).getVehicle() instanceof Horse, c.id + " fell off");
            p.seat = null;
            RetinueService.ride(p);
            for (var c : guards) {
                h.assertTrue(!live(level, c).isPassenger() && c.mount == null, c.id + " still rides");
                live(level, c).discard();
            }
            h.assertTrue(level.getEntitiesOfClass(Horse.class, own.getBoundingBox().inflate(30), x -> x != own && x.getPersistentData().contains(RetinueService.MOUNT_TAG)).isEmpty(), "horses left behind");
            h.succeed();
        });
    }

    /** Any tame horse becomes the own one, wears any armour, carries nobody else, and cannot be killed. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void own_horse_comes_when_called(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Master p = new Master(h, 12, 12);
        Horse wild = h.spawn(EntityType.HORSE, 13, 1, 13);
        h.assertTrue(RetinueService.claim(p, wild).isEmpty(), "a wild horse");
        wild.setTamed(true);
        wild.equipSaddle(new ItemStack(Items.SADDLE), null);
        var c = RetinueService.claim(p, wild).orElseThrow(() -> new GameTestAssertException("not claimed"));
        h.assertTrue(wild.getMaxHealth() >= 34 && wild.getAttributeValue(Attributes.MOVEMENT_SPEED) >= 0.27 - 1e-6, "too weak: " + wild.getMaxHealth());
        for (String a : new String[]{"minecraft:leather_horse_armor", "minecraft:diamond_horse_armor", "magistuarmory:barding", "magistuarmory:chainmail_horse_armor"}) {
            ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(a)));
            h.assertTrue(!s.isEmpty() && wild.isBodyArmorItem(s), "cannot wear " + a);
        }
        wild.setBodyArmorItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("magistuarmory:barding"))));
        RetinueService.recolor(level.getServer(), c, "blue");
        h.assertTrue(wild.getBodyArmorItem().get(net.minecraft.core.component.DataComponents.BASE_COLOR) == net.minecraft.world.item.DyeColor.BLUE, "caparison not blue");
        Mob rider = Garrison.spawnUnit(level, TacticsGameTests.culture("roman").unitRoles().getFirst(), h.absolutePos(new BlockPos(10, 1, 10)), null);
        h.assertTrue(!rider.startRiding(wild, true), "a stranger in the saddle");
        rider.discard();
        wild.hurt(level.damageSources().generic(), 1000);
        h.runAfterDelay(3, () -> {
            h.assertTrue(c.wounded() && live(level, c) == null, "the horse is still there");
            c.healedAt = level.getServer().overworld().getGameTime();
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(!c.wounded() && live(level, c) == null, "a horse waits for the whistle");
            RetinueService.whistle(p);
            h.assertTrue(live(level, c) instanceof Horse horse && horse.isSaddled() && !horse.getBodyArmorItem().isEmpty() && horse.getHealth() == horse.getMaxHealth(), "horse: " + live(level, c));
            live(level, c).discard();
            h.succeed();
        });
    }

    /** Each bodyguard, fresh in service, beats an ordinary Praetorian (log {@code [Guard]}). */
    @GameTest(template = "empty", timeoutTicks = 2400, batch = "guard_duel")
    public static void bodyguards_beat_praetorians(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String foes = Integrations.factions().createAiFaction("Guard Foes", "roman").orElse(null);
        var role = TacticsGameTests.culture("roman").unitRoles().stream().filter(r -> r.id().equals("praetoriani")).findFirst().orElseThrow();
        java.util.List<Mob[]> pairs = new java.util.ArrayList<>();
        java.util.List<RetinueState.Companion> guards = new java.util.ArrayList<>();
        int i = 0;
        for (String id : new String[]{"custos_scuti", "custos_gladii"}) {
            Master p = new Master(h, 6 + i * 12, 4);
            var c = RetinueService.hire(p, id).orElseThrow(() -> new GameTestAssertException("not hired"));
            Mob g = (Mob) live(level, c), f = Garrison.spawnUnit(level, role, h.absolutePos(new BlockPos(6 + i * 12, 1, 10)), foes);
            Integrations.units().setAggressive(f);
            pairs.add(new Mob[]{g, f});
            guards.add(c);
            i++;
        }
        h.onEachTick(() -> {
            for (Mob[] x : pairs) if (!x[0].isRemoved()) io.github.iixtapout.rebuildrome.retinue.RetinueCombat.strike(x[0], level.getGameTime());
            for (Mob[] x : pairs) if (x[0].isAlive() && x[1].isAlive() && h.getTick() % 20 == 0) { x[0].setTarget(x[1]); x[1].setTarget(x[0]); }
        });
        h.succeedWhen(() -> {
            for (int k = 0; k < 2; k++) h.assertTrue(!pairs.get(k)[1].isAlive() || guards.get(k).wounded(), "still fighting");
            for (int k = 0; k < 2; k++) RebuildRome.LOGGER.info("[Guard] {}: {} of {} left after {} s", guards.get(k).id, guards.get(k).wounded() ? 0 : pairs.get(k)[0].getHealth(), pairs.get(k)[0].getMaxHealth(), h.getTick() / 20);
            for (int k = 0; k < 2; k++) {
                if (guards.get(k).wounded()) throw new IllegalStateException(guards.get(k).id + " lost");
                pairs.get(k)[0].discard();
            }
        });
    }
}
