package io.github.iixtapout.rebuildrome.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Signposts with arms that point somewhere (Supplementaries way signs). */
public interface SignAccess {
    /** One arm: its text and the position it points at. */
    record Arm(String text, BlockPos target) {}

    /**
     * Places a signpost at {@code pos} (the post looks like {@code post}, e.g. a fence) with up to two arms.
     * @return false if no signpost mod is present (nothing placed)
     */
    boolean placeWaySign(ServerLevel level, BlockPos pos, BlockState post, Arm up, Arm down);

    SignAccess NONE = (level, pos, post, up, down) -> false;
}
