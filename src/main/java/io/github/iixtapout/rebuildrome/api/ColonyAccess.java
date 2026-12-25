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

    /** A hut of the colony, finished or not. {@code hut} = id of the hut block, {@code level} 0 = not built yet. */
    record Building(String hut, int level, BlockPos pos, BlockPos corner1, BlockPos corner2) {}

    /** All huts of the colony, those still under construction included. */
    default java.util.List<Building> buildings(ServerLevel level, int colonyId) { return java.util.List.of(); }

    /** Names of all style packs the colonies of this level build with. */
    default java.util.Set<String> stylePacks(ServerLevel level) { return java.util.Set.of(); }

    /** Does this place lie inside the colony's border? */
    default boolean claims(ServerLevel level, int colonyId, BlockPos pos) { return false; }

    /** Adds the land within {@code chunks} chunks around a place to the colony, as far as nobody else owns it. */
    default void claim(ServerLevel level, int colonyId, BlockPos around, int chunks) {}

    /**
     * What became of an order. {@code WAITING}: the hut is there, but nobody works in it yet (ask again later);
     * {@code NO_BUILDER}: the colony has no builder with a finished hut; {@code NOT_YET}: research is missing.
     */
    enum Order { ORDERED, NO_COLONY, OUTSIDE, NOT_YET, BLOCKED, WAITING, NO_BUILDER }

    /**
     * Has the colony's builders put up a new building, the way the build tool does it.
     *
     * @param hut    id of the hut block, or null for a decoration
     * @param path   blueprint of the first level inside the pack
     * @param anchor where the hut block (or the anchor of the decoration) goes; {@code turns} = clockwise quarter turns
     * @param name   translation key shown in the list of orders (decorations)
     */
    default Order orderNew(ServerLevel level, int colonyId, String hut, String pack, String path, BlockPos anchor, int turns, String name,
                           net.minecraft.world.entity.player.Player player) { return Order.NO_COLONY; }

    /**
     * Has a hut raised by one level. {@code NOT_YET}: no builder is good enough or research is missing; {@code BLOCKED}: it has
     * its highest level already, or there is no blueprint for the next one.
     */
    default Order upgradeHut(ServerLevel level, int colonyId, BlockPos hut, net.minecraft.world.entity.player.Player player) { return Order.NO_COLONY; }

    /** Founds the player's colony with its town hall at {@code pos} (the hut is placed, its order follows once there is a builder); returns its id or −1. */
    default int found(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner, String name, String pack, String path, int turns) { return -1; }

    /** Dev/test helper: founds a real colony (GameTests only); returns its id or -1. */
    int createColonyForTest(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner, String name);

    /** Dev/test helper: places a hut ("barracks", "warehouse", "townhall" …) and registers it with the given level. */
    default boolean addBuildingForTest(ServerLevel level, BlockPos pos, String hut, int buildingLevel,
                                       net.minecraft.world.entity.player.Player placer) { return false; }

    /** Loads the storehouses of a colony nobody is in, so that goods can be counted, fetched and brought there from afar. */
    default void wake(ServerLevel level, int colonyId) {}

    /** Raiders are in the colony. */
    default boolean raided(ServerLevel level, int colonyId) { return false; }

    /**
     * The citizens spend their free time in this town. Called every other second while a player is about; every worker gets
     * one short break a day. Never while they sleep, eat, are ill or the colony is raided.
     */
    default void leisure(ServerLevel level, int colonyId, Leisure town) {}

    /** All citizens are in a better mood for some days (great games). */
    default void cheer(ServerLevel level, int colonyId, int days) {}

    /** Dev/test helper: what the workers wait for, with who is to bring it. */
    default java.util.List<String> wantsForTest(ServerLevel level, int colonyId) { return java.util.List.of(); }

    /** Dev/test helper: hands every worker what he has asked for; returns what that was. */
    default java.util.List<String> supplyForTest(ServerLevel level, int colonyId) { return java.util.List.of(); }

    /** Dev/test helper: that many new citizens appear at the town centre; returns their entities. */
    default java.util.List<net.minecraft.world.entity.Entity> settleForTest(ServerLevel level, int colonyId, int count) { return java.util.List.of(); }

    /** Dev/test helper: gives every builder's hut somebody to work there, and its first level if {@code finished}. */
    default void staffBuildersForTest(ServerLevel level, int colonyId, boolean finished) {}

    /** Makes things: returns how many of {@code count} pieces were made. */
    interface Maker {
        int make(net.minecraft.world.item.ItemStack thing, int count);

        /** Could one piece be made right now? */
        boolean can(net.minecraft.world.item.ItemStack thing);
    }

    /**
     * Every thing a builder waits for and nobody in the colony brings is offered to {@code maker}. What he makes goes to the
     * warehouse, or to the builder himself if there is none. Returns how many pieces that were.
     */
    default int serveBuilders(ServerLevel level, int colonyId, boolean warehouse, Maker maker) { return 0; }

    /** Puts items into the colony's first warehouse; returns how many fit. */
    default int putInStorage(ServerLevel level, int colonyId, net.minecraft.world.item.ItemStack stack) { return 0; }

    /** A build order of the colony's builders: Structurize pack name, blueprint path, position, orientation (see {@link #turn}). */
    record StructureOrder(String pack, String path, BlockPos pos, int orientation) {}

    /** Turns a position relative to the anchor of a blueprint the way the builders do for this orientation. */
    default BlockPos turn(BlockPos relative, int orientation) { return relative; }

    /**
     * Orders the colony's builders to turn a decoration into another blueprint at the same place; false if that is not
     * possible (no such colony, or an order for this place exists already). {@code name} = translation key.
     */
    default boolean orderUpgrade(ServerLevel level, int colonyId, StructureOrder to, String name, int fromLevel) { return false; }

    /** Gives every builder of the colony experience in his craft; returns how many learnt something. */
    default int trainBuilders(ServerLevel level, int colonyId, double experience) { return 0; }

    /** Current build orders (huts and decorations) of the colony. */
    default java.util.List<StructureOrder> structureOrders(ServerLevel level, int colonyId) { return java.util.List.of(); }

    /** Dev/test helper: removes a colony created by {@link #createColonyForTest}. */
    void deleteColonyForTest(ServerLevel level, int colonyId);

    /** No-op implementation when MineColonies is not installed. */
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
