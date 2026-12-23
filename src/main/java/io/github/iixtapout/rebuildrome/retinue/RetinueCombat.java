package io.github.iixtapout.rebuildrome.retinue;

import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.retinue.RetinueState.Companion;
import io.github.iixtapout.rebuildrome.skill.ActiveSkills;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What bodyguards and horse do in a fight, and the rule that none of them dies. */
public final class RetinueCombat {
    private RetinueCombat() {}

    /** The shield guard always takes this share of a blow meant for his master, plus the trait "tutela". */
    static final double SHIELD = 0.10;
    static final double BESIDE = 7, HELP = 32;
    /** More strength in the arm for every rank. */
    static final double PER_LEVEL = 0.02;
    private static final int TAUNT_PAUSE = 200, LAST_PAUSE = 2400;

    /** Fell this tick; taken out of the world when the blow is over. */
    private static final Set<UUID> FALLEN = new HashSet<>();
    private static final Map<UUID, Long> TRAMPLED = new HashMap<>();
    /** When each guard last struck. */
    private static final Map<UUID, Long> BLOWS = new HashMap<>();
    static final double SHIELD_BREAK = 0.3, REACH = 3.0;
    private static boolean sharing;

    public static void register(IEventBus bus) {
        bus.addListener(RetinueCombat::onTick);
        bus.addListener(RetinueCombat::onIncoming);
        bus.addListener(EventPriority.LOWEST, RetinueCombat::onDamage);
        bus.addListener(RetinueCombat::onDamaged);
        bus.addListener(RetinueCombat::onBlock);
        bus.addListener(EventPriority.HIGHEST, RetinueCombat::onDeath);
        bus.addListener(RetinueCombat::onJoin);
        bus.addListener(RetinueCombat::onLeave);
        bus.addListener(RetinueCombat::onMount);
        bus.addListener(RetinueCombat::onInteract);
        bus.addListener((ServerStoppedEvent e) -> {
            FALLEN.clear();
            TRAMPLED.clear();
            BLOWS.clear();
            ElephantRide.clear();
            RetinueService.clear();
        });
    }

    /** The player's guards that stand near and are fit. */
    static List<Mob> guards(ServerPlayer p, double range) {
        List<Mob> out = new ArrayList<>();
        for (Companion c : RetinueState.get(p.getServer()).of(p.getUUID())) {
            if (c.wounded() || c.live == null || c.def() == null || c.def().horse()) continue;
            if (p.serverLevel().getEntity(c.live) instanceof Mob m && m.isAlive() && !FALLEN.contains(m.getUUID()) && m.distanceTo(p) <= range) out.add(m);
        }
        return out;
    }

    // ------------------------------------------------------------------ damage

    public static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level)) return;
        Entity attacker = event.getSource().getEntity();
        double m = 1;
        Companion hit = RetinueService.of(target);
        if (hit != null) {
            if (hit.wounded() || FALLEN.contains(target.getUUID()) || attacker != null && attacker.getUUID().equals(hit.owner) && !hit.def().horse()) {
                event.setCanceled(true);                                 // patients are left alone; a stray blow of his master does not count
                return;
            }
            m *= 1 - hit.def().taken() - hit.trait("ferrum");
        }
        Companion by = RetinueService.of(attacker);
        if (by != null && by.def() != null && attacker != target) {
            BLOWS.put(attacker.getUUID(), level.getGameTime());
            m *= 1 + by.def().dealt() + PER_LEVEL * (by.level() - 1) + by.trait("acies");
            if (target.getHealth() < target.getMaxHealth() * 0.35f) m *= 1 + by.trait("exitium");
            if (by.trait("mors") > level.getRandom().nextDouble()) {
                m *= 2;
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 14, 0.3, 0.4, 0.3, 0.3);
            }
        }
        if (attacker instanceof ServerPlayer p && p.getVehicle() != null && target != p) {
            Companion horse = RetinueService.of(p.getVehicle());
            if (horse != null) m *= 1 + horse.trait("audacia");
        }
        if (target instanceof ServerPlayer p && attacker != null && attacker != p && !sharing) {
            for (Mob g : guards(p, BESIDE)) {
                Companion c = RetinueService.of(g);
                if (c.def().trait("tutela") == null || g == attacker) continue;
                double share = SHIELD + c.trait("tutela");
                float his = (float) (event.getAmount() * share);
                m *= 1 - share;
                sharing = true;
                try {
                    g.hurt(event.getSource(), his);
                } finally {
                    sharing = false;
                }
                break;
            }
        }
        if (m != 1) event.setAmount((float) (event.getAmount() * m));
    }

    /** A blow caught by a shield may knock it aside – two shield bearers would else circle each other for minutes. */
    public static void onBlock(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        Entity by = event.getDamageSource().getDirectEntity();
        if (!event.getBlocked() || !(event.getEntity() instanceof Mob m) || RetinueService.of(by) == null || m.getRandom().nextDouble() > SHIELD_BREAK) return;
        io.github.iixtapout.rebuildrome.integration.Integrations.units().disableShield(m);
        m.level().playSound(null, m, SoundEvents.SHIELD_BREAK, SoundSource.NEUTRAL, 0.7f, 1);
    }

    /** A guard never stands idle before his enemy: if he has not struck for a while although he could, he does. */
    private static void strike(ServerPlayer p) {
        long now = p.level().getGameTime();
        for (Mob g : guards(p, HELP)) strike(g, now);
    }

    /** One guard; also called by tests, whose players are in no list. */
    public static void strike(Mob g, long now) {
        LivingEntity t = g.getTarget();
        if (t == null || !t.isAlive() || g.isNoAi() || g.distanceToSqr(t) > REACH * REACH || !g.hasLineOfSight(t)) return;
        if (now - BLOWS.getOrDefault(g.getUUID(), 0L) < io.github.iixtapout.rebuildrome.integration.Integrations.units().attackInterval(g) * 1.5) return;
        BLOWS.put(g.getUUID(), now);
        if (g.isUsingItem()) g.stopUsingItem();
        g.lookAt(t, 180, 60);
        g.swing(InteractionHand.MAIN_HAND);
        g.doHurtTarget(t);
    }

    /** The blow that would kill a companion leaves him with a spark of life. */
    public static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || event.getNewDamage() < e.getHealth() || RetinueService.of(e) == null) return;
        event.setNewDamage(Math.max(0, e.getHealth() - 1));
        FALLEN.add(e.getUUID());
    }

    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        if (RetinueService.of(dead) != null) {
            event.setCanceled(true);
            dead.setHealth(1);
            FALLEN.add(dead.getUUID());
            return;
        }
        victory(event, dead);
    }

    /** Experience: all of a victory for who won it, half for the guards standing by, and for the horse under its rider. */
    private static void victory(LivingDeathEvent event, LivingEntity dead) {
        Entity killer = event.getSource().getEntity();
        MinecraftServer server = dead.getServer();
        Companion c = RetinueService.of(killer);
        ServerPlayer p = c != null ? RetinueService.owner(server, c) : killer instanceof ServerPlayer sp ? sp : null;
        if (p == null) return;
        double worth = SkillService.worth(dead, p);
        if (worth <= 0) return;
        if (c != null) RetinueService.gain(server, c, worth);
        for (Mob g : guards(p, HELP)) {
            Companion o = RetinueService.of(g);
            if (o != c) RetinueService.gain(server, o, worth / 2);
        }
        Companion horse = p.getVehicle() == null ? null : RetinueService.of(p.getVehicle());
        if (horse != null && c == null) RetinueService.gain(server, horse, worth);
    }

    public static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) return;
        if (target instanceof ServerPlayer p) {
            if (!attacker.isAlliedTo(p)) help(p, attacker, true);
            last(p);
        } else if (attacker instanceof ServerPlayer p && ActiveSkills.foe(p, target)) help(p, target, false);
    }

    /** The guards go for whoever fights their master; an attacker comes before the one he is fighting. */
    private static void help(ServerPlayer p, LivingEntity foe, boolean attacker) {
        if (RetinueService.of(foe) != null) return;
        for (Mob g : guards(p, HELP)) {
            LivingEntity now = g.getTarget();
            if (now == foe) continue;
            if (now == null || !now.isAlive() || attacker && now.distanceTo(g) > 6) g.setTarget(foe);
        }
    }

    /** In need: the shield guard throws himself before his master, the blade guard takes revenge. */
    private static void last(ServerPlayer p) {
        float left = p.getHealth() / p.getMaxHealth();
        if (left > 0.4f || !p.isAlive()) return;
        long now = p.level().getGameTime();
        for (Mob g : guards(p, 24)) {
            Companion c = RetinueService.of(g);
            var t = g.getPersistentData();
            if (t.getLong("rebuildrome_last") > now) continue;
            if (left < 0.3f && c.trait("ultimum") > 0) {
                t.putLong("rebuildrome_last", now + LAST_PAUSE);
                RetinueService.placeNear(p.serverLevel(), p, 1.5, 3, c.body.getString("id")).ifPresent(v -> g.teleportTo(v.x, v.y, v.z));
                int ticks = (int) (c.trait("ultimum") * 20);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 1, false, true));
                g.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 1, false, true));
                p.level().playSound(null, g, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.2f, 0.7f);
                RetinueService.tell(p, net.minecraft.ChatFormatting.GOLD, "last", c.name);
            } else if (c.trait("ultio") > 0) {
                t.putLong("rebuildrome_last", now + LAST_PAUSE / 2);
                int ticks = (int) (c.trait("ultio") * 20);
                g.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 1, false, true));
                g.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, false, true));
                p.level().playSound(null, g, SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.5f, 1.5f);
            }
        }
    }

    // ------------------------------------------------------------------ every tick

    public static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!FALLEN.isEmpty()) {
            for (UUID id : List.copyOf(FALLEN))
                for (ServerLevel l : server.getAllLevels())
                    if (l.getEntity(id) instanceof LivingEntity e) {
                        Companion c = RetinueService.of(e);
                        if (c != null) RetinueService.wound(c, e);
                    }
            FALLEN.clear();
        }
        long tick = server.getTickCount();
        RetinueService.coming(server);
        if (tick % 20 == 7) {
            RetinueService.second(server, tick - 7);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) fight(p);
        }
        if (tick % 10 == 4) for (ServerPlayer p : server.getPlayerList().getPlayers()) RetinueService.ride(p);
        if (tick % 2 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            trample(p);
            strike(p);
        }
    }

    /** Challenge (shield) and keen eyes (blade), once a second. */
    private static void fight(ServerPlayer p) {
        long now = p.level().getGameTime();
        for (Mob g : guards(p, HELP)) {
            Companion c = RetinueService.of(g);
            double taunt = c.trait("provocatio"), eyes = c.trait("explorator");
            var t = g.getPersistentData();
            if (taunt > 0 && t.getLong("rebuildrome_taunt") <= now) {
                var foes = p.serverLevel().getEntitiesOfClass(Mob.class, g.getBoundingBox().inflate(taunt), m -> m.isAlive() && m.getTarget() == p);
                if (!foes.isEmpty()) {
                    foes.forEach(m -> m.setTarget(g));
                    t.putLong("rebuildrome_taunt", now + TAUNT_PAUSE);
                    p.level().playSound(null, g, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1, 0.8f);
                }
            }
            if (eyes > 0) for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(eyes), m -> m.isAlive() && m.getTarget() == p))
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, false, false));
        }
    }

    /** The own horse at a gallop knocks down who stands in the way; an elephant does more. */
    private static void trample(ServerPlayer p) {
        if (!(p.getVehicle() instanceof Mob h)) return;
        Companion c = RetinueService.of(h);
        boolean elephant = c != null && !(h instanceof AbstractHorse);
        double damage = c == null ? 0 : c.trait("calcatio");
        if (damage <= 0 && !elephant) return;
        var data = h.getPersistentData();
        double dx = h.getX() - data.getDouble("rebuildrome_x"), dz = h.getZ() - data.getDouble("rebuildrome_z");
        data.putDouble("rebuildrome_x", h.getX());
        data.putDouble("rebuildrome_z", h.getZ());
        double speed = Math.sqrt(dx * dx + dz * dz) / 2;
        if (elephant) {
            ElephantRide.tick(p, h, c, speed);
            return;
        }
        if (speed < 0.22 || speed > 3) return;
        long now = h.level().getGameTime();
        if (now % 200 == 0) TRAMPLED.values().removeIf(t -> t < now);
        Vec3 way = new Vec3(dx, 0, dz).normalize();
        for (LivingEntity e : h.level().getEntitiesOfClass(LivingEntity.class, h.getBoundingBox().inflate(0.4, 0.2, 0.4).move(way.scale(0.8)), e -> e != h && ActiveSkills.foe(p, e))) {
            if (TRAMPLED.getOrDefault(e.getUUID(), 0L) > now) continue;
            TRAMPLED.put(e.getUUID(), now + 20);
            e.hurt(h.level().damageSources().playerAttack(p), (float) damage);
            e.knockback(0.9, -way.x, -way.z);
        }
    }

    // ------------------------------------------------------------------ in and out of the world

    /** Old copies in chunks that were not loaded when he was called elsewhere vanish. */
    public static void onJoin(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (!event.getLevel().isClientSide && e.getPersistentData().contains(RetinueService.MOUNT_TAG) && event.loadedFromDisk() && !RetinueService.carries(e)) {
            event.setCanceled(true);
            return;
        }
        if (event.getLevel().isClientSide || !RetinueService.is(e)) return;
        if (RetinueService.of(e) == null) event.setCanceled(true);
    }

    public static void onLeave(EntityLeaveLevelEvent event) {
        Entity e = event.getEntity();
        if (event.getLevel().isClientSide || e.getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK) return;
        Companion c = RetinueService.of(e);
        if (c != null) RetinueService.snapshot(c, e);
    }

    /** Nobody but its master sits on the own horse (mounted soldiers like to take any saddled horse). */
    public static void onMount(EntityMountEvent event) {
        if (event.getLevel().isClientSide || !event.isMounting()) return;
        Companion c = RetinueService.of(event.getEntityBeingMounted());
        if (c != null && (c.wounded() || !event.getEntityMounting().getUUID().equals(c.owner))) event.setCanceled(true);
    }

    /** Sneaking with another horse armour in hand changes the armour in one go. */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AbstractHorse h) || !(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        Companion c = RetinueService.of(h);
        ItemStack hand = p.getMainHandItem();
        if (c == null || !p.getUUID().equals(c.owner) || !p.isSecondaryUseActive() || hand.isEmpty() || !h.isBodyArmorItem(hand)) return;
        ItemStack old = h.getBodyArmorItem().copy();
        h.setBodyArmorItem(hand.copyWithCount(1));
        if (!p.isCreative()) hand.shrink(1);
        if (!old.isEmpty()) p.getInventory().placeItemBackInInventory(old);
        h.playSound(SoundEvents.HORSE_ARMOR, 0.8f, 1);
        RetinueService.snapshot(c, h);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    static boolean guard(Entity e) { return RetinueService.is(e) && UnitOutfitter.type(e) != null; }
}
