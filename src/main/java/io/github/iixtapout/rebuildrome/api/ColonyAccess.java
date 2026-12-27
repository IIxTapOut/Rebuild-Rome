package io.github.iixtapout.rebuildrome.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.function.Consumer;

/**
 * Everything the rest of the mod needs from the player's towns. Implemented by {@code town/Towns}; up to 0.7 by MineColonies, hence the name.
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

    /** A player colony as seen by the core. */
    record ColonyInfo(int id, String name, BlockPos center, io.github.iixtapout.rebuildrome.empire.ColonyStats stats) {}

    /** The colony whose territory contains {@code pos}. */
    java.util.Optional<ColonyInfo> colonyAt(ServerLevel level, BlockPos pos);

    /** All player colonies in this level. */
    java.util.List<ColonyInfo> colonies(ServerLevel level);

    /** True if the player belongs to the colony (owner, officer, friend). */
    boolean isMember(ServerLevel level, int colonyId, net.minecraft.world.entity.player.Player player);

    /** True if the player founded the colony or has taken it over: his purse stands in for it. */
    default boolean isOwner(ServerLevel level, int colonyId, net.minecraft.world.entity.player.Player player) { return false; }

    /** Items of this kind in the colony's warehouses. */
    int countInStorage(ServerLevel level, int colonyId, net.minecraft.world.item.Item item);

    /** Takes up to {@code count} items from the warehouses; returns how many were taken. */
    int takeFromStorage(ServerLevel level, int colonyId, net.minecraft.world.item.Item item, int count);

    /** Takes up to {@code count} items of the first kind matching {@code filter} (e.g. any food); empty if none. */
    default net.minecraft.world.item.ItemStack takeMatching(ServerLevel level, int colonyId,
                                                            java.util.function.Predicate<net.minecraft.world.item.ItemStack> filter, int count) {
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    /** Counts all items matching {@code filter} in the warehouses. */
    default int countMatching(ServerLevel level, int colonyId, java.util.function.Predicate<net.minecraft.world.item.ItemStack> filter) {
        return 0;
    }

    /** Centres of all player colonies in this level (AI settlements keep their distance). */
    java.util.List<BlockPos> colonyCenters(ServerLevel level);

    /** Two opposite corners of every finished building. */
    default java.util.List<BlockPos[]> buildingAreas(ServerLevel level, int colonyId) { return java.util.List.of(); }

    /** A building, finished or not: {@code path} of its blueprint without level, {@code level} 0 = not built yet. */
    record Building(String path, int level, BlockPos pos, BlockPos corner1, BlockPos corner2) {}

    /** All buildings, those still under construction included. */
    default java.util.List<Building> buildings(ServerLevel level, int colonyId) { return java.util.List.of(); }

    /** Does this place lie inside the colony's border? */
    default boolean claims(ServerLevel level, int colonyId, BlockPos pos) { return false; }

    /** Adds the land within {@code chunks} chunks around a place to the colony, as far as nobody else owns it. */
    default void claim(ServerLevel level, int colonyId, BlockPos around, int chunks) {}

    /** Dev/test helper: founds a real colony (GameTests only); returns its id or -1. */
    int createColonyForTest(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner, String name);

    /** Dev/test helper: places a hut ("barracks", "warehouse", "townhall" …) and registers it with the given level. */
    default boolean addBuildingForTest(ServerLevel level, BlockPos pos, String hut, int buildingLevel,
                                       net.minecraft.world.entity.player.Player placer) { return false; }

    /** All citizens are in a better mood for some days (great games). */
    default void cheer(ServerLevel level, int colonyId, int days) {}

    /** Dev/test helper: that many new citizens appear at the town centre; returns their entities. */
    default java.util.List<net.minecraft.world.entity.Entity> settleForTest(ServerLevel level, int colonyId, int count) { return java.util.List.of(); }

    /** Puts items into the colony's first warehouse; returns how many fit. */
    default int putInStorage(ServerLevel level, int colonyId, net.minecraft.world.item.ItemStack stack) { return 0; }

    /** A build order of the colony's builders: Structurize pack name, blueprint path, position, orientation (see {@link #turn}). */
    record StructureOrder(String pack, String path, BlockPos pos, int orientation) {}

    /** Turns a position relative to the anchor of a blueprint the way the builders do for this orientation. */
    default BlockPos turn(BlockPos relative, int orientation) { return relative; }

    /** Gives every builder of the colony experience in his craft; returns how many learnt something. */
    default int trainBuilders(ServerLevel level, int colonyId, double experience) { return 0; }

    /** Current build orders (huts and decorations) of the colony. */
    default java.util.List<StructureOrder> structureOrders(ServerLevel level, int colonyId) { return java.util.List.of(); }

    /** Dev/test helper: removes a colony created by {@link #createColonyForTest}. */
    void deleteColonyForTest(ServerLevel level, int colonyId);

    /** A world without towns. */
    ColonyAccess NONE = new ColonyAccess() {
        @Override public void onBuildingFinished(Consumer<BuildingFinished> listener) {}
        @Override public int citizenCount(int colonyId) { return 0; }
        @Override public java.util.List<BlockPos> colonyCenters(ServerLevel level) { return java.util.List.of(); }
        @Override public java.util.Optional<ColonyInfo> colonyAt(ServerLevel level, BlockPos pos) { return java.util.Optional.empty(); }
        @Override public java.util.List<ColonyInfo> colonies(ServerLevel level) { return java.util.List.of(); }
        @Override public boolean isMember(ServerLevel level, int colonyId, net.minecraft.world.entity.player.Player player) { return false; }
        @Override public int countInStorage(ServerLevel level, int colonyId, net.minecraft.world.item.Item item) { return 0; }
        @Override public int takeFromStorage(ServerLevel level, int colonyId, net.minecraft.world.item.Item item, int count) { return 0; }
        @Override public int createColonyForTest(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner, String name) { return -1; }
        @Override public void deleteColonyForTest(ServerLevel level, int colonyId) {}
    };
}
