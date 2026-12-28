package io.github.iixtapout.rebuildrome.military.cavalry;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.Formation;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keeps riders and horses together: puts {@link RiderGoal} in charge while a mounted soldier fights, brings riders on
 * foot back to a horse, and lets war horses without a rider run off instead of standing about.
 */
public final class RiderService {
    private RiderService() {}

    /** On a war horse: its rider ({@code rider}) and since when it is without one ({@code alone}). */
    public static final String HORSE_KEY = "rebuildrome_warhorse";
    /** On a rider: his horse. */
    private static final String MOUNT = "rebuildrome_mount";
    /** Game time until which a rider that went too far from his post does not attack again. */
    private static final String REST = "rebuildrome_rider_rest";
    private static final int CHECK = 5;
    private static final double LEASH_OWN = 26, LEASH_AI = 48;
    private static final int GONE = 6000;

    /** Balance tests switch the rider behaviour off to compare. */
    public static boolean enabled = true;

    // ------------------------------------------------------------------ blows at the gallop

    private static Mob striking;
    private static double force = 1;

    static boolean strikeAtGallop(Mob rider, LivingEntity target, double damage) {
        striking = rider;
        force = damage;
        try {
            return rider.doHurtTarget(target);
        } finally {
            striking = null;
        }
    }

    /** What the target's formation holds against a rider coming from {@code bearing}. */
    private static RiderRules.Front front(LivingEntity target, double bearing) {
        Formation f = FormationService.protecting(target);
        if (f == null || Math.abs(RiderRules.wrap(bearing - f.yaw)) >= 70) return RiderRules.Front.NONE;
        if (f.tactic == Tactic.PHALANX) return RiderRules.Front.SPEARS;
        return f.tactic != Tactic.LOOSE && f.cohesion() > 0.7 ? RiderRules.Front.SHIELDS : RiderRules.Front.NONE;
    }

    /** A blow from the saddle at {@code speed}: the faster the harder, and the man struck gets his chance too. */
    public static void strike(ServerLevel level, Mob mob, Mob horse, LivingEntity target, double speed, double heading) {
        RiderRules.Front onto = front(target, RiderRules.wrap(RiderRules.yawTo(horse.getX(), horse.getZ(), target.getX(), target.getZ()) + 180));
        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        boolean hurt = strikeAtGallop(mob, target, RiderRules.chargeDamage(speed, onto, target instanceof net.minecraft.world.entity.player.Player));
        riposte(target, mob, onto);
        if (!hurt || onto != RiderRules.Front.NONE) return;
        Vec3 v = RiderGoal.dir(heading);
        target.knockback(0.5 + Math.min(0.7, speed * 1.6), -v.x, -v.z);
        level.playSound(null, target, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_KNOCKBACK, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.8f);
    }

    /** Whoever stands in the way of a galloping horse is thrown aside. True if there was somebody. */
    public static boolean trample(ServerLevel level, Mob mob, Mob horse, LivingEntity target, double speed) {
        if (speed < 0.3) return false;
        boolean any = false;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, horse.getBoundingBox().inflate(0.35, 0, 0.35),
                e -> e != mob && e != horse && e != target && e.isAlive() && !e.isPassenger() && FormationService.hostile(mob, e))) {
            if (e.hurt(level.damageSources().mobAttack(horse), 2.0f)) e.knockback(0.6, horse.getX() - e.getX(), horse.getZ() - e.getZ());
            any = true;
        }
        return any;
    }

    /** The man struck by a rider strikes back while the horse is within reach; returns whether it hurt. */
    static boolean riposte(LivingEntity target, Mob rider, RiderRules.Front front) {
        if (!(target instanceof Mob man) || !man.isAlive() || man.isPassenger() || UnitOutfitter.type(man) == null) return false;
        String type = UnitOutfitter.type(man), weapon = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(man.getMainHandItem().getItem()).getPath();
        boolean spear = weapon.contains("spear") || weapon.contains("doru") || weapon.contains("sarissa") || weapon.contains("pike");
        double off = RiderRules.wrap(RiderRules.yawTo(man.getX(), man.getZ(), rider.getX(), rider.getZ()) - man.getYRot());
        double share = RiderRules.riposte(spear, "archer".equals(type), front, off);
        if (share <= 0) return false;
        man.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        return strikeAtGallop(man, rider, share);
    }

    /** Damage factor of the blow being struck right now (1 unless it is part of a charge). */
    public static double chargeFactor(Entity attacker) {
        return striking != null && striking == attacker ? force : 1;
    }

    // ------------------------------------------------------------------ queries

    public static boolean rider(Mob m) {
        String t = UnitOutfitter.type(m);
        return "cavalry".equals(t) || "horse_archer".equals(t)
                || io.github.iixtapout.rebuildrome.retinue.RetinueService.is(m) && m.getVehicle() instanceof AbstractHorse;      // bodyguards beside their riding master
    }

    /** He gets off for good: no more riding in his head. */
    public static void off(Mob m) {
        RiderGoal g = fighting(m);
        if (g != null) release(m, g);
    }

    static RiderGoal fighting(Mob m) {
        return GoalSwap.active(m) instanceof RiderGoal g ? g : null;
    }

    /** What the rider is doing in battle, for tests: {blocks ridden, charges that struck, phase}; null = not in charge. */
    public static double[] report(Mob m) {
        RiderGoal g = fighting(m);
        return g == null ? null : new double[]{g.ridden, g.charges, g.phase().ordinal()};
    }

    static LivingEntity nearestEnemy(Mob m, double range) {
        LivingEntity best = null;
        double bd = range * range;
        for (LivingEntity e : m.level().getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(range, 6, range),
                e -> e != m && e.isAlive() && FormationService.hostile(m, e))) {
            double d = e.distanceToSqr(m);
            if (d < bd && m.getSensing().hasLineOfSight(e)) { bd = d; best = e; }
        }
        return best;
    }

    // ------------------------------------------------------------------ ticking

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long now = level.getGameTime();
            if (now % CHECK != 3) continue;
            boolean slow = now % 40 == 3;
            for (Mob m : level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.isAlive()
                    && (rider(m) || m.getPersistentData().contains(HORSE_KEY)))) {
                if (rider(m)) rider(level, m, now, slow);
                else if (slow) horse(level, (AbstractHorse) m, now);
            }
        }
    }

    private static void rider(ServerLevel level, Mob m, long now, boolean slow) {
        RiderGoal goal = fighting(m);
        if (m.getVehicle() instanceof AbstractHorse horse) {
            if (slow) belong(m, horse);
            if (goal != null) {
                Vec3 post = Integrations.units().post(m);
                boolean strayed = post != null && horizontal(m.position(), post) > (Integrations.units().owned(m) ? LEASH_OWN : LEASH_AI);
                if (strayed) m.getPersistentData().putLong(REST, now + 120);
                if (strayed || goal.done() || !enabled) release(m, goal);
                return;
            }
            if (!enabled || m.getPersistentData().getLong(REST) > now) return;
            LivingEntity t = m.getTarget();
            boolean fights = t != null && t.isAlive() && t.distanceToSqr(m) < 40 * 40;
            if (!fights && slow && !Integrations.units().owned(m)) fights = nearestEnemy(m, 20) != null;
            if (fights) GoalSwap.take(m, new RiderGoal(m));
            else if (slow) RiderGoal.stow(m, now);                      // out of battle: the bow back into the hand
            return;
        }
        if (goal != null) release(m, goal);
        if (slow) RiderGoal.stow(m, now);                               // his horse is gone: he shoots on foot as soon as there are new arrows
        // the commander may have ordered his own men to dismount; everybody else wants his horse back
        if (slow && enabled && !Integrations.units().owned(m)) remount(level, m);
    }

    private static void release(Mob m, RiderGoal goal) {
        goal.stop();
        GoalSwap.giveBack(m, RiderGoal.class);
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** Remembers who rides whom. */
    public static void belong(Mob rider, AbstractHorse horse) {
        rider.getPersistentData().putUUID(MOUNT, horse.getUUID());
        CompoundTag t = new CompoundTag();
        t.putUUID("rider", rider.getUUID());
        horse.getPersistentData().put(HORSE_KEY, t);
    }

    /** On foot: calls his horse, or takes one that lost its rider. */
    private static void remount(ServerLevel level, Mob m) {
        if (m.isPassenger() || FormationService.of(m) != null) return;
        LivingEntity near = nearestEnemy(m, 5);
        if (near != null) return;                                      // first the man in front of him
        AbstractHorse horse = m.getPersistentData().hasUUID(MOUNT) && level.getEntity(m.getPersistentData().getUUID(MOUNT)) instanceof AbstractHorse h
                && h.isAlive() && !h.isVehicle() && h.distanceToSqr(m) < 48 * 48 ? h : null;
        if (horse == null) {
            double best = 28 * 28;
            for (AbstractHorse h : level.getEntitiesOfClass(AbstractHorse.class, m.getBoundingBox().inflate(28, 8, 28),
                    h -> h.isAlive() && !h.isVehicle() && !h.isLeashed() && h.getPersistentData().getCompound(HORSE_KEY).contains("alone")
                            && !(level.getEntity(h.getPersistentData().getCompound(HORSE_KEY).getUUID("rider")) instanceof LivingEntity r && r.isAlive()))) {
                double d = h.distanceToSqr(m);
                if (d < best) { best = d; horse = h; }
            }
        }
        if (horse == null) return;
        if (horse.distanceToSqr(m) < 3.2 * 3.2) {
            m.setYRot(horse.getYRot());
            if (m.startRiding(horse, true)) belong(m, horse);
            return;
        }
        horse.getNavigation().moveTo(m, 1.6);
        m.getNavigation().moveTo(horse, 1.2);
    }

    /** A war horse without a rider keeps away from the fight; after a while it is gone (or somebody has caught it). */
    private static void horse(ServerLevel level, AbstractHorse h, long now) {
        CompoundTag t = h.getPersistentData().getCompound(HORSE_KEY);
        if (h.isVehicle()) {
            if (h.getFirstPassenger() instanceof net.minecraft.world.entity.player.Player) h.getPersistentData().remove(HORSE_KEY);
            else if (t.contains("alone")) t.remove("alone");
            return;
        }
        if (!t.contains("alone")) { t.putLong("alone", now); return; }
        if (level.getEntity(t.getUUID("rider")) instanceof LivingEntity r && r.isAlive()) return;
        long alone = now - t.getLong("alone");
        if (alone < 400 && h.getNavigation().isDone()) run(level, h);
        else if (alone > GONE && !h.isLeashed() && level.getNearestPlayer(h, 40) == null) h.discard();
    }

    private static void run(ServerLevel level, AbstractHorse h) {
        LivingEntity scare = null;
        double best = 18 * 18;
        for (Mob m : level.getEntitiesOfClass(Mob.class, h.getBoundingBox().inflate(18, 6, 18),
                m -> m.isAlive() && m.getTarget() != null && UnitOutfitter.type(m) != null)) {
            double d = m.distanceToSqr(h);
            if (d < best) { best = d; scare = m; }
        }
        if (scare == null) return;
        double yaw = RiderRules.yawTo(scare.getX(), scare.getZ(), h.getX(), h.getZ()) + (level.getRandom().nextDouble() - 0.5) * 70;
        Vec3 v = RiderGoal.dir(yaw);
        double x = h.getX() + v.x * 16, z = h.getZ() + v.z * 16, y = FormationService.ground(level, x, z, h.getY());
        h.getNavigation().moveTo(x, Double.isNaN(y) ? h.getY() : y, z, 1.7);
    }

    /** The rider falls: his horse bolts. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob m) || !(m.level() instanceof ServerLevel level) || !rider(m)) return;
        if (m.getVehicle() instanceof AbstractHorse h) {
            belong(m, h);
            h.getPersistentData().getCompound(HORSE_KEY).putLong("alone", level.getGameTime());
        }
    }
}
