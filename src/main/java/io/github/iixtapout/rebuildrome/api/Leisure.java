package io.github.iixtapout.rebuildrome.api;

import net.minecraft.core.BlockPos;

/** What a town has to offer somebody with a little time: seats, fountains, a corner to chat. For the citizens of a colony. */
public interface Leisure {
    enum Kind { SIT, WATER, VIEW, BUY, PRAY, TALK }

    /**
     * A place that is his for the time being.
     *
     * @param walk where to go first; {@code block} for a seat the block one sits on
     */
    record Seat(Kind kind, BlockPos walk, BlockPos block, double x, double y, double z, float yaw, Object mark) {}

    /** A free place, rather not too far; somebody who stands alone in a square is happy about company. Null if there is none. */
    Seat find(BlockPos from);

    /** Still his for so many ticks; whoever does not say so any more has left. */
    void keep(Seat s, int ticks);

    void leave(Seat s);

    /** How many stand there together, he included (a chat). */
    int company(Seat s);
}
