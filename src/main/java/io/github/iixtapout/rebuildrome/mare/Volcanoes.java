package io.github.iixtapout.rebuildrome.mare;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** What Vesuvius and Aetna are made of: green slopes below, bare rock and ash above, cold streams of lava, and the lake of lava in the crater. */
final class Volcanoes {
    private Volcanoes() {}

    private static final BlockState BASALT = Blocks.BASALT.defaultBlockState(), SMOOTH = Blocks.SMOOTH_BASALT.defaultBlockState(), BLACK = Blocks.BLACKSTONE.defaultBlockState(), TUFF = Blocks.TUFF.defaultBlockState(),
            GRAVEL = Blocks.GRAVEL.defaultBlockState(), MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState(), LAVA = Blocks.LAVA.defaultBlockState(), COARSE = Blocks.COARSE_DIRT.defaultBlockState();

    /** After the ordinary surface has been laid, before anything grows. */
    static void surface(ChunkAccess chunk) {
        MareMap map = MareWorld.map();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (MareMap.Volcano v : map.volcanoes()) {
            if (Math.abs(x0 + 8 - v.x()) > v.radius() + 12 || Math.abs(z0 + 8 - v.z()) > v.radius() + 12) continue;
            for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) column(chunk, v, x, z);
        }
    }

    private static void column(ChunkAccess chunk, MareMap.Volcano v, int x, int z) {
        double d = Math.hypot(x + 0.5 - v.x(), z + 0.5 - v.z());
        if (d > v.radius()) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int y = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z), lava = (int) Math.round(MareMap.rim(v)) - MareMap.LAVA;
        double grain = MareMap.fbm(x / 9.0, z / 9.0, 3, 97), up = 1 - d / v.radius(), n = MareMap.fbm(x / 34.0, z / 34.0, 3, 101);
        if (d < v.crater() * 1.25 && y < lava + 4) {                          // floor and walls of the crater
            for (int k = y; k > y - 7; k--) chunk.setBlockState(p.set(x, k, z), y < lava ? MAGMA : grain > 0.1 ? MAGMA : BASALT, false);
            for (int k = y + 1; k <= lava; k++) chunk.setBlockState(p.set(x, k, z), LAVA, false);
            return;
        }
        double a = Math.atan2(z - v.z(), x - v.x()) + 0.35 * MareMap.fbm(x / 80.0, z / 80.0, 2, 103);
        boolean stream = MareMap.fbm(Math.cos(a) * 2.3 + v.x(), Math.sin(a) * 2.3, 2, 107) > 0.42 + 0.35 * (1 - up) && up > 0.12;       // tongues of old lava, narrower farther down
        if (!stream && up < 0.42 + 0.14 * n) return;                           // below it is green
        for (int k = 0; k < 5; k++) {
            BlockState s = stream ? grain > 0.25 ? BLACK : grain > -0.3 ? BASALT : SMOOTH
                    : up < 0.56 + 0.1 * n ? grain > 0.15 ? GRAVEL : grain > -0.25 ? COARSE : TUFF
                    : grain > 0.35 ? BLACK : grain > 0 ? BASALT : grain > -0.35 ? TUFF : GRAVEL;
            if (s == GRAVEL && k == 4) s = TUFF;                                // nothing falls into a cave
            p.set(x, y - k, z);
            if (!chunk.getBlockState(p).isAir() && chunk.getBlockState(p).getFluidState().isEmpty()) chunk.setBlockState(p, s, false);
        }
    }
}
