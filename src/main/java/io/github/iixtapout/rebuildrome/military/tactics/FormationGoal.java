package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * The whole behaviour of a man in the ranks: get to his place, keep facing with the block, strike what comes within
 * reach – and never leave the line to chase somebody. Replaces all other goals while he serves (see {@link #enlist}).
 */
public final class FormationGoal extends Goal {
    private static final double IN_PLACE = 0.9, LOST_PLACE = 1.6, WALK_FREELY = 4.0;

    private final Mob mob;
    private int cooldown, scan, nav;
    private LivingEntity victim;
    private boolean placed;
    private double lastDist = 99;
    private int stuck;

    FormationGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    private Formation formation() {
        return mob.level() instanceof ServerLevel l ? FormationState.get(l).of(mob.getUUID()) : null;
    }

    @Override public boolean canUse() { return formation() != null; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void stop() {
        FormationService.stance(mob, Stance.NONE);
        placed = false;
    }

    /** True while the man stands (nearly) in his place. */
    boolean placed() {
        return placed;
    }

    @Override
    public void tick() {
        Formation f = formation();
        FormationLayout.Slot slot = f == null ? null : f.place(mob.getUUID());
        if (slot == null) return;
        double[] w = FormationLayout.world(slot, f.x, f.z, f.yaw);
        double dx = w[0] - mob.getX(), dz = w[1] - mob.getZ(), dist = Math.hypot(dx, dz);
        double dy = f.y - mob.getY();
        placed = dist < (placed ? LOST_PLACE : IN_PLACE) && Math.abs(dy) < 4;
        if (mob.isUsingItem()) mob.stopUsingItem();                    // eating and blocking are for later

        if (mob.getVehicle() instanceof Mob horse) { ride(f, slot, horse, w, dx, dz, dist); return; }
        walk(f, w, dx, dz, dist);
        Stance st = placed ? fitting(slot.stance(), FormationService.kind(mob)) : Stance.NONE;
        if (mob.getPersistentData().getLong(FormationService.SHIELD_DOWN) > mob.level().getGameTime()) st = Stance.CARRIED;
        FormationService.stance(mob, st);

        fight(f, slot, st, dist);
        // the block looks forward; whoever is still running looks where he runs
        float face = placed || dist < 1.5 ? (float) f.yaw : (float) Math.toDegrees(Math.atan2(-dx, dz));
        float turned = Mth.approachDegrees(mob.getYRot(), face, 20);
        mob.setYRot(turned);
        mob.yBodyRot = turned;
        float head = victim != null ? (float) Math.toDegrees(Math.atan2(-(victim.getX() - mob.getX()), victim.getZ() - mob.getZ())) : face;
        mob.setYHeadRot(Mth.approachDegrees(mob.getYHeadRot(), turned + Mth.clamp(Mth.wrapDegrees(head - turned), -60, 60), 25));
        mob.setXRot(0);
    }

    private void walk(Formation f, double[] w, double dx, double dz, double dist) {
        if (mob.hurtTime > 6) return;                                  // let a blow push him back for a moment
        if (dist > WALK_FREELY || stuck > 25) {
            if (--nav <= 0) {
                double gy = FormationService.ground((ServerLevel) mob.level(), w[0], w[1], f.y);
                mob.getNavigation().moveTo(w[0], Double.isNaN(gy) ? f.y : gy, w[1], dist > 8 ? 1.25 : 1.1);
                nav = 15;
            }
            if (dist < 1.5 || stuck > 85) stuck = 0;
            else if (stuck > 0) stuck++;
            return;
        }
        if (nav > 0 || !mob.getNavigation().isDone()) { mob.getNavigation().stop(); nav = 0; }
        stuck = dist > 1.2 && dist > lastDist - 0.02 ? stuck + 1 : 0;
        lastDist = dist;
        double v = dist < 0.05 ? 0 : Math.min(dist, dist > 1.0 ? 0.21 : Math.max(0.05, f.tactic.speed * 1.4));
        Vec3 m = mob.getDeltaMovement();
        mob.setDeltaMovement(dist < 0.05 ? 0 : dx / dist * v, m.y, dist < 0.05 ? 0 : dz / dist * v);
        mob.hasImpulse = true;
    }

    /** The wedge drives the enemy apart: to the side he stands on, his shield knocked out of the way. */
    private void burst(Formation f, FormationLayout.Slot slot, LivingEntity e) {
        double r = Math.toRadians(f.yaw), side = FormationService.local(f, e.getX(), e.getZ())[0] >= 0 ? 1 : -1;
        e.knockback(0.45, Math.cos(r) * side + Math.sin(r) * 0.4, Math.sin(r) * side - Math.cos(r) * 0.4);
        e.getPersistentData().putLong(FormationService.SHIELD_DOWN, e.level().getGameTime() + 50);
    }

    // ------------------------------------------------------------------ on horseback

    private final io.github.iixtapout.rebuildrome.military.ai.Gait gait = new io.github.iixtapout.rebuildrome.military.ai.Gait(0.7);

    private void ride(Formation f, FormationLayout.Slot slot, Mob horse, double[] w, double dx, double dz, double dist) {
        ServerLevel level = (ServerLevel) mob.level();
        double speed = gait.track(horse), anchor = f.pace;
        placed = dist < (placed ? 4.2 : 2.4);
        if (dist > 9) {
            if (--nav <= 0) {
                double gy = FormationService.ground(level, w[0], w[1], f.y);
                horse.getNavigation().moveTo(w[0], Double.isNaN(gy) ? f.y : gy, w[1], gait.modifier(horse, 0.45));
                nav = 12;
            }
        } else {
            if (nav > 0 || !horse.getNavigation().isDone()) { horse.getNavigation().stop(); nav = 0; }
            double r = Math.toRadians(f.yaw), sin = Math.sin(r), cos = Math.cos(r);
            // ahead of the place while the squadron moves, so that the horse gallops straight on instead of dancing around it
            double lead = anchor > 0.05 ? 3 : 0, ahead = -sin * dx + cos * dz;
            double pace = anchor > 0.05 ? Mth.clamp(anchor + ahead * 0.05, 0.12, 0.56) : dist < 0.7 ? 0 : Mth.clamp(dist * 0.08, 0.08, 0.3);
            if (pace > 0) horse.getMoveControl().setWantedPosition(w[0] - sin * lead, horse.getY(), w[1] + cos * lead, gait.modifier(horse, pace));
            else {
                float yaw = Mth.approachDegrees(horse.getYRot(), (float) f.yaw, 6);
                horse.setYRot(yaw);
                horse.yBodyRot = yaw;
                horse.setYHeadRot(yaw);
            }
        }
        boolean lance = FormationService.kind(mob) == FormationLayout.Kind.SHIELD_SPEAR || FormationService.kind(mob) == FormationLayout.Kind.SPEAR;
        boolean charging = f.mode == Formation.Mode.ATTACK && (f.act() == BattleMind.Act.CLOSE || f.act() == BattleMind.Act.THROUGH);
        FormationService.stance(mob, !placed ? Stance.NONE : lance ? charging ? Stance.LANCE : Stance.LANCE_UP : charging ? Stance.BLADE_HIGH : Stance.CARRIED);
        if (cooldown > 0) cooldown--;
        if (--scan <= 0 || victim == null || !victim.isAlive()) {
            scan = 4;
            victim = null;
            double best = 3.1;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, horse.getBoundingBox().inflate(2.4, 1, 2.4), e -> e != mob && e != horse && e.isAlive() && FormationService.hostile(mob, e))) {
                double d = Math.hypot(e.getX() - horse.getX(), e.getZ() - horse.getZ());
                if (d < best && mob.getSensing().hasLineOfSight(e)) { best = d; victim = e; }
            }
        }
        if (victim != null) mob.getLookControl().setLookAt(victim, 60, 60);
        if (victim != null && cooldown == 0) {
            io.github.iixtapout.rebuildrome.military.cavalry.RiderService.strike(level, mob, horse, victim, speed, horse.getYRot());
            cooldown = speed > 0.25 ? 14 : Integrations.units().attackInterval(mob);
        }
        if (level.getGameTime() % 4 == mob.getId() % 4) io.github.iixtapout.rebuildrome.military.cavalry.RiderService.trample(level, mob, horse, victim, speed);
    }

    /** What the man really can do with what he carries. */
    static Stance fitting(Stance wanted, FormationLayout.Kind kind) {
        boolean shield = kind == FormationLayout.Kind.SHIELD || kind == FormationLayout.Kind.SHIELD_SPEAR || kind == FormationLayout.Kind.OFFICER;
        if (wanted.spear()) {
            if (kind == FormationLayout.Kind.PIKE || kind == FormationLayout.Kind.SPEAR || kind == FormationLayout.Kind.SHIELD_SPEAR) return wanted;
            return shield && wanted == Stance.SPEAR_LOW ? Stance.SHIELD_FRONT : Stance.CARRIED;
        }
        return shield || wanted == Stance.NONE ? wanted : Stance.CARRIED;
    }

    private void fight(Formation f, FormationLayout.Slot slot, Stance st, double dist) {
        if (cooldown > 0) cooldown--;
        FormationLayout.Kind kind = FormationService.kind(mob);
        double reach = TacticRules.reach(kind);
        if (--scan <= 0) {
            scan = 5;
            victim = null;
            double facing = f.yaw + (st == Stance.SHIELD_LEFT ? -90 : st == Stance.SHIELD_RIGHT ? 90 : f.tactic == Tactic.WEDGE ? slot.right() > 0.1 ? 35 : slot.right() < -0.1 ? -35 : 0 : 0);
            double best = Double.MAX_VALUE;
            for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach, 1.5, reach),
                    e -> e != mob && e.isAlive() && FormationService.hostile(mob, e))) {
                double d = Math.hypot(e.getX() - mob.getX(), e.getZ() - mob.getZ());
                double off = Math.abs(TacticRules.wrap(Math.toDegrees(Math.atan2(-(e.getX() - mob.getX()), e.getZ() - mob.getZ())) - facing));
                boolean front = off <= 70 && d <= reach && TacticRules.strikes(st, kind);
                if (!front && d > 3.0) continue;                       // the rear only defends itself hand to hand
                if (!mob.getSensing().hasLineOfSight(e)) continue;
                double score = d + (front ? 0 : 5);
                if (score < best) { best = score; victim = e; }
            }
        }
        if (victim == null) return;
        if (!victim.isAlive()) { victim = null; return; }
        if (cooldown > 0 || dist > 2.5) return;
        double d = Math.hypot(victim.getX() - mob.getX(), victim.getZ() - mob.getZ());
        if (d > reach + 0.3) { victim = null; return; }
        double off = Math.abs(TacticRules.wrap(Math.toDegrees(Math.atan2(-(victim.getX() - mob.getX()), victim.getZ() - mob.getZ())) - f.yaw));
        boolean spear = kind == FormationLayout.Kind.PIKE || kind == FormationLayout.Kind.SHIELD_SPEAR || kind == FormationLayout.Kind.SPEAR;
        mob.swing(InteractionHand.MAIN_HAND);
        if (mob.doHurtTarget(victim) && f.tactic == Tactic.PHALANX && spear && off <= TacticRules.FRONT) {
            // a levelled spear keeps the enemy at its point
            victim.knockback(0.4, mob.getX() - victim.getX(), mob.getZ() - victim.getZ());
            victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 25, 1, true, false));
        }
        if (f.tactic == Tactic.WEDGE && f.cohesion() > 0.5 && off <= 90) burst(f, slot, victim);
        int pace = Integrations.units().attackInterval(mob);
        cooldown = (off > 100 ? pace * 3 / 2 : pace) + mob.getRandom().nextInt(4);
    }
}
