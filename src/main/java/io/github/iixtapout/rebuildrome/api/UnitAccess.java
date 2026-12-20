package io.github.iixtapout.rebuildrome.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;

/**
 * Orders for soldiers as seen by the core. Implemented by integration/recruits (works without an owning player);
 * the fallback just walks vanilla mobs there once.
 */
public interface UnitAccess {

    /** Makes the soldier go to {@code pos} and keep returning there (guard post; a new position moves it). */
    void holdPosition(Mob soldier, BlockPos pos);

    /** True while the soldier is busy with an enemy (patrols pause then). */
    default boolean inCombat(Mob soldier) {
        return soldier.getTarget() != null && soldier.getTarget().isAlive();
    }

    /** Makes the soldier the player's own unit (Recruits: hire, owner, team). False if refused (e.g. unit limit). */
    default boolean hire(Mob soldier, net.minecraft.server.level.ServerPlayer player) {
        return true;
    }

    UnitAccess NONE = (soldier, pos) -> soldier.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
}
