package io.github.iixtapout.rebuildrome.retinue;

import io.github.iixtapout.rebuildrome.military.ai.Gait;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** A mounted bodyguard beside his riding master: a length behind him, one to the left, one to the right – never in his way. */
final class EscortGoal extends Goal {
    private static final double ASIDE = 3.2, BEHIND = 2.2;

    private final Mob mob;
    private final ServerPlayer master;
    private final int side;
    private final Gait gait = new Gait(0.7);
    private Vec3 last;
    private double pace, yaw;
    private int tick;

    EscortGoal(Mob mob, ServerPlayer master, int side) {
        this.mob = mob;
        this.master = master;
        this.side = side;
        yaw = master.getYRot();
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override public boolean canUse() { return mob.getVehicle() instanceof Mob; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void stop() { mob.getNavigation().stop(); }

    @Override
    public void tick() {
        if (!(mob.getVehicle() instanceof Mob horse)) return;
        gait.track(horse);
        Entity ahead = master.getRootVehicle();
        if (last != null) {
            Vec3 d = ahead.position().subtract(last);
            pace += (Math.min(1.2, d.horizontalDistance()) - pace) * 0.2;
            // the place turns with the way he rides, not with every look around
            if (d.horizontalDistance() > 0.08) yaw = Math.toDegrees(Math.atan2(-d.x, d.z));
        }
        last = ahead.position();
        double r = Math.toRadians(yaw), fx = -Math.sin(r), fz = Math.cos(r);
        double aside = ASIDE + Math.max(0, ahead.getBbWidth() - 1.5) / 2;                    // an elephant takes more of the road
        double x = ahead.getX() - fx * BEHIND + fz * aside * side, z = ahead.getZ() - fz * BEHIND - fx * aside * side;
        double far = Math.hypot(x - horse.getX(), z - horse.getZ());
        mob.getLookControl().setLookAt(mob.getX() + fx * 8, mob.getEyeY(), mob.getZ() + fz * 8);
        if (far < 1.2 && pace < 0.05) {
            if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
            return;
        }
        double want = Math.max(0.15, Math.min(0.95, pace + (far - 1) * 0.06));
        if (tick++ % 5 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(x, ahead.getY(), z, gait.modifier(horse, want));
        else mob.getNavigation().setSpeedModifier(gait.modifier(horse, want));
    }
}
