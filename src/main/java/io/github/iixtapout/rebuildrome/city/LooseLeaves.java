package io.github.iixtapout.rebuildrome.city;

import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.IntBinaryOperator;

/**
 * What is left in the air when a wood has been cleared: crowns whose trunk stood somewhere else, single leaves, vines on nothing. Everything
 * green in a square of land that does not hang together with a trunk goes; crowns of trees outside keep theirs, because a border is read as well.
 */
final class LooseLeaves {
    /** Side of a square looked at in one go, land read around it, blocks above the ground, and how far leaves reach from their trunk. */
    static final int SIDE = 32, BORDER = 8, HIGH = 44, REACH = 7;

    private LooseLeaves() {}

    private static final byte LOG = 1, LEAF = 2, HELD = 3;

    /**
     * @param ground height of the ground of a world column, {@link Integer#MIN_VALUE} = leave this column alone
     * @return blocks removed
     */
    static int sweep(ServerLevel level, int x0, int z0, IntBinaryOperator ground) {
        int w = SIDE + 2 * BORDER, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int z = 0; z < SIDE; z += 2) for (int x = 0; x < SIDE; x += 2) {
            int g = ground.applyAsInt(x0 + x, z0 + z);
            if (g == Integer.MIN_VALUE) continue;
            low = Math.min(low, g);
            high = Math.max(high, g);
        }
        if (high == Integer.MIN_VALUE) return 0;
        int h = high - low + HIGH;
        byte[] what = new byte[w * w * h];
        IntArrayFIFOQueue q = new IntArrayFIFOQueue();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int z = 0; z < w; z++) for (int x = 0; x < w; x++) {
            int wx = x0 + x - BORDER, wz = z0 + z - BORDER;
            if (!level.hasChunk(wx >> 4, wz >> 4)) return 0;
            var chunk = level.getChunk(wx >> 4, wz >> 4);
            int top = Math.min(h, chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx & 15, wz & 15) + 2 - low);
            for (int y = 0; y < top; y++) {
                BlockState s = chunk.getBlockState(p.set(wx, low + y, wz));
                if (s.isAir()) continue;
                int i = (y * w + z) * w + x;
                if (s.is(BlockTags.LOGS)) { what[i] = LOG; q.enqueue(i); }
                else if (leaf(s)) { what[i] = LEAF; any = true; }
            }
        }
        if (!any) return 0;
        for (int ring = 0; ring < REACH; ring++)
            for (int n = q.size(); n > 0; n--) {
                int i = q.dequeueInt(), x = i % w, z = i / w % w, y = i / (w * w);
                for (Direction d : Direction.values()) {
                    int a = x + d.getStepX(), b = z + d.getStepZ(), c = y + d.getStepY();
                    if (a < 0 || b < 0 || c < 0 || a >= w || b >= w || c >= h) continue;
                    int j = (c * w + b) * w + a;
                    if (what[j] == LEAF) { what[j] = HELD; q.enqueue(j); }
                }
            }
        int gone = 0;
        for (int y = h - 1; y >= 0; y--) for (int z = BORDER; z < BORDER + SIDE; z++) for (int x = BORDER; x < BORDER + SIDE; x++) {
            if (what[(y * w + z) * w + x] != LEAF) continue;
            int wx = x0 + x - BORDER, wz = z0 + z - BORDER;
            if (ground.applyAsInt(wx, wz) == Integer.MIN_VALUE) continue;
            level.setBlock(p.set(wx, low + y, wz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            gone++;
            for (int k = 1; k <= 12; k++) {                              // vines and mosses that hung from it, snow that lay on it
                BlockState s = level.getBlockState(p.set(wx, low + y - k, wz));
                if (s.isAir() || !(s.getBlock() instanceof net.minecraft.world.level.block.VineBlock || s.getBlock() instanceof net.minecraft.world.level.block.GrowingPlantBlock)) break;
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (level.getBlockState(p.set(wx, low + y + 1, wz)).is(Blocks.SNOW)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return gone;
    }

    private static boolean leaf(BlockState s) {
        return s.is(BlockTags.LEAVES) && !(s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT));
    }
}
