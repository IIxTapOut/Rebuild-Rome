package io.github.iixtapout.rebuildrome.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Reads a {@link HeightGrid} of natural ground from the world (ignores leaves, logs, plants, snow layers). */
public final class TerrainSampler {
    private TerrainSampler() {}

    /**
     * @param origin world position of grid cell (0,0); its Y is the top of the scan
     * @param minY   lowest Y to scan down to
     */
    public static HeightGrid sample(Level level, BlockPos origin, int width, int depth, int minY) {
        int[] h = new int[width * depth];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                int y = origin.getY();
                for (; y > minY; y--) {
                    pos.set(origin.getX() + x, y, origin.getZ() + z);
                    if (isNaturalGround(level.getBlockState(pos))) break;
                }
                h[z * width + x] = y;
            }
        }
        return new HeightGrid(width, depth, h);
    }

    static boolean isNaturalGround(BlockState state) {
        if (state.isAir() || !state.blocksMotion() || state.is(Blocks.BARRIER)) return false;
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) return false;
        // tall plants that block the way but carry no ground: a bamboo grove is not a hill of columns
        return !state.is(Blocks.BAMBOO) && !state.is(Blocks.CACTUS) && !state.is(Blocks.PUMPKIN) && !state.is(Blocks.MELON)
                && !state.is(Blocks.BROWN_MUSHROOM_BLOCK) && !state.is(Blocks.RED_MUSHROOM_BLOCK) && !state.is(Blocks.MUSHROOM_STEM)
                && !state.is(Blocks.BEE_NEST) && !state.is(Blocks.COCOA) && !state.is(Blocks.MANGROVE_ROOTS);
    }
}
