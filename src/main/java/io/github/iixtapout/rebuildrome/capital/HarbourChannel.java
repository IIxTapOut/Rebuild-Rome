package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.road.RoadBuilder;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * The way out of a harbour: from the basin through its rim and the beach to the open water, on one level with the sea, between
 * two moles with a light at their heads.
 */
final class HarbourChannel {
    private HarbourChannel() {}

    /** Columns from the edge of the basin to the last one that is dug; half width of the water; depth. */
    static final int LONGEST = 84, HALF = 4, DEEP = 5;

    /**
     * @param middle of the wonder, one block above its ground: the ground is the level of the water
     * @param front  where the harbour looks, {@code mouth} = blocks from the middle to the edge of its basin
     */
    static PlacementQueue.Job dig(BlockPos middle, int[] front, int mouth, BlockState mole) {
        return new PlacementQueue.Job() {
            private int length = -1, next;

            @Override
            public boolean step(ServerLevel level, int budget) {
                if (length < 0) {
                    length = open(level, middle, front, mouth);
                    if (length < 0) { RebuildRome.LOGGER.warn("[Capital] the harbour at {} finds no open water", middle.toShortString()); return true; }
                    RebuildRome.LOGGER.info("[Capital] channel of the harbour at {}: {} blocks to the sea", middle.toShortString(), length);
                }
                for (int n = 0; n < 4 && next <= length + 6; n++, next++) row(level, middle, front, mouth + next, next == length + 5, next <= length + 5, mole);
                return next > length + 6;
            }

            @Override public String describe() { return "digging the channel of a harbour"; }
        };
    }

    private static BlockPos at(BlockPos middle, int[] f, int out, int side, int y) { return new BlockPos(middle.getX() + f[0] * out + f[1] * side, y, middle.getZ() + f[1] * out - f[0] * side); }

    /** Distance from the edge of the basin at which the water is open and deep across the whole channel, −1 = nowhere. */
    static int open(ServerLevel level, BlockPos middle, int[] f, int mouth) {
        int run = 0;
        for (int i = 8; i <= LONGEST; i++) {
            boolean wet = true;
            for (int side = -HALF; side <= HALF && wet; side += 2)
                for (int y = 1; y <= 3 && wet; y++) wet = level.getFluidState(at(middle, f, mouth + i, side, middle.getY() - y)).is(Fluids.WATER);
            run = wet ? run + 1 : 0;
            if (run == 4) return i - 3;
        }
        return -1;
    }

    private static void row(ServerLevel level, BlockPos middle, int[] f, int out, boolean head, boolean moles, BlockState mole) {
        int sea = middle.getY() - 1;
        BlockState water = Blocks.WATER.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int side = -HALF - 2; side <= HALF + 2; side++) {
            boolean way = Math.abs(side) <= HALF;
            for (int y = sea + 24; y > sea; y--) {                               // whatever stood or grew there
                BlockPos p = at(middle, f, out, side, y);
                if (!level.getBlockState(p).isAir() && (way || RoadBuilder.natural(level.getBlockState(p)))) level.setBlock(p, air, Block.UPDATE_CLIENTS);
            }
            if (way) {
                for (int y = sea; y > sea - DEEP; y--) level.setBlock(at(middle, f, out, side, y), water, Block.UPDATE_CLIENTS);
                BlockPos bed = at(middle, f, out, side, sea - DEEP);
                if (!level.getBlockState(bed).blocksMotion() && !level.getFluidState(bed).is(Fluids.WATER)) level.setBlock(bed, Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS);
            } else if (moles) {
                for (int y = sea; y > sea - 24; y--) {
                    BlockPos p = at(middle, f, out, side, y);
                    BlockState s = level.getBlockState(p);
                    if (y < sea - DEEP && s.blocksMotion()) break;
                    if (!s.blocksMotion() || RoadBuilder.natural(s)) level.setBlock(p, mole, Block.UPDATE_CLIENTS);       // the quay of the harbour itself stays as it is
                }
            }
            if (head && Math.abs(side) == HALF + 1) {
                for (int y = sea; y > sea - 24 && !level.getBlockState(at(middle, f, out, side, y)).blocksMotion(); y--) level.setBlock(at(middle, f, out, side, y), mole, Block.UPDATE_CLIENTS);
                for (int k = 1; k <= 3; k++) level.setBlock(at(middle, f, out, side, sea + k), mole, Block.UPDATE_CLIENTS);
                level.setBlock(at(middle, f, out, side, sea + 4), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
