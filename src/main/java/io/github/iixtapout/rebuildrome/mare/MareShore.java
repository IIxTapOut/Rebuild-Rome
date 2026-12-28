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
        banks(chunk, map);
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

    /** Sand and gravel along the streams: on the bars in their bends and in patches on both banks. */
    private static void banks(ChunkAccess chunk, MareMap map) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        if (Math.abs(map.river(x0 + 8, z0 + 8)) > 24 || map.coast(x0 + 8, z0 + 8) < -10) return;
        BlockState loose = map.warm(x0 + 8, z0 + 8) > 0.3 ? SAND : GRAVEL;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
            int y = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            if (y < MareMap.SEA - 5 || y > MareMap.SEA + 1) continue;
            double r = map.river(x + 0.5, z + 0.5);
            if (r < -9 || r > 3 || MareMap.fbm(x / 44.0, z / 44.0, 3, 353) + 0.25 * MareMap.fbm(x / 6.0, z / 6.0, 1, 359) < -0.12) continue;
            for (int k = 0; k < 2; k++) {
                BlockState s = chunk.getBlockState(p.set(x, y - k, z));
                if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.PODZOL)) {
                    if (!chunk.getBlockState(p.set(x, y - k - 1, z)).isAir()) chunk.setBlockState(p.set(x, y - k, z), loose, false);
                }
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

    /** The pools in the caves of steep walls would run out as curtains: none above the level of the sea. */
    static void dry(ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        if (!MareWorld.map().steep(x0 + 8, z0 + 8, 24)) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = chunk.getSectionIndex(MareMap.SEA + 1); i < chunk.getSectionsCount(); i++) {
            var section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(s -> !s.getFluidState().isEmpty())) continue;
            int y0 = net.minecraft.core.SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int y = Math.max(y0, MareMap.SEA + 1); y < y0 + 16; y++) for (int z = z0; z < z0 + 16; z++) for (int x = x0; x < x0 + 16; x++)
                if (!chunk.getBlockState(p.set(x, y, z)).getFluidState().isEmpty()) chunk.setBlockState(p, Blocks.CAVE_AIR.defaultBlockState(), false);
        }
    }

    /** Pieces of rock that hang in the air beside steep walls, held by nothing: away with them. What reaches the edge of the chunk may be held next door; only crumbs of it go. */
    static void crumbs(ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ(), low = MareMap.SEA, high = low;
        if (!MareWorld.map().steep(x0 + 8, z0 + 8, 24)) return;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) high = Math.max(high, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x0 + x, z0 + z));
        int tall = high - low + 2;
        if (tall < 5) return;
        byte[] of = new byte[tall * 256];                                       // 0 air, 1 solid, 2 held
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < tall; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockState s = chunk.getBlockState(p.set(x0 + x, low + y, z0 + z));
            if (!s.isAir() && s.getFluidState().isEmpty()) of[y << 8 | z << 4 | x] = 1;
        }
        int[] heap = new int[tall * 256];
        for (int k = 0; k < 256; k++) if (of[k] == 1) flood(of, heap, k, tall);
        for (int k = 256; k < of.length; k++) {
            if (of[k] != 1) continue;
            int n = flood(of, heap, k, tall);
            boolean edge = false;
            for (int i = 0; i < n && !edge; i++) { int x = heap[i] & 15, z = heap[i] >> 4 & 15; edge = x == 0 || x == 15 || z == 0 || z == 15; }
            if (n <= (edge ? 10 : 400)) for (int i = 0; i < n; i++) chunk.setBlockState(p.set(x0 + (heap[i] & 15), low + (heap[i] >> 8), z0 + (heap[i] >> 4 & 15)), Blocks.AIR.defaultBlockState(), false);
        }
    }

    /** Marks everything that hangs together with a block; how many, and which, stands in {@code heap} afterwards. */
    private static int flood(byte[] of, int[] heap, int from, int tall) {
        int n = 0;
        heap[n++] = from;
        of[from] = 2;
        for (int i = 0; i < n; i++) {
            int k = heap[i], x = k & 15, z = k >> 4 & 15, y = k >> 8;
            if (x > 0 && of[k - 1] == 1) { of[k - 1] = 2; heap[n++] = k - 1; }
            if (x < 15 && of[k + 1] == 1) { of[k + 1] = 2; heap[n++] = k + 1; }
            if (z > 0 && of[k - 16] == 1) { of[k - 16] = 2; heap[n++] = k - 16; }
            if (z < 15 && of[k + 16] == 1) { of[k + 16] = 2; heap[n++] = k + 16; }
            if (y > 0 && of[k - 256] == 1) { of[k - 256] = 2; heap[n++] = k - 256; }
            if (y < tall - 1 && of[k + 256] == 1) { of[k + 256] = 2; heap[n++] = k + 256; }
        }
        return n;
    }

    private static BlockState[] mix(net.minecraft.world.level.block.Block... of) { return java.util.Arrays.stream(of).map(net.minecraft.world.level.block.Block::defaultBlockState).toArray(BlockState[]::new); }

    /** Kinds of rock, each from dark to light, so that neighbouring beds go well together: the cold north, limestone round the sea, the desert, slate on the Rhine, the brown pillars of Meteora. */
    private static final BlockState[] NORTH = mix(Blocks.TUFF, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.ANDESITE, Blocks.COBBLESTONE),
            LIME = mix(Blocks.ANDESITE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.DIORITE, Blocks.CALCITE), SANDY = mix(Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.TERRACOTTA, Blocks.SMOOTH_SANDSTONE),
            SLATE = mix(Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.TUFF, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE), BROWN = mix(Blocks.TUFF, Blocks.TUFF, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.STONE, Blocks.DRIPSTONE_BLOCK);
    private static final BlockState COBBLE = Blocks.COBBLESTONE.defaultBlockState(), COARSE = Blocks.COARSE_DIRT.defaultBlockState(), ROOTED = Blocks.ROOTED_DIRT.defaultBlockState();

    private static BlockState[] kind(MareMap map, int x, int z) {
        MareMap.Crag c = map.crag(x, z);
        if (c != null) return c.kind().equals("tower") ? BROWN : LIME;
        if (map.wet(x, z) < 0.17) return SANDY;
        return map.warm(x, z) > 0.36 ? LIME : map.steep(x, z, 0) ? SLATE : NORTH;
    }

    /** In beds that lie nearly level, a little mixed: no stripes, but no confetti either. */
    private static BlockState rock(BlockState[] kind, int x, int y, int z) {
        double bed = MareMap.fbm(y / 5.5 + 1.2 * MareMap.fbm(x / 50.0, z / 50.0, 2, 317), x / 90.0 + z / 90.0, 2, 331), spot = MareMap.fbm(x / 5.0 + y / 4.0, z / 5.0 - y / 6.0, 2, 337);
        return kind[(int) Math.clamp((1.05 * bed + 0.22 * spot + 0.5) * kind.length, 0, kind.length - 1)];
    }

    /** Bare rock where the land is too steep for earth, loose stones below it, and the faces of gorges and single rocks from top to bottom. */
    private static void cliffs(ChunkAccess chunk, MareMap map) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        boolean steep = map.steep(x0 + 8, z0 + 8, 24);
        if (!steep && (map.coast(x0 + 8, z0 + 8) < -10 || map.high(x0 + 8, z0 + 8) < 3) || MareGround.town(chunk)) return;
        double[] h = new double[18 * 18];
        for (int j = 0; j < 18; j++) for (int i = 0; i < 18; i++) h[j * 18 + i] = map.ground(x0 + i - 0.5, z0 + j - 0.5);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        double snowline = MareMap.SEA + 116 + 75 * (map.warm(x0 + 8, z0 + 8) - 0.3);
        BlockState[] land = kind(map, x0 + 8, z0 + 8);
        for (int j = 1; j < 17; j++) for (int i = 1; i < 17; i++) {
            BlockState[] kind = steep ? kind(map, x0 + i - 1, z0 + j - 1) : land;
            int x = x0 + i - 1, z = z0 + j - 1, top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            if (top < MareMap.SEA - 2) continue;
            double dx = h[j * 18 + i + 1] - h[j * 18 + i - 1], dz = h[(j + 1) * 18 + i] - h[(j - 1) * 18 + i], slope = Math.max(Math.abs(dx), Math.abs(dz)) / 2;
            if (steep && slope > 1.1 && map.carved(x + 0.5, z + 0.5) > 0.4) {                   // a worked face: earth only on the ledges
                boolean open = true;
                for (int y = top; y > Math.max(MareMap.SEA - 4, h[j * 18 + i] - 9 - 3 * slope); y--) {
                    BlockState s = chunk.getBlockState(p.set(x, y, z));
                    if (s.isAir() || !s.getFluidState().isEmpty()) { open = true; continue; }
                    boolean ledge = open && s.is(Blocks.GRASS_BLOCK) && slope < 2.2 && MareMap.fbm(x / 8.0 + y, z / 8.0, 2, 347) > -0.1;
                    if (!ledge) chunk.setBlockState(p, rock(kind, x, y, z), false);
                    open = false;
                }
                continue;
            }
            int cover = map.cover(x, z, h[j * 18 + i], dx, dz);
            if (cover != MareMap.ROCK && cover != MareMap.SCREE && cover != MareMap.EARTH) {
                if (slope > 0.9) for (int k = 1; k < 2 + 2 * slope; k++) {                          // thin earth on a steep slope: what shows at the steps is rock
                    BlockState s = chunk.getBlockState(p.set(x, top - k, z));
                    if (s.is(Blocks.DIRT)) chunk.setBlockState(p, rock(kind, x, top - k, z), false);
                }
                continue;
            }
            boolean snow = top > snowline + 9 * MareMap.fbm(x / 24.0, z / 24.0, 2, 367) && slope < 2.5 + 0.8 * MareMap.fbm(x / 7.0, z / 7.0, 2, 373);
            for (int k = 0; k < (cover == MareMap.ROCK ? 5 + 2 * slope : 2); k++) {
                BlockState s = chunk.getBlockState(p.set(x, top - k, z));
                if (s.isAir() || !s.getFluidState().isEmpty()) break;
                if (snow && k == 0) { chunk.setBlockState(p, Blocks.SNOW_BLOCK.defaultBlockState(), false); continue; }
                double grain = MareMap.fbm(x / 3.0, z / 3.0, 1, 349);
                chunk.setBlockState(p, cover == MareMap.ROCK ? rock(kind, x, top - k, z) : cover == MareMap.EARTH ? grain > 0.2 ? ROOTED : COARSE : kind == SANDY ? SANDSTONE : grain > 0.35 ? COBBLE : grain > -0.1 && k == 0 ? GRAVEL : grain > -0.4 && h[j * 18 + i] < 110 ? COARSE : STONE, false);
            }
        }
    }
}
