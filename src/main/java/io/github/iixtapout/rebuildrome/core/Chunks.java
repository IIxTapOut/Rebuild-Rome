package io.github.iixtapout.rebuildrome.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Is the land really there? {@code Level.hasChunk} answers yes as soon as somebody has asked for a chunk, even while it is still
 * being generated; reading it then stops the whole game until it is done.
 */
public final class Chunks {
    private Chunks() {}

    /** True if the chunk can be read without waiting. Only on the server thread (elsewhere always false). */
    public static boolean ready(ServerLevel level, int cx, int cz) { return level.getChunkSource().getChunkNow(cx, cz) != null; }

    /** The same for the chunk of a column. */
    public static boolean readyAt(ServerLevel level, int x, int z) { return ready(level, x >> 4, z >> 4); }

    /** All chunks of a piece of land given by two corners. */
    public static boolean ready(ServerLevel level, int x0, int z0, int x1, int z1) {
        for (int cz = z0 >> 4; cz <= z1 >> 4; cz++)
            for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) if (!ready(level, cx, cz)) return false;
        return true;
    }

    /** All chunks within {@code r} blocks of a place, seen as a square. */
    public static boolean around(ServerLevel level, BlockPos c, int r) { return ready(level, c.getX() - r, c.getZ() - r, c.getX() + r, c.getZ() + r); }
}
