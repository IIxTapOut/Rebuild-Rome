package io.github.iixtapout.rebuildrome.siege;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** One man over the wall: to the foot of the ladder, up, along the top, down a rope on the inner side, and into the fight. */
final class ScaleGoal extends Goal {
    private enum Step { APPROACH, CLIMB, ACROSS, DOWN }

    private final Mob mob;
    private final Scaling.Ladder ladder;
    private Step step = Step.APPROACH;
    private int ticks, nav;

    ScaleGoal(Mob mob, Scaling.Ladder ladder) {
        this.mob = mob;
        this.ladder = ladder;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override public boolean canUse() { return true; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        ticks++;
        Vec3 foot = ladder.foot.getBottomCenter();
        double inX = ladder.in.getStepX(), inZ = ladder.in.getStepZ(), crest = ladder.top + 0.6;
        switch (step) {
            case APPROACH -> {
                double far = Math.hypot(foot.x - mob.getX(), foot.z - mob.getZ());
                if (far < 1.3 && Math.abs(mob.getY() - foot.y) < 2.5) { next(Step.CLIMB); mob.setNoGravity(true); return; }
                if (ticks > 300) { done(false); return; }
                if (--nav <= 0) { mob.getNavigation().moveTo(foot.x, foot.y, foot.z, 1.15); nav = 10; }
            }
            case CLIMB -> {
                if (!(mob.level().getBlockState(ladder.foot).getBlock() instanceof ScalingLadderBlock)) { done(false); return; }      // the ladder has been thrown down
                go(foot.x + inX * 0.1, Math.min(crest, mob.getY() + 0.12), foot.z + inZ * 0.1, 0.25);
                if (mob.getY() >= crest - 0.02) next(Step.ACROSS);
            }
            case ACROSS -> {
                double tx = ladder.down.getX() + 0.5, tz = ladder.down.getZ() + 0.5;
                go(tx, crest, tz, 0.16);
                if (Math.hypot(tx - mob.getX(), tz - mob.getZ()) < 0.1) next(Step.DOWN);
            }
            case DOWN -> {
                go(ladder.down.getX() + 0.5, Math.max(ladder.down.getY(), mob.getY() - 0.28), ladder.down.getZ() + 0.5, 0.2);
                if (mob.getY() <= ladder.down.getY() + 0.05) done(true);
            }
        }
    }

    private void next(Step s) {
        step = s;
        mob.getNavigation().stop();
    }

    private void go(double x, double y, double z, double pace) {
        double dx = x - mob.getX(), dz = z - mob.getZ(), far = Math.hypot(dx, dz), f = far < 1e-4 ? 0 : Math.min(1, pace / far);
        mob.setPos(mob.getX() + dx * f, y, mob.getZ() + dz * f);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0;
        float yaw = ladder.in.toYRot();
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.setYHeadRot(yaw);
    }

    private void done(boolean inside) {
        release(mob);
        if (!inside) return;
        ladder.over++;
        Integrations.units().holdPosition(mob, ladder.down.relative(ladder.in, 5));
        Integrations.units().setAggressive(mob);
    }

    static void release(Mob m) {
        m.setNoGravity(false);
        GoalSwap.giveBack(m, ScaleGoal.class);
    }
}
