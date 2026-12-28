package io.github.iixtapout.rebuildrome.mare;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Where a town is to stand the ground is exactly the one the town was drawn for: no cave opens in the market place, no pool lies where the
 * gymnasion belongs. Around it the land goes over into what the world generator has made of it.
 */
final class MareGround {
    private MareGround() {}

    /** Radius of the exact ground by rank of the place, breadth of the seam around it, how far down nothing is hollow. */
    private static final int[] EXACT = {0, 78, 132, 232};
    private static final int SEAM = 30, SOLID = 14;
    private static final BlockState STONE = Blocks.STONE.defaultBlockState(), WATER = Blocks.WATER.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState();

    /** Distance from the middle of a place. Cities are squares, and in Rome the mausoleum of Augustus stands in a corner. */
    private static double far(MareWorld.Place t, double x, double z) {
        return t.rank() >= 2 ? Math.max(Math.abs(x - t.x()), Math.abs(z - t.z())) : Math.hypot(x - t.x(), z - t.z());
    }

    /** Does this chunk lie under a town or village? */
    static boolean town(ChunkAccess chunk) {
        int x = chunk.getPos().getMiddleBlockX(), z = chunk.getPos().getMiddleBlockZ();
        for (MareWorld.Place t : MareWorld.places()) if (far(t, x, z) < EXACT[t.rank()] + 14) return true;
        for (MareWorld.Wonder w : MareWorld.wonders()) if (w.on(x, z, 14)) return true;
        return false;
    }

    /** After the noise, before grass and sand are laid. */
    static void level(ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        MareMap map = null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (MareWorld.Place t : MareWorld.places()) {
            int r = EXACT[t.rank()];
            if (Math.abs(x0 + 8 - t.x()) > r + SEAM + 8 || Math.abs(z0 + 8 - t.z()) > r + SEAM + 8) continue;
            if (map == null) map = MareWorld.map();
            for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
                double d = far(t, x + 0.5, z + 0.5), w = Math.clamp((r + SEAM - d) / SEAM, 0, 1);
                if (w > 0) column(chunk, p, x, z, map.surface(x + 0.5, z + 0.5), w * w * (3 - 2 * w));
            }
        }
        for (MareWorld.Wonder w : MareWorld.wonders()) {
            if (!w.on(x0 + 8, z0 + 8, SEAM + 8)) continue;
            if (map == null) map = MareWorld.map();
            for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
                double d = Math.max(Math.abs(x - w.x()), Math.abs(z - w.z())), t = Math.clamp((w.reach() + SEAM - d) / SEAM, 0, 1);
                if (t > 0) column(chunk, p, x, z, map.surface(x + 0.5, z + 0.5), t * t * (3 - 2 * t));
            }
        }
    }

    private static void column(ChunkAccess chunk, BlockPos.MutableBlockPos p, int x, int z, double drawn, double w) {
        int now = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z), top = (int) Math.floor(now + (drawn - now) * w), sea = MareMap.SEA - 1;
        for (int y = now; y > top; y--) chunk.setBlockState(p.set(x, y, z), y > sea ? AIR : WATER, false);
        for (int y = Math.max(now, sea) + 1; y > sea && y <= chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z); y++) chunk.setBlockState(p.set(x, y, z), AIR, false);       // a pool above the ground
        for (int y = top; y > top - SOLID * w; y--) {
            BlockState s = chunk.getBlockState(p.set(x, y, z));
            if (s.isAir() || !s.getFluidState().isEmpty()) chunk.setBlockState(p, STONE, false);
        }
        for (int y = top + 1; y <= sea; y++) if (chunk.getBlockState(p.set(x, y, z)).isAir()) chunk.setBlockState(p, WATER, false);
    }
}
