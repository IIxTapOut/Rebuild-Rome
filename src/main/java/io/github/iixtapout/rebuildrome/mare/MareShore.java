package io.github.iixtapout.rebuildrome.mare;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What the ordinary generator cannot know of the drawn land: where the ground rises out of the sea by a block or two there is sand and no meadow; the walls
 * of a gorge and of a single rock are stone and not earth; and no water hangs on a slope, for all rivers lie on the level of the sea.
 */
final class MareShore {
    private MareShore() {}

    private static final BlockState SAND = Blocks.SAND.defaultBlockState(), SANDSTONE = Blocks.SANDSTONE.defaultBlockState(), GRAVEL = Blocks.GRAVEL.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState();

    /** After the ordinary surface has been laid, before anything grows. */
    static void surface(ChunkAccess chunk) {
        MareMap map = MareWorld.map();
        drain(chunk);
        cliffs(chunk, map);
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

    /** Springs and pools under the ground come out on steep slopes as whole curtains of water: away with what stands above the level of the sea. */
    private static void drain(ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            for (int y = top; y >= MareMap.SEA; y--) {
                BlockState s = chunk.getBlockState(p.set(x, y, z));
                if (s.getFluidState().isEmpty() && !s.isAir()) break;
                if (!s.isAir()) chunk.setBlockState(p, Blocks.AIR.defaultBlockState(), false);
            }
        }
    }

    /**
     * No springs of lava above the sea, but for the volcanoes, and none of water either where the walls are steep: they would come out as curtains. In the
     * high mountains the springs stay, there they are waterfalls.
     *
     * @param springs only what the plants and springs have brought, a single source in solid rock; otherwise the pools in the caves of steep walls
     */
    static void dry(ChunkAccess chunk, boolean springs) {
        MareMap map = MareWorld.map();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        boolean steep = map.steep(x0 + 8, z0 + 8, 24);
        if (!springs && !steep) return;
        for (MareMap.Volcano v : map.volcanoes()) if (Math.hypot(x0 + 8 - v.x(), z0 + 8 - v.z()) < v.radius() + 12) return;
        boolean falls = !steep && map.high(x0 + 8, z0 + 8) > 70;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = chunk.getSectionIndex(MareMap.SEA + 1); i < chunk.getSectionsCount(); i++) {
            var section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(s -> !s.getFluidState().isEmpty())) continue;
            int y0 = net.minecraft.core.SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int y = Math.max(y0, MareMap.SEA + 1); y < y0 + 16; y++) for (int z = z0; z < z0 + 16; z++) for (int x = x0; x < x0 + 16; x++) {
                BlockState s = chunk.getBlockState(p.set(x, y, z));
                if (!s.is(Blocks.WATER) && !s.is(Blocks.LAVA)) continue;
                boolean lone = springs && solid(chunk, p.set(x, y + 1, z)) && solid(chunk, p.set(x, y - 1, z));
                if (steep ? s.is(Blocks.LAVA) || lone || !springs : lone && (s.is(Blocks.LAVA) || !falls)) chunk.setBlockState(p.set(x, y, z), lone ? STONE : Blocks.CAVE_AIR.defaultBlockState(), false);
            }
        }
    }

    private static boolean solid(ChunkAccess chunk, BlockPos p) {
        BlockState s = chunk.getBlockState(p);
        return !s.isAir() && s.getFluidState().isEmpty();
    }

    private static final BlockState[] ROCK = {STONE, STONE, STONE, Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF.defaultBlockState(), Blocks.CALCITE.defaultBlockState(), Blocks.DIORITE.defaultBlockState()};

    /** Bare rock in layers wherever a gorge or a rock is too steep for earth. */
    private static void cliffs(ChunkAccess chunk, MareMap map) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        if (!map.steep(x0 + 8, z0 + 8, 24)) return;
        double[] h = new double[18 * 18];
        for (int j = 0; j < 18; j++) for (int i = 0; i < 18; i++) h[j * 18 + i] = map.surface(x0 + i - 0.5, z0 + j - 0.5);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int j = 1; j < 17; j++) for (int i = 1; i < 17; i++) {
            double y = h[j * 18 + i], slope = Math.max(Math.abs(h[j * 18 + i + 1] - h[j * 18 + i - 1]), Math.abs(h[(j + 1) * 18 + i] - h[(j - 1) * 18 + i])) / 2;
            int x = x0 + i - 1, z = z0 + j - 1;
            double grain = MareMap.fbm(x / 7.0, z / 7.0, 2, 163);
            if (y < MareMap.SEA || slope < 1.15 + 0.45 * grain) continue;
            int top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            for (int k = 0; k < 6 + 2 * slope; k++) {
                BlockState s = chunk.getBlockState(p.set(x, top - k, z));
                if (s.isAir() || !s.getFluidState().isEmpty()) break;
                double layer = MareMap.fbm(x / 60.0, (top - k) / 5.0 + z / 90.0, 2, 167) * 1.6 + 0.5 + 0.25 * grain;
                chunk.setBlockState(p, ROCK[(int) Math.clamp(layer * ROCK.length, 0, ROCK.length - 1)], false);
            }
        }
    }
}
