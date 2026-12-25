package io.github.iixtapout.rebuildrome.gametest;

import com.mojang.authlib.GameProfile;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Not a test but a measurement: how a player in different equipment fares against every kind of soldier. The player is a
 * plain fighter: walks up to the nearest enemy, strikes whenever the weapon is ready, every second blow is a critical
 * hit, no potions, no retreat, full stomach. Only runs with {@code ./gradlew runGameTestServer -PplayerBalance[=roman]};
 * results in the log as {@code [Duel]}.
 */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlayerBalanceTests {
    private static final String FILTER = System.getProperty("rebuildrome.playerBalance", "false");
    private static final int RUNS = 3, LIMIT = 1600;
    private static final int[] CROWDS = {2, 3, 4, 6, 8, 10, 12, 16, 20};
    /** {@code -PplayerKits=legends}: only equipment with this in its name. */
    private static final String KIT = System.getProperty("rebuildrome.playerKits", "");

    private record Kit(String name, List<String> gear, int protection, int sharpness, boolean shield, String... skills) {}

    private static List<String> set(String m) { return List.of("minecraft:" + m + "_helmet", "minecraft:" + m + "_chestplate", "minecraft:" + m + "_leggings", "minecraft:" + m + "_boots", "minecraft:" + m + "_sword"); }

    private static final List<String> LEGIONARY = List.of("antiquelegacy:gallea", "antiquelegacy:segmentata", "antiquelegacy:iron_roman_greaves", "antiquelegacy:sandals", "antiquelegacy:iron_gladius");
    private static final List<String> LEGENDS = List.of("legend:galea_plutonis", "legend:leonis_pellis", "minecraft:diamond_leggings", "legend:talaria", "legend:gladius_romuli", "legend:ancile");
    private static final String[] SIXTY = {"constitutio 5", "recreatio 3", "robur 4", "medicus 2", "spiritus_ultimus 1", "armatura 5", "duritia 4",
                    "stabilitas 4", "sub_scuto 3", "murus 1", "ars_gladii 5", "celeritas 4", "ictus_gravis 4", "sanguis 4", "carnifex 3", "furor 2", "pes_velox 5", "declinatio 1"};
    private static List<String> part(int i, String other) { var l = new ArrayList<>(LEGENDS); l.set(i, other); return l; }
    private static final List<Kit> KITS = List.of(
            new Kit("iron", set("iron"), 0, 0, false),
            new Kit("iron+shield", set("iron"), 0, 0, true),
            new Kit("diamond", set("diamond"), 0, 0, false),
            new Kit("legionary", LEGIONARY, 0, 0, false),
            new Kit("diamond IV/V", set("diamond"), 4, 5, false),
            new Kit("netherite IV/V", set("netherite"), 4, 5, false),
            // what the old tombs hold: weapon, shield, helmet, cuirass and shoes of legend
            new Kit("legends", LEGENDS, 0, 0, false),
            new Kit("legends, no shield", LEGENDS.subList(0, 5), 0, 0, false),
            new Kit("netherite IV/V+shield", set("netherite"), 4, 5, true),
            // a player after a dozen battles, and one who has seen it all (20 and 60 points for fighting on foot)
            new Kit("diamond, 20 points", set("diamond"), 0, 0, false, "constitutio 5", "armatura 4", "ars_gladii 5", "celeritas 3", "sanguis 3"),
            new Kit("netherite, 60 points", set("netherite"), 4, 5, false, SIXTY),
            new Kit("legends, 60 points", LEGENDS, 0, 0, false, SIXTY),
            new Kit("netherite+shield, 60 points", set("netherite"), 4, 5, true, SIXTY),
            // [part]: which of the five makes the difference
            new Kit("[part] no ancile", LEGENDS.subList(0, 5), 0, 0, true, SIXTY),
            new Kit("[part] netherite sword", part(4, "minecraft:netherite_sword"), 4, 5, false, SIXTY),
            new Kit("[part] netherite chestplate", part(1, "minecraft:netherite_chestplate"), 4, 5, false, SIXTY),
            new Kit("netherite, gladiator with 90 points", set("netherite"), 4, 5, false, "constitutio 5", "recreatio 3", "robur 4", "medicus 2", "spiritus_ultimus 1", "armatura 5", "duritia 4",
                    "stabilitas 4", "sub_scuto 3", "ictus_scuti 3", "murus 1", "ars_gladii 5", "celeritas 4", "ictus_gravis 4", "sanguis 4", "carnifex 3", "furor 2", "incursus 3", "fomentum 3",
                    "pes_velox 5", "declinatio 4", "turbo 1", "saevitia 3", "pugnator 2", "cutis_dura 3", "plausus 3"));

    /** A real player as far as fighting goes (armour, cooldown, food, crits), only without a client. */
    static final class Duelist extends FakePlayer {
        Duelist(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "Duelist"));
            new io.netty.channel.embedded.EmbeddedChannel(connection.getConnection());   // mods ask the channel what the client supports
            try {
                var f = net.minecraft.server.level.ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                f.setAccessible(true);
                f.setInt(this, 0);
            } catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
        }

        /** The test connection moves nobody. */
        @Override public void teleportTo(ServerLevel to, double x, double y, double z, float yaw, float pitch) { moveTo(x, y, z, yaw, pitch); }
        @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return true; }
    }

    private record Fight(String unit, CultureDefinition.UnitRole role, String culture, Kit kit, int foes) {}

    private static List<Fight> plan;
    private static int at, run, started, wins, hits;
    private static double health, foeLeft, ticks;
    private static Duelist player;
    private static List<Mob> foes = List.of();
    private static String faction;
    private static final Map<String, StringBuilder> rows = new LinkedHashMap<>();

    @GameTest(template = "empty", timeoutTicks = 4000000, batch = "player_balance")
    public static void duels(GameTestHelper h) {
        if (FILTER.equals("false")) { h.succeed(); return; }
        TacticsGameTests.floor(h);
        ServerLevel level = h.getLevel();
        if (FILTER.equals("sheet")) { sheet(h, level); return; }
        plan = new ArrayList<>();
        for (var c : new java.util.TreeMap<>(CultureRegistry.INSTANCE.all()).entrySet()) {
            String culture = c.getKey().getPath();
            for (var r : c.getValue().unitRoles()) {
                String name = culture + "/" + r.id();
                if (!wanted(name)) continue;
                for (Kit k : KITS) if (java.util.Arrays.stream(KIT.split(",")).anyMatch(k.name::contains)) plan.add(new Fight(name, r, culture, k, 1));
            }
        }
        for (var g : new java.util.TreeMap<>(io.github.iixtapout.rebuildrome.arena.Gladiator.Registry.INSTANCE.all()).values())
            if (wanted("gladiator/" + g.id())) for (Kit k : KITS) if (java.util.Arrays.stream(KIT.split(",")).anyMatch(k.name::contains)) plan.add(new Fight("gladiator/" + g.id(), g.unit(), "gladiator", k, 1));
        for (String u : List.of("roman/hastati", "gallic/warrior", "greek/hoplite", "roman/praetoriani", "scythian/horse_archer", "roman/equites", "scythian/archer")) {
            if (!wanted(u)) continue;
            String culture = u.split("/")[0];
            var role = CultureRegistry.INSTANCE.all().entrySet().stream().filter(e -> e.getKey().getPath().equals(culture)).findFirst().orElseThrow().getValue()
                    .unitRoles().stream().filter(r -> r.id().equals(u.split("/")[1])).findFirst().orElseThrow();
            for (Kit k : KITS) if (java.util.Arrays.stream(KIT.split(",")).anyMatch(k.name::contains)) for (int n : CROWDS) plan.add(new Fight(u, role, culture, k, n));
        }
        at = run = wins = 0;
        rows.clear();
        RebuildRome.LOGGER.info("[Duel] difficulty {}, {} pairings", level.getDifficulty(), plan.size());
        TacticsGameTests.loop(() -> tick(h, level));
    }

    /** {@code -PplayerBalance=hastati,gallic/}: only units with one of these in their name. */
    private static boolean wanted(String unit) { return FILTER.equals("true") || java.util.Arrays.stream(FILTER.split(",")).anyMatch(unit::contains); }

    private static boolean tick(GameTestHelper h, ServerLevel level) {
        if (at >= plan.size()) {
            rows.forEach((k, v) -> RebuildRome.LOGGER.info("[Duel] {}{}", k, v));
            h.succeed();
            return true;
        }
        Fight f = plan.get(at);
        if (player == null) { begin(h, level, f); return false; }
        int took = (int) h.getTick() - started;
        if (took == 10) stats(f);
        foes.forEach(m -> { if (m.isAlive() && m.getTarget() != player) m.setTarget(player); });
        fight(player, foes);
        boolean dead = player.getHealth() <= 0, won = foes.stream().noneMatch(Mob::isAlive);
        if (!dead && !won && took < LIMIT) return false;
        if (won) { wins++; health += player.getHealth(); }
        else foeLeft += foes.stream().mapToDouble(m -> m.isAlive() ? m.getHealth() / m.getMaxHealth() : 0).sum() / foes.size();
        ticks += took;
        end(h, level);
        if (++run < RUNS) return false;
        report(f);
        run = wins = 0;
        health = foeLeft = ticks = 0;
        at++;
        // crowds: once a number is too many, larger numbers need no fight
        while (at < plan.size() && f.foes > 1 && lastLost && plan.get(at).foes > f.foes && plan.get(at).kit == f.kit && plan.get(at).unit.equals(f.unit)) at++;
        return false;
    }

    private static boolean lastLost;

    private static void report(Fight f) {
        lastLost = wins * 2 < RUNS;
        String cell = f.kit.name + (wins > 0 ? String.format(Locale.ROOT, " %d/%d ♥%.0f", wins, RUNS, health / wins) : String.format(Locale.ROOT, " 0/%d foe %.0f%%", RUNS, foeLeft / RUNS * 100))
                + String.format(Locale.ROOT, " %.0fs", ticks / RUNS / 20);
        rows.computeIfAbsent((f.foes > 1 ? "crowd " : "") + f.unit + (f.foes > 1 ? " | " + f.kit.name : ""), k -> new StringBuilder())
                .append(" | ").append(f.foes > 1 ? f.foes + "×: " + cell.substring(f.kit.name.length() + 1) : cell);
        RebuildRome.LOGGER.info("[Duel] … {} {}× against {}", f.unit, f.foes, cell);
    }

    private static void begin(GameTestHelper h, ServerLevel level, Fight f) {
        FactionAccess fa = Integrations.factions();
        if (faction == null) faction = fa.createAiFaction("Duel", f.culture.equals("gladiator") ? "roman" : f.culture).orElseThrow();
        foes = f.culture.equals("gladiator") ? new ArrayList<>(List.of(io.github.iixtapout.rebuildrome.military.Garrison.spawnUnit(level, f.role, h.absolutePos(new net.minecraft.core.BlockPos(22, 1, 26)), faction)))
                : TacticsGameTests.troop(h, f.culture, faction, 16, 26, f.role.id(), f.foes);
        for (Mob m : foes) {
            if (TacticsGameTests.rider(m)) TacticsGameTests.horse(h, m);
            m.setPersistenceRequired();
        }
        player = new Duelist(level);
        Vec3 p = h.absoluteVec(new Vec3(22, 1, 8));
        player.moveTo(p.x, p.y, p.z, 0, 0);
        var ench = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (String id : f.kit.gear) {
            boolean legend = id.startsWith("legend:");
            ItemStack s = legend ? io.github.iixtapout.rebuildrome.tomb.Legend.Registry.INSTANCE.all().get(id.substring(7)).stack(level.registryAccess()) : UnitOutfitter.stack(id);
            if (s.isEmpty()) { RebuildRome.LOGGER.warn("[Duel] missing {}", id); continue; }
            EquipmentSlot slot = player.getEquipmentSlotForItem(s);
            if (legend) { player.setItemSlot(slot, s); continue; }
            enchant(s, ench, slot.isArmor() ? Enchantments.PROTECTION : Enchantments.SHARPNESS, slot.isArmor() ? f.kit.protection : f.kit.sharpness);
            player.setItemSlot(slot, s);
        }
        if (f.kit.shield) player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(12);
        level.addFreshEntity(player);
        io.github.iixtapout.rebuildrome.skill.SkillService.setGlory(player, f.kit.skills.length == 0 ? 0 : 1e6);
        for (String sk : f.kit.skills) for (int i = Integer.parseInt(sk.split(" ")[1]); i > 0; i--)
            if (io.github.iixtapout.rebuildrome.skill.SkillService.learn(player, sk.split(" ")[0]) != io.github.iixtapout.rebuildrome.skill.SkillRules.Answer.OK)
                RebuildRome.LOGGER.warn("[Duel] cannot learn {}", sk);
        player.doTick();                                                // applies the attributes of the equipment
        player.setHealth(player.getMaxHealth());
        started = (int) h.getTick();
        hits = 0;
    }

    /**
     * {@code -PplayerBalance=sheet}: what the soldiers are made of. Recruits rolls health and strength anew for every man,
     * so the values are means of 24 men (log: {@code [Sheet]}, health with the weakest and the strongest).
     */
    private static void sheet(GameTestHelper h, ServerLevel level) {
        FactionAccess fa = Integrations.factions();
        List<Runnable> steps = new ArrayList<>();
        for (var c : new java.util.TreeMap<>(CultureRegistry.INSTANCE.all()).entrySet()) {
            String culture = c.getKey().getPath(), men = fa.createAiFaction("Sheet " + culture, culture).orElseThrow();
            for (var r : c.getValue().unitRoles()) {
                List<Mob> troop = new ArrayList<>();
                steps.add(() -> { for (int i = 0; i < 24; i++) troop.addAll(TacticsGameTests.troop(h, culture, men, 4 + i, 26, r.id(), 1)); });
                steps.add(() -> {
                    java.util.function.Function<net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>, java.util.DoubleSummaryStatistics> of =
                            a -> troop.stream().filter(m -> m.getAttribute(a) != null).mapToDouble(m -> m.getAttributeValue(a)).summaryStatistics();
                    var hp = of.apply(Attributes.MAX_HEALTH);
                    RebuildRome.LOGGER.info(String.format(Locale.ROOT, "[Sheet] %s/%s;%s;tier %d;health %.0f (%.0f-%.0f);armour %.1f;toughness %.1f;damage %.1f;speed %.3f;knockback %.2f;elite %s;ability %s;ammo %d",
                            culture, r.id(), r.role(), r.minTier(), hp.getAverage(), hp.getMin(), hp.getMax(), of.apply(Attributes.ARMOR).getAverage(), of.apply(Attributes.ARMOR_TOUGHNESS).getAverage(),
                            of.apply(Attributes.ATTACK_DAMAGE).getAverage(), of.apply(Attributes.MOVEMENT_SPEED).getAverage(), of.apply(Attributes.KNOCKBACK_RESISTANCE).getAverage(), r.elite(), r.ability(), r.ammo()));
                    troop.forEach(Entity::discard);
                });
            }
        }
        TacticsGameTests.loop(() -> {
            if (h.getTick() % 10 != 0) return false;
            if (steps.isEmpty()) { h.succeed(); return true; }
            steps.removeFirst().run();
            return false;
        });
    }

    private static void stats(Fight f) {
        Mob one = foes.getFirst();
        if (f.foes == 1 && run == 0) RebuildRome.LOGGER.info(String.format(Locale.ROOT, "[Stats] %-24s health %.0f armour %.0f toughness %.1f damage %.1f speed %.2f weapon %s %s",
                f.unit, one.getMaxHealth(), one.getAttributeValue(Attributes.ARMOR), one.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                one.getAttributeValue(Attributes.ATTACK_DAMAGE), one.getAttributeValue(Attributes.MOVEMENT_SPEED), one.getMainHandItem().getItem(), one.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("ability")));
    }

    private static void enchant(ItemStack s, net.minecraft.core.Registry<Enchantment> reg, ResourceKey<Enchantment> key, int lvl) {
        if (lvl > 0) s.enchant(reg.getHolderOrThrow(key), lvl);
    }

    /** One tick of the plain fighter. */
    /** One tick of an average player with sword and shield: walks up, strikes when ready, holds the shield up in between. */
    static void fight(FakePlayer player, List<? extends Mob> foes) {
        if (player.invulnerableTime > 0) player.invulnerableTime--;      // the rest of ServerPlayer.tick, which a FakePlayer skips
        player.doTick();
        LivingEntity foe = foes.stream().filter(m -> m.isAlive() && !m.isSleeping() && m.getPose() != net.minecraft.world.entity.Pose.SLEEPING).min(Comparator.comparingDouble(m -> m.distanceToSqr(player))).orElse(null);
        if (foe == null || player.getHealth() <= 0) return;
        double dx = foe.getX() - player.getX(), dz = foe.getZ() - player.getZ(), dist = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.setYRot(yaw); player.setYHeadRot(yaw); player.yBodyRot = yaw;
        Vec3 knock = player.getDeltaMovement();
        double reach = player.entityInteractionRange() + foe.getBbWidth() / 2 - 0.2, want = dist > reach * 0.8 ? 0.28 : 0;
        boolean ready = player.getAttackStrengthScale(0.5f) > 0.95f, near = dist < reach;
        if (player.getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem) {      // shield up until the weapon is ready
            if (ready && near) player.stopUsingItem();
            else if (!player.isUsingItem() && !player.getCooldowns().isOnCooldown(player.getOffhandItem().getItem())) player.startUsingItem(InteractionHand.OFF_HAND);
            if (player.isUsingItem()) want *= 0.35;
        }
        player.move(MoverType.SELF, new Vec3(knock.x + (dist > 0.01 ? dx / dist * want : 0), knock.y - 0.08, knock.z + (dist > 0.01 ? dz / dist * want : 0)));
        player.setDeltaMovement(knock.x * 0.6, player.onGround() ? 0 : (knock.y - 0.08) * 0.98, knock.z * 0.6);
        if (ready && near && player.hasLineOfSight(foe)) {
            boolean ground = player.onGround(), crit = hits++ % 2 == 1;
            player.setSprinting(false);
            if (crit) { player.setOnGround(false); player.fallDistance = 0.3f; }
            player.attack(foe);
            player.setOnGround(ground); player.fallDistance = 0;
            player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private static void end(GameTestHelper h, ServerLevel level) {
        foes.forEach(Entity::discard);
        player.discard();
        player = null;
        level.getEntitiesOfClass(Horse.class, h.getBounds().inflate(30)).forEach(Entity::discard);
        level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, h.getBounds().inflate(30)).forEach(Entity::discard);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, h.getBounds().inflate(30)).forEach(Entity::discard);
    }
}
