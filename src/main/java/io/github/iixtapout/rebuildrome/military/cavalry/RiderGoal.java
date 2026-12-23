package io.github.iixtapout.rebuildrome.military.cavalry;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.Gait;
import io.github.iixtapout.rebuildrome.military.cavalry.RiderRules.Phase;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.BattleMind;
import io.github.iixtapout.rebuildrome.military.tactics.Formation;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.Stance;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * A rider in battle: horse archers circle their target and shoot at the gallop, everybody else charges, rides through
 * and wheels for the next charge. In charge of the soldier while he fights on horseback (see {@link RiderService}).
 */
public final class RiderGoal extends Goal {
    private static final int DRAW = 15;
    /** Blocks per tick (0.05 = 1 m/s); a player's horse gallops at about 0.55. */
    private static final double CANTER = 0.4, EVADE = 0.6, GALLOP = 0.56, HAND_TO_HAND = 0.3;

    private final Mob mob;
    private final boolean archer;
    private LivingEntity target, threat;
    private int lost, scan, side = 1, reload = 10, drawing, blocked, blows;
    private double heading, speed;
    private final Gait gait = new Gait(0.7);
    private Phase phase = Phase.POSITION;
    private int ticks, trample;
    private boolean hit;
    /** For tests: blocks ridden and charges that struck home. */
    double ridden;
    int charges;

    RiderGoal(Mob mob) {
        this.mob = mob;
        this.archer = "horse_archer".equals(UnitOutfitter.type(mob)) && mob instanceof RangedAttackMob
                && (mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem || mob.getPersistentData().contains(BOW));
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        heading = mob.getVehicle() == null ? mob.getYRot() : mob.getVehicle().getYRot();
        // riders of one side turn the same way, so a troop forms a real circle
        if (mob.getTeam() != null) side = (mob.getTeam().getName().hashCode() & 1) == 0 || archer ? 1 : -1;
    }

    Phase phase() { return phase; }

    /** Over when there is nobody left to fight. */
    boolean done() { return lost > 60; }

    @Override public boolean canUse() { return mob.getVehicle() instanceof Mob; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void stop() {
        if (mob.isUsingItem()) mob.stopUsingItem();
        FormationService.stance(mob, Stance.NONE);
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!(mob.getVehicle() instanceof Mob horse) || !(mob.level() instanceof ServerLevel level)) return;
        speed = gait.track(horse);
        ridden += Math.min(2, speed);
        chooseTarget();
        if (target == null) {
            lost++;
            if (mob.isUsingItem()) mob.stopUsingItem();
            FormationService.stance(mob, Stance.NONE);
            return;
        }
        lost = 0;
        if (shy(level, horse)) return;
        if (!archer && phase == Phase.POSITION && mob.tickCount % 30 == mob.getId() % 30) prey(level);
        mob.getLookControl().setLookAt(target, 60, 60);
        if (archer) quiver(level);
        if (archer && !swordOut) circle(level, horse);
        else charge(level, horse);
    }

    private int shy, shyRest;
    private double shyYaw;

    /** Horses fear the smell of elephants: they turn aside, and it takes a while until the rider has them under control again. */
    private boolean shy(ServerLevel level, Mob horse) {
        if (shyRest > 0) shyRest--;
        if (shy > 0) {
            shy--;
            ride(level, horse, shyYaw, EVADE, 14);
            return true;
        }
        if (shyRest > 0 || mob.tickCount % 4 != 0) return false;
        Mob beast = io.github.iixtapout.rebuildrome.military.elephant.WarElephants.frightens(mob);
        if (beast == null) return false;
        shy = io.github.iixtapout.rebuildrome.military.elephant.ElephantRules.SHY_FOR;
        shyRest = io.github.iixtapout.rebuildrome.military.elephant.ElephantRules.SHY_AGAIN;
        shyYaw = RiderRules.evade(RiderRules.yawTo(horse.getX(), horse.getZ(), beast.getX(), beast.getZ()), side);
        phase = Phase.POSITION;
        ticks = 0;
        level.playSound(null, horse, SoundEvents.HORSE_ANGRY, SoundSource.HOSTILE, 1.0f, 1.1f);
        return true;
    }

    private void chooseTarget() {
        LivingEntity t = mob.getTarget();
        if (t != null && t.isAlive() && t.distanceToSqr(mob) < 44 * 44) {
            if (t != target && !archer) { phase = Phase.POSITION; ticks = 0; }
            target = t;
            return;
        }
        if (target != null && (!target.isAlive() || target.isRemoved() || target.distanceToSqr(mob) > 44 * 44)) target = null;
        if (target == null && --scan <= 0) {
            scan = 10;
            target = RiderService.nearestEnemy(mob, 24);
        }
    }

    // ------------------------------------------------------------------ horse archers

    /** On a horse archer: arrows left, when the quiver is full again, and the bow while he holds the sword. */
    private static final String ARROWS = "rebuildrome_arrows", REFILL_AT = "rebuildrome_refill", BOW = "rebuildrome_bow";
    private boolean swordOut;

    /** Empty quiver: out with the sword, and into reach of the enemy; a while later there are new arrows. */
    private void quiver(ServerLevel level) {
        var t = mob.getPersistentData();
        if (!t.contains(ARROWS)) t.putInt(ARROWS, RiderRules.QUIVER);
        long now = level.getGameTime();
        swordOut = t.contains(BOW);
        if (!swordOut && t.getInt(ARROWS) <= 0 && drawing == 0) {
            var bow = mob.getMainHandItem();
            t.put(BOW, bow.save(level.registryAccess()));
            t.putLong(REFILL_AT, now + RiderRules.REFILL + mob.getRandom().nextInt(100));
            var sword = UnitOutfitter.stack("antiquelegacy:iron_sica");
            mob.setItemInHand(InteractionHand.MAIN_HAND, sword.isEmpty() ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD) : sword);
            swordOut = true;
            phase = Phase.POSITION;
            ticks = 0;
        } else if (swordOut && now >= t.getLong(REFILL_AT)) stow(mob, now);
    }

    /** Puts the bow back into the hand and fills the quiver. */
    static void stow(Mob m, long now) {
        var t = m.getPersistentData();
        if (!t.contains(BOW) || now < t.getLong(REFILL_AT)) return;
        m.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.parseOptional(m.level().registryAccess(), t.getCompound(BOW)));
        t.remove(BOW);
        t.putInt(ARROWS, RiderRules.QUIVER);
    }

    private void circle(ServerLevel level, Mob horse) {
        double d = Math.hypot(target.getX() - horse.getX(), target.getZ() - horse.getZ());
        double to = RiderRules.yawTo(horse.getX(), horse.getZ(), target.getX(), target.getZ());
        if (--scan <= 0) {
            scan = 8;
            threat = RiderService.nearestEnemy(mob, RiderRules.TOO_CLOSE_MOUNTED + 1.5);
        }
        boolean flee = false;
        double want = RiderRules.circle(to, d, RiderRules.CIRCLE, side);
        if (threat != null && threat.isAlive()) {
            double td = Math.hypot(threat.getX() - horse.getX(), threat.getZ() - horse.getZ());
            if (td < (threat.isPassenger() ? RiderRules.TOO_CLOSE_MOUNTED : RiderRules.TOO_CLOSE)) {
                want = RiderRules.evade(RiderRules.yawTo(horse.getX(), horse.getZ(), threat.getX(), threat.getZ()), side);
                flee = true;
            }
        }
        if (!ride(level, horse, want, flee ? EVADE : CANTER, 9)) side = -side;           // a wall: turn the circle round
        shoot(d);
    }

    private void shoot(double d) {
        if (reload > 0) reload--;
        if (drawing > 0) {
            if (!target.isAlive() || d > 30) { drawing = 0; mob.stopUsingItem(); return; }
            if (--drawing == 0) {
                mob.stopUsingItem();
                if (mob.getSensing().hasLineOfSight(target))
                {
                    ((RangedAttackMob) mob).performRangedAttack(target, BowItem.getPowerForTime(20));
                    mob.getPersistentData().putInt(ARROWS, mob.getPersistentData().getInt(ARROWS) - 1);
                }
                reload = 10 + mob.getRandom().nextInt(14);
            }
            return;
        }
        if (reload == 0 && d < 24 && mob.getSensing().hasLineOfSight(target)) {
            mob.startUsingItem(InteractionHand.MAIN_HAND);
            drawing = DRAW;
        }
    }

    // ------------------------------------------------------------------ lancers

    /** Facing of the levelled spears the target stands behind, or null. */
    private Double spearFront() {
        Formation f = FormationService.protecting(target);
        return f != null && f.tactic == Tactic.PHALANX ? (Double) f.yaw : null;
    }

    private void charge(ServerLevel level, Mob horse) {
        double dx = target.getX() - horse.getX(), dz = target.getZ() - horse.getZ(), d = Math.hypot(dx, dz);
        double to = RiderRules.yawTo(horse.getX(), horse.getZ(), target.getX(), target.getZ()), bearing = RiderRules.wrap(to + 180);
        Double front = spearFront();
        boolean ready = phase == Phase.POSITION && RiderRules.mayCharge(d, bearing, front) && mob.getSensing().hasLineOfSight(target)
                && Math.abs(target.getY() - horse.getY()) < 4;
        Phase before = phase;
        phase = RiderRules.next(phase, d, hit, ticks++, ready);
        if (blocked > 25 && phase != Phase.MELEE) { phase = Phase.MELEE; blocked = 0; }
        if (phase != before) {
            ticks = 0;
            hit = false;
            if (phase == Phase.CHARGE) level.playSound(null, horse, SoundEvents.HORSE_GALLOP, SoundSource.HOSTILE, 1.0f, 1.0f);
        }
        boolean moved = true;
        switch (phase) {
            case POSITION -> {
                double want;
                if (front != null && Math.abs(RiderRules.wrap(bearing - front)) < RiderRules.FLANK)
                    want = RiderRules.circle(to, d, RiderRules.RUN_UP + 5, RiderRules.wayRound(bearing, front));
                else want = d < RiderRules.RUN_UP ? to + 180 : to;                    // take a run-up, or come nearer
                moved = ride(level, horse, want, CANTER, 9);
            }
            case CHARGE -> {
                double gallop = "charge".equals(ability()) ? GALLOP * 1.2 : GALLOP;
                if (d < 4) steer(horse, to, gallop, 16);
                else moved = ride(level, horse, to, gallop, 8);
                if (d < 2.7 && Math.abs(target.getY() - horse.getY()) < 2.5) strike(level, horse);
            }
            case THROUGH -> moved = ride(level, horse, heading, GALLOP, 5);
            case MELEE -> {
                if (ticks % 10 == 5 && crowded(level, horse)) { phase = Phase.THROUGH; ticks = 0; hit = false; }
                else melee(horse, d);
            }
        }
        blocked = moved ? Math.max(0, blocked - 1) : blocked + 1;
        if (phase == Phase.CHARGE || phase == Phase.THROUGH) trample(level, horse);
        boolean lance = spear();
        FormationService.stance(mob, phase == Phase.CHARGE && d < 14 ? lance ? Stance.LANCE : Stance.BLADE_HIGH
                : lance ? Stance.LANCE_UP : Stance.NONE);
    }

    private boolean spear() {
        String w = BuiltInRegistries.ITEM.getKey(mob.getMainHandItem().getItem()).getPath();
        return w.contains("spear") || w.contains("doru") || w.contains("lance") || w.contains("sarissa");
    }

    private void strike(ServerLevel level, Mob horse) {
        RiderService.strike(level, mob, horse, target, speed, heading);
        charges++;
        hit = true;
    }

    private void trample(ServerLevel level, Mob horse) {
        if (trample > 0) { trample--; return; }
        if (RiderService.trample(level, mob, horse, target, speed)) trample = 12;
    }

    /** In the thick of it: more than two around him – out through the gap. */
    private boolean crowded(ServerLevel level, Mob horse) {
        double[] weight = new double[8];
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, horse.getBoundingBox().inflate(2.6, 1.5, 2.6), e -> e != mob && e != horse && e.isAlive() && FormationService.hostile(mob, e))) {
            weight[BattleMind.sector(RiderRules.yawTo(horse.getX(), horse.getZ(), e.getX(), e.getZ()))]++;
            n++;
        }
        if (n < 3) return false;
        heading = RiderRules.wrap(BattleMind.wayOut(weight, BattleMind.sector(heading)) * 45);
        return true;
    }

    /** Better prey: men with bows, alone or with their back to us, rather than spears. */
    private void prey(ServerLevel level) {
        List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(20, 6, 20), e -> e != mob && e.isAlive() && FormationService.hostile(mob, e));
        LivingEntity best = null;
        double bw = -Double.MAX_VALUE, now = -Double.MAX_VALUE;
        for (LivingEntity e : foes) {
            String type = UnitOutfitter.type(e), weapon = BuiltInRegistries.ITEM.getKey(e.getMainHandItem().getItem()).getPath();
            Formation f = FormationService.protecting(e);
            boolean front = f != null && Math.abs(RiderRules.wrap(RiderRules.yawTo(f.x, f.z, mob.getX(), mob.getZ()) - f.yaw)) < 70;
            double w = BattleMind.worth(e.distanceTo(mob), 0, "archer".equals(type) || "skirmisher".equals(type), weapon.contains("spear") || weapon.contains("doru") || weapon.contains("sarissa"), front, true);
            if (e == target) now = w;
            if (w > bw && mob.getSensing().hasLineOfSight(e)) { bw = w; best = e; }
        }
        if (best != null && best != target && bw > now + 1.2) mob.setTarget(best);
    }

    private void melee(Mob horse, double d) {
        if (ticks % 10 == 1) mob.getNavigation().moveTo(target, gait.modifier(horse, HAND_TO_HAND));
        if (blows > 0) blows--;
        if (d < 2.9 && blows == 0 && mob.getSensing().hasLineOfSight(target)) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(target);
            blows = Integrations.units().attackInterval(mob);
        }
        heading = horse.getYRot();
    }

    // ------------------------------------------------------------------ riding

    static Vec3 dir(double yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    /** Rides towards {@code want}, bending round walls, water and cliffs; false if there is no way on. */
    private boolean ride(ServerLevel level, Mob horse, double want, double pace, double turn) {
        for (int off : new int[]{0, 25, -25, 50, -50, 80, -80, 115, -115, 160}) {
            double h = want + off * side;
            if (!clear(level, horse, h)) continue;
            steer(horse, h, pace * (Math.abs(off) > 60 ? 0.8 : 1), Math.abs(off) > 60 ? 25 : turn);
            return true;
        }
        horse.getMoveControl().setWantedPosition(horse.getX(), horse.getY(), horse.getZ(), 0);
        return false;
    }

    private String ability() {
        return mob.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY).getString("ability");
    }

    private void steer(Mob horse, double want, double pace, double turn) {
        if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
        heading = RiderRules.turn(heading, want, turn);
        Vec3 v = dir(heading);
        horse.getMoveControl().setWantedPosition(horse.getX() + v.x * 3, horse.getY(), horse.getZ() + v.z * 3, gait.modifier(horse, pace));
    }

    private static boolean clear(ServerLevel level, Mob horse, double yaw) {
        Vec3 v = dir(yaw);
        double y = horse.getY();
        for (double s = 1.5; s <= 4.6; s += 1.5) {
            for (double w = -0.6; w <= 0.7; w += 1.2) {
                double x = horse.getX() + v.x * s - v.z * w, z = horse.getZ() + v.z * s + v.x * w;
                double g = FormationService.ground(level, x, z, y);
                if (Double.isNaN(g) || g - y > 1.3 || y - g > 3.1) return false;
                BlockPos p = BlockPos.containing(x, g + 0.1, z);
                if (!level.getFluidState(p).isEmpty()) return false;
                if (!level.getBlockState(p.above(2)).getCollisionShape(level, p.above(2)).isEmpty()) return false;   // the rider's head
                if (w > 0) y = g;
            }
        }
        return true;
    }
}
