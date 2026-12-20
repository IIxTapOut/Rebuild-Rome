package io.github.iixtapout.rebuildrome.api;

import net.minecraft.core.BlockPos;

import java.util.function.Consumer;

/**
 * Everything the core needs from the player's city system. Implemented by integration/minecolonies.
 * Core modules must only use this interface, never MineColonies classes directly.
 */
public interface ColonyAccess {

    /** A finished construction or upgrade, as seen by the core. */
    record BuildingFinished(int colonyId, BlockPos corner1, BlockPos corner2, int newLevel) {}

    /** Called after a building was constructed or upgraded (used for the terrain pass and city tiers). */
    void onBuildingFinished(Consumer<BuildingFinished> listener);

    int citizenCount(int colonyId);

    /** No-op implementation when MineColonies is not installed. */
    ColonyAccess NONE = new ColonyAccess() {
        @Override public void onBuildingFinished(Consumer<BuildingFinished> listener) {}
        @Override public int citizenCount(int colonyId) { return 0; }
    };
}
