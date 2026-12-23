package io.github.iixtapout.rebuildrome.military.elephant;

import io.github.iixtapout.rebuildrome.military.cavalry.RiderRules;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Moves a war elephant. An animal with a rider goes where the rider looks and as fast as he leans forward (Naturalist), so
 * all movement ends in {@link #drive}: out of battle along the path that the orders of the mahout have set, in battle by its
 * own rules – charge, trample, trunk – and in panic wherever it likes.
 */
final class ElephantGoal extends Goal {
    /** Blocks per tick at full forward input: base speed × 0.3, over the friction of the ground. */
    private static final double TOP = WarElephants.SPEED * 0.3 / (1 - 0.546);

    private final Mob beast;
    private LivingEntity target;
    private double heading, speed, lastX, lastZ;
    private int blow, repath, scan, lost, stuck;
    private final Map<UUID, Long> trampled = new HashMap<>();
    /** For tests: blows struck and men run over. */
    int blows, crushed;

    ElephantGoal(Mob beast) {
        this.beast = beast;
        heading = beast.getYRot();
        lastX = beast.getX();
        lastZ = beast.getZ();
        setFlags(EnumSet.noneOf(Flag.class));                          // vanilla bars the usual flags to animals with a mob in the saddle
    }

    @Override public boolean canUse() { return true; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    LivingEntity target() { return target; }

    @Override
    public void tick() {
        if (!(beast.level() instanceof ServerLevel level)) return;
        speed = speed * 0.6 + 0.4 * Math.min(1, Math.hypot(beast.getX() - lastX, beast.getZ() - lastZ));
        lastX = beast.getX();
        lastZ = beast.getZ();
        if (blow > 0) blow--;
        Mob rider = beast.getFirstPassenger() instanceof Mob m && m.isAlive() ? m : null;
        if (WarElephants.panicking(beast)) { bolt(level, rider); return; }
        if (rider == null) return;                                     // WarElephants leads him off the field
        choose(rider);
        boolean fighting = target != null && WarElephants.takesReins(rider, target);
        WarElephants.reins(rider, fighting);
        if (fighting) fight(level, rider);
        else obey(rider);
    }

    // ------------------------------------------------------------------ orders

    /** Follows the path that the mahout's own behaviour has asked for (a rider's navigation is that of his mount). */
    private void obey(Mob rider) {
        double pace = Math.clamp(beast.getMoveControl().getSpeedModifier() * ElephantRules.WALK, 0.07, ElephantRules.TROT);
        if (!along(rider, pace)) rider.zza = 0;
    }

    /** One step along the current path; false if there is none. */
    private boolean along(Mob rider, double pace) {
        var path = beast.getNavigation().getPath();
        if (path == null || path.isDone()) return false;
        Vec3 next = path.getNextEntityPos(beast);
        double want = RiderRules.yawTo(beast.getX(), beast.getZ(), next.x, next.z), off = Math.abs(RiderRules.wrap(want - heading));
        drive(rider, want, off > 70 ? pace * 0.25 : off > 35 ? pace * 0.6 : pace);
        return true;
    }

    /** Turns the rider (and with him the animal) and leans him forward. */
    private void drive(Mob rider, double want, double pace) {
        heading = RiderRules.turn(heading, want, pace > ElephantRules.TROT ? 5 : 7);
        rider.setYRot((float) heading);
        rider.xxa = 0;
        rider.zza = (float) Math.min(1, pace / TOP);
    }

    // ------------------------------------------------------------------ battle

    private void choose(Mob rider) {
        LivingEntity t = rider.getTarget();
        if (t != null && t.isAlive() && t != beast && t.distanceToSqr(beast) < 40 * 40) { target = t; lost = 0; }
        if (target != null && (!target.isAlive() || target.isRemoved() || target.distanceToSqr(beast) > 44 * 44)) target = null;
        if (--scan > 0) return;
        scan = 15;
        // whoever stands right in front of the tusks comes first
        LivingEntity near = WarElephants.nearestEnemy(rider, beast, target == null ? 22 : 6);
        if (near != null && (target == null || target.distanceToSqr(beast) > 8 * 8)) target = near;
        if (target != null && rider.getTarget() == null) rider.setTarget(target);
    }

    private void fight(ServerLevel level, Mob rider) {
        double dx = target.getX() - beast.getX(), dz = target.getZ() - beast.getZ(), d = Math.hypot(dx, dz);
        double to = RiderRules.yawTo(beast.getX(), beast.getZ(), target.getX(), target.getZ());
        double pace = ElephantRules.pace(d);
        if (d < 8 && Math.abs(target.getY() - beast.getY()) < 2.5) drive(rider, to, pace);     // straight at him, nobody walks round an elephant
        else {
            if (--repath <= 0 || beast.getNavigation().isDone()) {
                beast.getNavigation().moveTo(target, 1);
                repath = 15;
            }
            if (!along(rider, pace)) drive(rider, to, pace);
        }
        // wedged in between trees or walls: back off a little
        stuck = pace > 0.1 && speed < 0.03 ? stuck + 1 : 0;
        if (stuck > 30) { heading = RiderRules.wrap(heading + 100 * (beast.getRandom().nextBoolean() ? 1 : -1)); stuck = 0; }
        trample(level, rider, false);
        if (d < ElephantRules.REACH + target.getBbWidth() / 2 && blow == 0 && Math.abs(RiderRules.wrap(to - heading)) < 70 && Math.abs(target.getY() - beast.getY()) < 3.5) strike(level, rider);
    }

    /** Trunk and tusks: throws the man in front, and whoever stands beside him. */
    private void strike(ServerLevel level, Mob rider) {
        blow = ElephantRules.BLOW;
        blows++;
        beast.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, beast, SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.2f, 0.7f);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.7, 1, 1.7),
                e -> e.isAlive() && e != beast && e != rider && (e == target || FormationService.hostile(rider, e)))) {
            if (e instanceof Player p && p.isBlocking()) p.disableShield();
            if (WarElephants.hit(beast, rider, e, e == target ? ElephantRules.TRUNK : ElephantRules.SWEEP)) WarElephants.hurl(beast, e, e == target ? 1.4 : 0.8, 0.32);
        }
    }

    /** Runs down everybody in his way: enemies, in panic also his own side. */
    private void trample(ServerLevel level, Mob rider, boolean everybody) {
        double damage = ElephantRules.trample(speed);
        if (damage <= 0 || beast.tickCount % 3 != 0) return;
        long now = level.getGameTime();
        Vec3 ahead = new Vec3(-Math.sin(Math.toRadians(heading)), 0, Math.cos(Math.toRadians(heading)));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, beast.getBoundingBox().inflate(0.35, 0, 0.35).move(ahead.scale(0.5)),
                e -> e.isAlive() && e != beast && e.getVehicle() != beast && !(e.getVehicle() instanceof LivingEntity && e.isPassenger()))) {
            if (!everybody && (rider == null || !FormationService.hostile(rider, e) && !WarElephants.mountOfEnemy(rider, e))) continue;
            if (trampled.getOrDefault(e.getUUID(), 0L) > now) continue;
            trampled.put(e.getUUID(), now + ElephantRules.TRAMPLE_AGAIN);
            if (!WarElephants.hit(beast, rider, e, everybody ? damage * 0.8 : damage)) continue;
            crushed++;
            WarElephants.hurl(beast, e, 0.7, 0.22);
            e.getPersistentData().putLong(FormationService.SHIELD_DOWN, now + 60);          // nobody holds his shield up under an elephant
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 0.1, e.getZ(), 2, 0.3, 0, 0.3, 0.01);
        }
        if (trampled.size() > 40) trampled.values().removeIf(t -> t < now);
    }

    // ------------------------------------------------------------------ panic

    private void bolt(ServerLevel level, Mob rider) {
        double want = ElephantRules.flight(WarElephants.away(beast), beast.tickCount);
        if (rider != null) {
            WarElephants.reins(rider, true);
            drive(rider, want, ElephantRules.CHARGE);
        } else {
            heading = RiderRules.turn(heading, want, 6);
            Vec3 v = new Vec3(-Math.sin(Math.toRadians(heading)), 0, Math.cos(Math.toRadians(heading)));
            beast.getMoveControl().setWantedPosition(beast.getX() + v.x * 4, beast.getY(), beast.getZ() + v.z * 4, 1.7);
        }
        stuck = speed < 0.03 ? stuck + 1 : 0;
        if (stuck > 12) { WarElephants.turnAway(beast, heading + 110); stuck = 0; }
        trample(level, rider, true);
        if (beast.tickCount % 12 == 0) level.sendParticles(ParticleTypes.ANGRY_VILLAGER, beast.getX(), beast.getY(1.05), beast.getZ(), 2, 0.7, 0.2, 0.7, 0);
    }
}
