package io.github.iixtapout.rebuildrome.military.elephant;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** The man in the tower during a battle: he looks at the enemy and throws javelins (UnitAbilities); the animal finds its way itself. */
final class MahoutGoal extends Goal {
    private final Mob mob;

    MahoutGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override public boolean canUse() { return true; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        if (mob.getTarget() != null) mob.getLookControl().setLookAt(mob.getTarget(), 60, 60);
    }
}
