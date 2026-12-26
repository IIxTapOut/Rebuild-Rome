package io.github.iixtapout.rebuildrome.gametest;

import com.mojang.authlib.GameProfile;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.retinue.Legend;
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
        h.assertTrue(all.size() == 5 && RetinueRegistry.INSTANCE.horse() != null, "places: " + all.size());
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

    /** Whatever name the people give the freed gladiator, his gear is worth the same; and a guard with an old name gets the new one. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "legends")
    public static void legends_are_equal(GameTestHelper h) {
        Master p = new Master(h, 4, 4);
        ServerLevel level = h.getLevel();
        var hero = java.util.Arrays.stream(Legend.values()).filter(Legend::gladiator).toList();
        double[][] first = new double[3][];
        Mob m = (Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("recruits:recruit_shieldman")).create(level);
        m.moveTo(p.getX(), p.getY(), p.getZ());
        for (Legend l : hero) for (int stage = 0; stage < 3; stage++) {
            var gear = RetinueRegistry.INSTANCE.byId("rudiarius").gearAt(1 + 4 * stage, l.id());
            h.assertTrue(gear.size() == 6, l + " lacks something at rank " + (1 + 4 * stage));
            double armour = 0, tough = 0, blow = 0;
            for (String spec : gear) {
                var s = io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.stack(spec.replace("{dye}", "purple").replace("{hex}", "5B1F6B"));
                h.assertTrue(!s.isEmpty(), "no such piece: " + spec);
                for (var e : s.getAttributeModifiers().modifiers()) {
                    if (e.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)) armour += e.modifier().amount();
                    if (e.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS)) tough += e.modifier().amount();
                    if (e.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) blow += e.modifier().amount();
                }
            }
            RebuildRome.LOGGER.info("[Legend] {} stage {}: armour {}, toughness {}, blow {}", l.id(), stage + 1, armour, tough, blow);
            if (first[stage] == null) first[stage] = new double[]{armour, tough, blow};
            h.assertTrue(Math.abs(armour - first[stage][0]) <= 1.5 && Math.abs(blow - first[stage][2]) <= 1, l + " is not like the others at stage " + (stage + 1) + ": " + armour + "/" + blow);
        }
        RetinueService.freed(p, "Ambiorix", 300, "thraex", "gallic#3");
        var c = RetinueState.get(level.getServer()).of(p.getUUID(), "rudiarius");
        h.assertTrue(c != null && c.name.equals("Spartacus") && c.past.equals("Ambiorix") && RetinueService.look(c).equals("gallic#3") && c.level() == 4, "not Spartacus");
        var g = RetinueService.hire(p, "custos_gladii").orElseThrow(() -> new GameTestAssertException("not hired"));
        h.assertTrue(g.name.equals("Siccius Dentatus"), g.name);
        g.legend = "";
        g.name = "Aulus Lupus";
        RetinueService.christen(p, g);
        h.assertTrue(g.name.equals("Siccius Dentatus") && g.legend.equals("dentatus"), "still " + g.name);
        g.legend = "";
        g.name = "Obelix";
        RetinueService.christen(p, g);
        h.assertTrue(g.name.equals("Obelix") && g.legend.equals("dentatus"), "his own name is gone");
        for (var x : java.util.List.of(c, g)) if (live(level, x) != null) live(level, x).discard();
        h.succeed();
    }

    private static final int RUNS = Integer.getInteger("rebuildrome.guardBalance", 0);

    /**
     * Not a test but a measurement ({@code -PguardBalance=<runs>}, log {@code [Guard]}): each bodyguard, fresh and at the highest rank with all
     * his points, alone against one to eight of the best men of every people. Once a number is too many, larger ones need no fight.
     */
    @GameTest(template = "empty", timeoutTicks = 4000000, batch = "guard_balance")
    public static void bodyguards_against_the_best(GameTestHelper h) {
        if (RUNS <= 0) { h.succeed(); return; }
        TacticsGameTests.floor(h);
        ServerLevel level = h.getLevel();
        record Bout(String guard, int rank, String culture, String unit, int foes) {}
        java.util.List<Bout> plan = new java.util.ArrayList<>();
        for (String g : new String[]{"custos_scuti", "custos_gladii", "rudiarius"}) for (int rank : new int[]{1, 12})
            for (String u : new String[]{"roman/praetoriani", "roman/hastati", "greek/spartiates", "gallic/warrior", "gallic/soldurii", "germanic/berserker", "thracian/rhomphaiai", "scythian/cataphract", "illyrian/ardiaioi",
                    "carthaginian/sacred_band", "egyptian/pharaoh_guard"})
                for (int n : new int[]{1, 2, 3, 4, 5, 6, 8}) if ((g + "_" + rank + "_" + u + "_").contains(System.getProperty("rebuildrome.guardFilter", ""))) plan.add(new Bout(g, rank, u.split("/")[0], u.split("/")[1], n));
        int[] at = {0, 0, 0, 0};                                         // bout, run, tick, victories
        double[] left = {0};
        Object[] now = new Object[3];                                    // companion, guard, foes
        TacticsGameTests.loop(() -> {
            if (at[0] >= plan.size()) { h.succeed(); return true; }
            Bout b = plan.get(at[0]);
            if (at[2]++ == 0) {
                Master p = new Master(h, 22, 14);
                if (b.guard.equals("rudiarius")) RetinueService.freed(p, "Celadus", 0, "murmillo", "");                 // nobody can hire him
                var c = b.guard.equals("rudiarius") ? RetinueState.get(level.getServer()).of(p.getUUID(), b.guard) : RetinueService.hire(p, b.guard).orElseThrow(() -> new GameTestAssertException("not hired"));
                if (b.rank > 1) {
                    RetinueService.gain(level.getServer(), c, RetinueRules.experience(b.rank));
                    for (var t : c.def().traits()) while (RetinueRules.free(c.level(), c.ranks) > 0 && RetinueService.learn(level.getServer(), c, t.id()) == RetinueRules.Answer.OK) { }
                }
                Mob g = (Mob) live(level, c);
                g.moveTo(p.getX(), p.getY(), p.getZ());
                g.setHealth(g.getMaxHealth());
                String foes = Integrations.factions().createAiFaction("Guard " + b.culture, b.culture).orElse(null);
                java.util.List<Mob> men = new java.util.ArrayList<>(TacticsGameTests.troop(h, b.culture, foes, 18, 28, b.unit, b.foes));
                for (Mob m : men) if (TacticsGameTests.rider(m) && !m.isPassenger()) TacticsGameTests.horse(h, m);
                now[0] = c; now[1] = g; now[2] = men;
                return false;
            }
            var c = (RetinueState.Companion) now[0];
            Mob g = (Mob) now[1];
            @SuppressWarnings("unchecked") java.util.List<Mob> men = (java.util.List<Mob>) now[2];
            boolean lost = c.wounded() || g.isRemoved(), won = men.stream().noneMatch(Mob::isAlive);
            if (!lost && !won && at[2] < 2400) {
                io.github.iixtapout.rebuildrome.retinue.RetinueCombat.strike(g, level.getGameTime());
                if (at[2] % 20 == 0) {
                    men.stream().filter(Mob::isAlive).min(java.util.Comparator.comparingDouble(g::distanceToSqr)).ifPresent(g::setTarget);
                    for (Mob m : men) if (m.isAlive()) m.setTarget(g);
                }
                return false;
            }
            if (!won) RebuildRome.LOGGER.info("[Guard] lost: wounded {}, gone {}, {} ticks, {} of {} health, foes {}", c.wounded(), g.isRemoved(), at[2], g.getHealth(), g.getMaxHealth(), men.stream().filter(Mob::isAlive).map(m -> Math.round(m.getHealth()) + "@" + Math.round(m.distanceTo(g))).toList());
            if (won && !lost) { at[3]++; left[0] += g.getHealth() / g.getMaxHealth(); }
            for (Mob m : men) { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); }
            if (!g.isRemoved()) g.discard();
            level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, g.getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
            at[2] = 0;
            if (++at[1] < RUNS) return false;
            RebuildRome.LOGGER.info("[Guard] {} rank {} against {} {}/{}: won {} of {}, {} % health left", b.guard, b.rank, b.foes, b.culture, b.unit, at[3], RUNS, at[3] == 0 ? 0 : Math.round(left[0] / at[3] * 100));
            boolean enough = at[3] * 2 < RUNS;
            at[0]++; at[1] = 0; at[3] = 0; left[0] = 0;
            while (enough && at[0] < plan.size() && plan.get(at[0]).foes > b.foes) at[0]++;
            return false;
        });
    }
}
