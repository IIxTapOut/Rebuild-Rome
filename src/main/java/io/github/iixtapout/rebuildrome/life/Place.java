package io.github.iixtapout.rebuildrome.life;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** A town as far as its people in the streets are concerned. */
public interface Place {
    /** North-west column of its map, and the size of that map. */
    int x0();
    int z0();
    int w();
    int d();

    int NO = Integer.MIN_VALUE;

    /** Height of the ground block of a column people may walk on, {@link #NO} if it is none. */
    int walk(int column);

    enum Use { HOME, WORK, INN, BATHS, SIGHT, STORE, /** not for everybody, and not every day: the Curia, the Colosseum */ HALL }

    /** A building with a way in: the column outside its entrance, the side it lies on (0 north, 1 east, 2 south, 3 west) and its ground. */
    record Building(Use use, int x, int z, int side, int level, int minX, int minZ, int maxX, int maxZ, String id) {}

    List<Building> buildings();

    /** Marked places: {kind, x, y, z, yaw}, world coordinates. */
    List<int[]> spots();

    /** Columns where people come from outside and leave again. */
    List<int[]> gates();

    /** Building sites: columns next to them. */
    default List<int[]> works() { return List.of(); }

    /** Size of the town: tier 0–5 and people who live there. */
    int tier();
    int citizens();

    /** Colony whose citizens spend their free time here, −1 = none. */
    default int colony() { return -1; }

    /** Whose garrison walks its rounds here; null = the soldiers the player has sent out. */
    default java.util.UUID settlement() { return null; }

    /** Clothes of its people: the first part of the names of their textures, empty = tunic and toga. */
    default String folk() { return ""; }

    /** Something is wrong: everybody runs home. */
    boolean alarm(ServerLevel level);

    /** The ground is being dug up at the moment: nobody looks at the streets anew. */
    default boolean busy() { return false; }

    /** Share of the people who are only passing: they come round a corner and go out of sight again, instead of living behind a door nearby. */
    default double passing() { return 0; }

    /** How much more goes on here than in a town of its size. */
    default double bustle() { return 1; }

    /**
     * Something draws people to one building, or lets them out of it again.
     *
     * @param building its id
     * @param in       they go there; otherwise they come from there
     * @param togas    only senators
     */
    record Rush(String building, boolean in, boolean togas) {}

    /** What is on at this time, or null. */
    default Rush rush(ServerLevel level) { return null; }

    /** Somebody known by name: his look, and near which building he is at this hour (empty = at home). */
    record Regular(String id, net.minecraft.network.chat.Component name, Townsman.Wardrobe wardrobe, int face, String where) {}

    default List<Regular> regulars(ServerLevel level) { return List.of(); }

    /** Middle of a square with this name, as column of the map {x, z}; null if there is none. */
    default int[] square(String id) { return null; }

    /** The player speaks to one of them. */
    default void addressed(net.minecraft.server.level.ServerPlayer p, String regular) {}

    /** What one of them says to a player who comes by; null for nothing. */
    default net.minecraft.network.chat.Component greets(net.minecraft.server.level.ServerPlayer p, String regular) { return null; }

    /** Changes when anything above has changed. */
    int version();

    default BlockPos middle(int y) { return new BlockPos(x0() + w() / 2, y, z0() + d() / 2); }
}
