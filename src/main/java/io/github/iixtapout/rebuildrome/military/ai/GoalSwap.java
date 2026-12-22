package io.github.iixtapout.rebuildrome.military.ai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Lets one goal take over a soldier completely: all his other goals (but swimming) are put aside and given back later.
 * Target selection is not touched. Weak: an unloaded soldier comes back with fresh goals of his own.
 */
public final class GoalSwap {
    private GoalSwap() {}

    private record Swap(Goal ours, List<WrappedGoal> kept) {}

    private static final Map<Mob, Swap> SWAPS = new WeakHashMap<>();

    /** The goal in charge of this soldier, or null if he follows his own mind. */
    public static Goal active(Mob m) {
        Swap s = SWAPS.get(m);
        return s == null ? null : s.ours;
    }

    /** False if another goal is already in charge. */
    public static boolean take(Mob m, Goal goal) {
        if (SWAPS.containsKey(m)) return false;
        List<WrappedGoal> kept = new ArrayList<>();
        for (WrappedGoal g : List.copyOf(m.goalSelector.getAvailableGoals())) {
            if (g.getGoal() instanceof FloatGoal) continue;
            kept.add(g);
            m.goalSelector.removeGoal(g.getGoal());
        }
        SWAPS.put(m, new Swap(goal, kept));
        m.goalSelector.addGoal(0, goal);
        m.getNavigation().stop();
        return true;
    }

    /** Gives the soldier his own goals back; false if {@code goal} was not in charge. */
    public static boolean giveBack(Mob m, Class<? extends Goal> goal) {
        Swap s = SWAPS.get(m);
        if (s == null || !goal.isInstance(s.ours)) return false;
        SWAPS.remove(m);
        m.goalSelector.removeGoal(s.ours);
        for (WrappedGoal g : s.kept) m.goalSelector.addGoal(g.getPriority(), g.getGoal());
        return true;
    }
}
