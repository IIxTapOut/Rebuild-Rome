package io.github.iixtapout.rebuildrome.military.campaign;

import io.github.iixtapout.rebuildrome.military.ai.Gait;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;

/** Keeps a soldier (or his horse, or a pack mule) at his place in the marching column. */
public final class MarchGoal extends Goal {
    private final Mob mob;
    private final CampaignState.Campaign army;
    private final int index;
    private final Gait gait = new Gait(0.8);
    private int next;
    /** Blocks he is behind his place. */
    double lag;
    private net.minecraft.world.phys.Vec3 before = net.minecraft.world.phys.Vec3.ZERO;
    private int stuck;

    MarchGoal(Mob mob, CampaignState.Campaign army, int index) {
        this.mob = mob;
        this.army = army;
        this.index = index;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override public boolean canUse() { return true; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    /** {x, z, direction x, direction z} of place {@code index}, {@code ahead} blocks further on. */
    static double[] place(CampaignState.Campaign army, int index, double ahead) {
        double[] s = CampaignRules.place(index, army.riders, army.foot);
        int dir = army.direction();
        double at = Math.max(0, Math.min(army.length, army.done + dir * (ahead - s[0])));
        double[] p = army.at(at), q = army.at(Math.max(0, Math.min(army.length, at + dir * 2))), o = army.at(Math.max(0, Math.min(army.length, at - dir * 2)));
        double dx = q[0] - o[0], dz = q[1] - o[1], len = Math.max(1e-3, Math.hypot(dx, dz));
        dx /= len;
        dz /= len;
        return new double[]{p[0] - dz * s[1], p[1] + dx * s[1], dx, dz};
    }

    @Override
    public void tick() {
        Mob mover = mob.getVehicle() instanceof Mob horse ? horse : mob;
        gait.track(mover);
        if (--next > 0) return;
        next = 4;
        double[] here = place(army, index, 0);
        double dx = here[0] - mover.getX(), dz = here[1] - mover.getZ(), dist = Math.hypot(dx, dz);
        lag = dx * here[2] + dz * here[3];
        double pace = CampaignRules.pace(army.pace(), lag);
        // someone caught between a fence and a horse would hold up the whole army
        if (mover.tickCount % 20 < 4) {
            stuck = dist > 4 && mover.position().distanceToSqr(before) < 1 ? stuck + 1 : 0;
            before = mover.position();
            if (stuck > 10 && mob.level() instanceof ServerLevel l) {
                double y = FormationService.ground(l, here[0], here[1], mover.getY());
                if (!Double.isNaN(y)) mover.teleportTo(here[0], y, here[1]);
                stuck = 0;
            }
        }
        if (pace == 0 && dist < 6) { mob.getNavigation().stop(); return; }
        double[] to = dist > 6 ? here : place(army, index, 3.5);
        if (!(mob.level() instanceof ServerLevel level) || !io.github.iixtapout.rebuildrome.core.Chunks.readyAt(level, (int) Math.floor(to[0]), (int) Math.floor(to[1]))) return;
        double y = FormationService.ground(level, to[0], to[1], mover.getY());
        if (Double.isNaN(y)) y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(to[0]), (int) Math.floor(to[1]));
        mob.getNavigation().moveTo(to[0], y, to[1], gait.modifier(mover, Math.max(pace, dist > 6 ? 0.2 : 0)));
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }
}
