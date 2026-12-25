package io.github.iixtapout.rebuildrome.siege;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** A man at the ram: three on each side, they walk along with it and heave when the beam swings. */
final class CrewGoal extends Goal {
    final BatteringRam ram;
    final int slot;
    private final Mob mob;
    private int nav;

    CrewGoal(Mob mob, BatteringRam ram, int slot) {
        this.mob = mob;
        this.ram = ram;
        this.slot = slot;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override public boolean canUse() { return ram.isAlive() && !ram.isRemoved(); }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        double r = Math.toRadians(ram.yBodyRot), side = slot % 2 == 0 ? 1.45 : -1.45, along = 1.1 - slot / 2 * 1.1;
        double x = ram.getX() + Math.cos(r) * side - Math.sin(r) * along, z = ram.getZ() + Math.sin(r) * side + Math.cos(r) * along;
        double dx = x - mob.getX(), dz = z - mob.getZ(), far = Math.hypot(dx, dz);
        if (far > 2.2) {
            if (--nav <= 0) { mob.getNavigation().moveTo(x, ram.getY(), z, 1.15); nav = 12; }
            return;
        }
        if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
        nav = 0;
        Vec3 m = mob.getDeltaMovement();
        double v = far < 0.08 ? 0 : Math.min(far, 0.16);
        mob.setDeltaMovement(far < 0.08 ? 0 : dx / far * v, m.y, far < 0.08 ? 0 : dz / far * v);
        mob.hasImpulse = true;
        float yaw = Mth.approachDegrees(mob.getYRot(), ram.yBodyRot, 20);
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.setYHeadRot(yaw);
        if (ram.mode() == BatteringRam.Mode.ATTACK && mob.tickCount % SiegeRules.SWING == slot * 2 && ram.getDeltaMovement().horizontalDistanceSqr() < 1e-3) mob.swing(InteractionHand.MAIN_HAND);
    }
}
