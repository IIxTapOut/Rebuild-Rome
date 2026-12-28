package io.github.iixtapout.rebuildrome.mare;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** Where the ground rises out of the drawn sea by a block or two, there is sand and no meadow: the shore ends at the water, not before it. */
final class MareShore {
    private MareShore() {}

    private static final BlockState SAND = Blocks.SAND.defaultBlockState(), SANDSTONE = Blocks.SANDSTONE.defaultBlockState(), GRAVEL = Blocks.GRAVEL.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState();

    /** After the ordinary surface has been laid, before anything grows. */
    static void surface(ChunkAccess chunk) {
        MareMap map = MareWorld.map();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        double near = map.coast(x0 + 8, z0 + 8);
        if (near < -90 || near > 40) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
            int y = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            if (y < MareMap.SEA - 6 || y > MareMap.SEA + 3) continue;
            double c = map.coast(x + 0.5, z + 0.5);
            if (c > 2) continue;
            BlockState top = chunk.getBlockState(p.set(x, y, z));
            if (!top.is(Blocks.GRASS_BLOCK) && !top.is(Blocks.DIRT) && !top.is(Blocks.COARSE_DIRT) && !top.is(Blocks.PODZOL)) continue;
            boolean steep = map.high(x, z) > 34;
            for (int k = 0; k < 4; k++) {
                if (chunk.getBlockState(p.set(x, y - k, z)).isAir() || !chunk.getBlockState(p).getFluidState().isEmpty()) break;
                chunk.setBlockState(p, k == 3 ? steep ? STONE : SANDSTONE : steep ? GRAVEL : SAND, false);
            }
        }
    }
}
