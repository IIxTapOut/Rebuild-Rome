package io.github.iixtapout.rebuildrome.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.function.Consumer;

/**
 * Everything the core needs from the player's city system. Implemented by integration/minecolonies.
 * Core modules must only use this interface, never MineColonies classes directly.
 */
public interface ColonyAccess {

    /** A finished construction or upgrade, as seen by the core. */
    /**
     * @param anchor position of the hut block (= blueprint anchor); the building's ground level is anchor.y - 1
     */
    record BuildingFinished(ServerLevel level, int colonyId, BlockPos anchor, BlockPos corner1, BlockPos corner2, int newLevel) {}

    /** Called after a building was constructed or upgraded (used for the terrain pass and city tiers). */
    void onBuildingFinished(Consumer<BuildingFinished> listener);

    int citizenCount(int colonyId);

    /** Centres of all player colonies in this level (AI settlements keep their distance). */
    java.util.List<BlockPos> colonyCenters(ServerLevel level);

    /** Dev/test helper: founds a real colony (GameTests only); returns its id or -1. */
    int createColonyForTest(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner, String name);

    /** Dev/test helper: removes a colony created by {@link #createColonyForTest}. */
    void deleteColonyForTest(ServerLevel level, int colonyId);

    /** No-op implementation when MineColonies is not installed. */
    ColonyAccess NONE = new ColonyAccess() {
        @Override public void onBuildingFinished(Consumer<BuildingFinished> listener) {}
        @Override public int citizenCount(int colonyId) { return 0; }
        @Override public java.util.List<BlockPos> colonyCenters(ServerLevel level) { return java.util.List.of(); }
        @Override public int createColonyForTest(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner, String name) { return -1; }
        @Override public void deleteColonyForTest(ServerLevel level, int colonyId) {}
    };
}
