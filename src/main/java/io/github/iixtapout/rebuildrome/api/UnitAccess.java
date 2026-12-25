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

    /** Releases the soldier from the player's service (Recruits: owner and unit count). */
    default void dismiss(Mob soldier, net.minecraft.server.level.ServerPlayer player) {}

    /** Food items the soldier carries (Recruits eat from their own inventory when hungry). */
    default int foodCount(Mob soldier) {
        return 0;
    }

    /** Puts an item into the soldier's pack; false if it does not fit or the soldier has no pack. */
    default boolean giveItem(Mob soldier, net.minecraft.world.item.ItemStack stack) {
        return false;
    }

    /** Makes the soldier attack players and foreign soldiers on sight (bandits), not animals or villagers. */
    default void setAggressive(Mob soldier) {}

    /** Raiding: attacks everything that is not allied – citizens, guards, players, livestock (raid parties). */
    default void setRaiding(Mob soldier) {}

    /** True if the soldier belongs to this player. */
    default boolean isOwnedBy(Mob soldier, java.util.UUID player) {
        return false;
    }

    /** The player he belongs to, or null. */
    default java.util.UUID owner(Mob soldier) {
        return null;
    }

    /** Ticks between two blows with his weapon. */
    default int attackInterval(Mob soldier) {
        return 20;
    }

    /** True if the soldier belongs to any player. */
    default boolean owned(Mob soldier) {
        return false;
    }

    /** True if the soldier would attack this creature on sight (enemy faction, monster, enemy player). */
    default boolean hostile(Mob soldier, net.minecraft.world.entity.LivingEntity other) {
        return other instanceof net.minecraft.world.entity.monster.Enemy;
    }

    /** Where the soldier has to stay near: his post, or his commander while he follows him; null = free. */
    default net.minecraft.world.phys.Vec3 post(Mob soldier) {
        return null;
    }

    /** Owned soldier follows its owner. */
    default void followOwner(Mob soldier) {}

    /** True while the soldier is told to follow his owner. */
    default boolean following(Mob soldier) { return false; }

    /** Bodyguards: never hungry, never disheartened. */
    default void tend(Mob soldier) {}

    /** Ends his flight from an enemy: he stands where he is. */
    default void stand(Mob soldier) { soldier.getNavigation().stop(); }

    /** Knocks his shield aside for a while. */
    default void disableShield(Mob soldier) { soldier.stopUsingItem(); }

    /** Attacks nobody by himself (a wounded man in camp), or everybody hostile again. */
    default void setPassive(Mob soldier, boolean passive) {}

    UnitAccess NONE = (soldier, pos) -> soldier.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
}
