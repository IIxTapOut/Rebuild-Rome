package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.city.plan.CityMap;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.road.RoadBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * Greenery on the ground the houses of an insula leave free: hedged gardens with a fountain, olive groves, cypresses and
 * flower beds. Entrances, kerbs and lots that are still empty stay clear.
 */
final class Gardens {
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    private static final int LARGEST = 15;

    private final ServerLevel level;
    private final CityState.City city;
    private final CityStyle style;
    private final CityPlan plan;
    private final CityMap land;
    private final int[] ground;
    private final byte[] use;
    private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
    private Random rnd;

    /** @param ground height of every column after the works; {@code use} = what it is used for */
    Gardens(ServerLevel level, CityState.City city, CityMap land, int[] ground, byte[] use) {
        this.level = level;
        this.city = city;
        this.style = CityStyle.of(city.people);
        this.plan = city.plan;
        this.land = land;
        this.ground = ground;
        this.use = use;
    }

    /** Plants everything that is free in this insula. */
    void plant(Rect insula) {
        int w = insula.sizeX(), d = insula.sizeZ();
        boolean[] free = free(insula);
        rnd = new Random(city.x0 * 341873128712L + city.z0 * 132897987541L + insula.minX() * 7919L + insula.minZ());
        for (int n = 0; n < 12; n++) {
            Rect r = largest(free, w, d);
            if (r == null) return;
            garden(new Rect(insula.minX() + r.minX(), insula.minZ() + r.minZ(), insula.minX() + r.maxX(), insula.minZ() + r.maxZ()));
            for (int z = Math.max(0, r.minZ() - 1); z <= Math.min(d - 1, r.maxZ() + 1); z++)
                for (int x = Math.max(0, r.minX() - 1); x <= Math.min(w - 1, r.maxX() + 1); x++) free[z * w + x] = false;
        }
    }

    private boolean[] free(Rect insula) {
        int w = insula.sizeX(), d = insula.sizeZ();
        boolean[] free = new boolean[w * d];
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int gx = insula.minX() + x, gz = insula.minZ() + z, i = gz * plan.w + gx;
                if (gx < 1 || gz < 1 || gx >= plan.w - 1 || gz >= plan.d - 1 || land.fixed[i] || land.water[i] || use[i] == CityPlan.WALL) continue;
                boolean kerb = false;
                for (int k = 0; k < 4; k++) kerb |= use[(gz + CityWorks.DZ[k]) * plan.w + gx + CityWorks.DX[k]] == CityPlan.STREET;
                free[z * w + x] = !kerb && use[i] != CityPlan.STREET
                        && RoadBuilder.natural(level.getBlockState(p.set(city.x0 + gx, ground[i], city.z0 + gz))) && level.getBlockState(p).blocksMotion()
                        && level.getBlockState(p.setY(ground[i] + 1)).canBeReplaced();
            }
        for (Lot l : plan.lots) {
            Rect r = l.rect().expand(1);
            clear(free, insula, r);
            int dx = CityWorks.DX[l.side()], dz = CityWorks.DZ[l.side()], far = 4;                       // the way to the door
            clear(free, insula, new Rect(Math.min(l.doorX(), l.doorX() + dx * far) - Math.abs(dz) * 2, Math.min(l.doorZ(), l.doorZ() + dz * far) - Math.abs(dx) * 2,
                    Math.max(l.doorX(), l.doorX() + dx * far) + Math.abs(dz) * 2, Math.max(l.doorZ(), l.doorZ() + dz * far) + Math.abs(dx) * 2));
        }
        return free;
    }

    private static void clear(boolean[] free, Rect insula, Rect r) {
        for (int z = Math.max(insula.minZ(), r.minZ()); z <= Math.min(insula.maxZ(), r.maxZ()); z++)
            for (int x = Math.max(insula.minX(), r.minX()); x <= Math.min(insula.maxX(), r.maxX()); x++) free[(z - insula.minZ()) * insula.sizeX() + x - insula.minX()] = false;
    }

    /** The largest free rectangle, no side above {@link #LARGEST}; null if nothing is left that is worth planting. */
    private static Rect largest(boolean[] free, int w, int d) {
        int[] run = new int[w];
        Rect best = null;
        int most = 14;
        for (int z = 0; z < d; z++) {
            for (int x = 0; x < w; x++) run[x] = free[z * w + x] ? Math.min(LARGEST, run[x] + 1) : 0;
            for (int x = 0; x < w; x++) {
                int h = run[x];
                for (int e = x; e < Math.min(w, x + LARGEST) && h >= 3; e++) {
                    h = Math.min(h, run[e]);
                    if (h < 3 || e - x + 1 < 3 || (e - x + 1) * h <= most) continue;
                    most = (e - x + 1) * h;
                    best = new Rect(x, z - h + 1, e, z);
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ kinds

    private void garden(Rect r) {
        int least = Math.min(r.sizeX(), r.sizeZ()), low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) { low = Math.min(low, y(x, z)); high = Math.max(high, y(x, z)); }
        if (style.rich()) { splendid(r, low, least, low == high); return; }
        if (least >= 7 && low == high && rnd.nextInt(3) > 0) hortus(r, low);
        else if (least >= 5) grove(r);
        else bed(r);
    }

    private int y(int x, int z) { return ground[z * plan.w + x]; }

    /** In a rich city: a lawn with a clipped hedge, crossing paths, a fountain, statue or pine in the middle, cypresses in the corners and flowers in patterns. */
    private void splendid(Rect r, int y, int least, boolean flat) {
        int mx = r.centerX(), mz = r.centerZ();
        boolean along = r.sizeX() >= r.sizeZ();
        BlockState one = pick(FLOWERS), two = pick(FLOWERS), path = style.joint().defaultBlockState();
        if (least < 7 || !flat) {                                         // a strip: slim cypresses, flowers in between
            int n = along ? r.sizeX() : r.sizeZ();
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
                int i = along ? x - r.minX() : z - r.minZ(), c = Math.abs(along ? z - mz : x - mx), gy = y(x, z);
                set(x, gy, z, style.soil().defaultBlockState());
                boolean rim = least >= 5 && (x == r.minX() || x == r.maxX() || z == r.minZ() || z == r.maxZ());
                if (rim) set(x, gy + 1, z, hedge());
                else if ((i + c) % 2 == 0) set(x, gy + 1, z, c % 2 == 0 ? one : two);
            }
            for (int i = 2; i < n - 1; i += 5) {
                int x = along ? r.minX() + i : mx, z = along ? mz : r.minZ() + i;
                clear(x, y(x, z) + 1, z);
                cypress(x, y(x, z) + 1, z);
            }
            return;
        }
        int kind = least >= 11 ? rnd.nextInt(3) : 3;
        for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
            boolean edge = x == r.minX() || x == r.maxX() || z == r.minZ() || z == r.maxZ(), way = Math.abs(x - mx) <= (least >= 11 ? 1 : 0) || Math.abs(z - mz) <= (least >= 11 ? 1 : 0);
            int near = Math.max(Math.abs(x - mx), Math.abs(z - mz));
            boolean square = near <= (least >= 11 ? 4 : 2);
            set(x, y, z, way || square ? path : style.soil().defaultBlockState());
            if (way || square) set(x, y + 1, z, Blocks.AIR.defaultBlockState());
            else if (edge) set(x, y + 1, z, hedge());
            else if (Math.min(Math.min(x - r.minX(), r.maxX() - x), Math.min(z - r.minZ(), r.maxZ() - z)) == 1) set(x, y + 1, z, (x + z) % 2 == 0 ? one : two);
        }
        piece(new String[]{"fons", "pinus2", "statua2", rnd.nextBoolean() ? "statua1" : "candelabrum"}[kind], mx, y, mz, rnd.nextInt(4));
        int out = least >= 11 ? 4 : 2;
        if (least >= 9) for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) {      // in the four lawns
            int x = (a < 0 ? r.minX() + 2 : r.maxX() - 2), z = b < 0 ? r.minZ() + 2 : r.maxZ() - 2;
            if (Math.abs(x - mx) <= out || Math.abs(z - mz) <= out) continue;
            clear(x, y + 1, z);
            cypress(x, y + 1, z);
        }
        if (least >= 11) for (int k = 0; k < 4; k++) piece("sedes", mx + CityWorks.DX[k] * 0 + (k == 1 ? 4 : k == 3 ? -4 : 0), y, mz + (k == 2 ? 4 : k == 0 ? -4 : 0), new int[]{0, 1, 2, 3}[k]);
    }

    private void clear(int x, int y, int z) { set(x, y, z, Blocks.AIR.defaultBlockState()); }

    private void piece(String name, int x, int y, int z, int turns) {
        var job = Avenue.piece(level, Avenue.own(city.people, name), new BlockPos(city.x0 + x, y, city.z0 + z), turns);
        while (job != null && !job.step(level, 4096)) { }
    }

    /** A garden behind a hedge: paths crossing in the middle, a fountain or a cypress, four beds of flowers. */
    private void hortus(Rect r, int y) {
        int mx = r.centerX(), mz = r.centerZ();
        boolean fountain = Math.min(r.sizeX(), r.sizeZ()) >= 9;
        BlockState[] flowers = {pick(FLOWERS), pick(FLOWERS)};
        for (int z = r.minZ(); z <= r.maxZ(); z++)
            for (int x = r.minX(); x <= r.maxX(); x++) {
                boolean edge = x == r.minX() || x == r.maxX() || z == r.minZ() || z == r.maxZ(), path = Math.abs(x - mx) <= 0 || Math.abs(z - mz) <= 0;
                boolean middle = Math.max(Math.abs(x - mx), Math.abs(z - mz)) <= (fountain ? 2 : 1);
                if (path || middle) set(x, y, z, Blocks.GRAVEL.defaultBlockState());
                if (path || middle) set(x, y + 1, z, Blocks.AIR.defaultBlockState());
                else if (edge) set(x, y + 1, z, hedge());
                else if (Math.max(Math.abs(x - mx), Math.abs(z - mz)) == Math.min(r.sizeX(), r.sizeZ()) / 2 - 1 && Math.abs(x - mx) == Math.abs(z - mz)) set(x, y + 1, z, hedge());
                else set(x, y + 1, z, rnd.nextInt(10) < 6 ? flowers[(x < mx) == (z < mz) ? 0 : 1] : Blocks.SHORT_GRASS.defaultBlockState());
            }
        if (!fountain) { cypress(mx, y + 1, mz); return; }
        BlockState rim = north() ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(io.github.iixtapout.rebuildrome.RebuildRome.MOD_ID, style.palms() ? "smooth_marble" : "marble_bricks")).defaultBlockState();
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) set(mx + dx, y + 1, mz + dz, dx == 0 && dz == 0 ? Blocks.WATER.defaultBlockState() : rim);
        for (int k = 0; k < 4; k++) {                                    // urns with flowers at the corners of the basin
            int x = mx + (k % 2 == 0 ? -1 : 1), z = mz + (k < 2 ? -1 : 1);
            set(x, y + 2, z, Blocks.POTTED_FLOWERING_AZALEA.defaultBlockState());
        }
    }

    /** Olive trees with room between them; on a slope they simply stand at different heights. */
    private void grove(Rect r) {
        int nx = Math.max(1, (r.sizeX() + 1) / 6), nz = Math.max(1, (r.sizeZ() + 1) / 6);
        for (int b = 0; b < nz; b++)
            for (int a = 0; a < nx; a++) {
                int x = r.minX() + (int) ((a + 0.5) * r.sizeX() / nx), z = r.minZ() + (int) ((b + 0.5) * r.sizeZ() / nz);
                if (rnd.nextInt(5) == 0) cypress(x, y(x, z) + 1, z);
                else olive(x, y(x, z) + 1, z);
            }
        scatter(r, 7);
    }

    /** Date palm: a slender trunk, sometimes bent, and hanging fronds. */
    private void palm(int x, int y, int z) {
        BlockState log = of("coconut_log", Blocks.JUNGLE_LOG).defaultBlockState(), leaf = leaf(of("coconut_leaves", Blocks.JUNGLE_LEAVES));
        int h = 5 + rnd.nextInt(3), s = rnd.nextInt(4), bent = rnd.nextInt(3) == 0 ? 1 : 0;
        for (int k = 0; k < h; k++) set(x + (k >= h - 2 ? CityWorks.DX[s] * bent : 0), y + k, z + (k >= h - 2 ? CityWorks.DZ[s] * bent : 0), log);
        int cx = x + CityWorks.DX[s] * bent, cz = z + CityWorks.DZ[s] * bent, t = y + h;
        set(cx, t, cz, leaf);
        for (int k = 0; k < 4; k++) {
            int dx = CityWorks.DX[k], dz = CityWorks.DZ[k];
            air(cx + dx, t, cz + dz, leaf);
            air(cx + 2 * dx, t, cz + 2 * dz, leaf);
            air(cx + 3 * dx, t - 1, cz + 3 * dz, leaf);
        }
        for (int dx = -1; dx <= 1; dx += 2) for (int dz = -1; dz <= 1; dz += 2) { air(cx + dx, t, cz + dz, leaf); air(cx + 2 * dx, t - 1, cz + 2 * dz, leaf); }
    }

    /** A narrow strip: cypresses at its ends, flowers in between. */
    private void bed(Rect r) {
        boolean along = r.sizeX() >= r.sizeZ();
        int n = along ? r.sizeX() : r.sizeZ();
        for (int i = 1; i < n; i += 6) {
            int x = along ? r.minX() + i : r.centerX(), z = along ? r.centerZ() : r.minZ() + i;
            cypress(x, y(x, z) + 1, z);
        }
        scatter(r, 3);
    }

    private void scatter(Rect r, int every) {
        BlockState f = pick(FLOWERS);
        for (int z = r.minZ(); z <= r.maxZ(); z++)
            for (int x = r.minX(); x <= r.maxX(); x++) {
                if (rnd.nextInt(every) != 0 || !level.getBlockState(p.set(city.x0 + x, y(x, z) + 1, city.z0 + z)).isAir()) continue;
                set(x, y(x, z) + 1, z, rnd.nextInt(3) == 0 ? Blocks.SHORT_GRASS.defaultBlockState() : f);
            }
    }

    // ------------------------------------------------------------------ plants

    private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.ALLIUM, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.AZURE_BLUET, Blocks.WHITE_TULIP, Blocks.PINK_TULIP, Blocks.DANDELION};

    private BlockState pick(Block[] of) { return of[rnd.nextInt(of.length)].defaultBlockState(); }

    private BlockState hedge() {
        if (style.rich()) return leaf(rnd.nextInt(6) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES);
        return style.palms() ? leaf(of("tamarix_leaves", Blocks.ACACIA_LEAVES)) : leaf(rnd.nextInt(7) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.OAK_LEAVES); }

    private static BlockState leaf(Block b) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(LeavesBlock.PERSISTENT) ? s.setValue(LeavesBlock.PERSISTENT, true) : s;
    }

    /** A block of Nature's Spirit, or the vanilla one that comes closest. */
    private static Block of(String id, Block otherwise) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("natures_spirit", id)).orElse(otherwise);
    }

    private boolean north() { return java.util.stream.Stream.of(CityStyle.GALLIC, CityStyle.GERMANIC, CityStyle.THRACIAN, CityStyle.SCYTHIAN).anyMatch(s -> s.road() == style.road()); }

    private void cypress(int x, int y, int z) {
        if (style.palms()) { palm(x, y, z); return; }
        boolean steppe = style.road() == CityStyle.SCYTHIAN.road();       // poplars there, firs in the North, cypresses round the sea
        BlockState log = steppe ? Blocks.BIRCH_LOG.defaultBlockState() : north() ? Blocks.SPRUCE_LOG.defaultBlockState() : of("cypress_log", Blocks.SPRUCE_LOG).defaultBlockState(),
                leaf = leaf(steppe ? Blocks.BIRCH_LEAVES : north() ? of("fir_leaves", Blocks.SPRUCE_LEAVES) : of("cypress_leaves", Blocks.SPRUCE_LEAVES));
        int h = 6 + rnd.nextInt(3);
        for (int k = 0; k < h; k++) {
            set(x, y + k, z, k < h - 2 ? log : leaf);
            if (k < 1 || k > h - 2) continue;
            for (int s = 0; s < 4; s++) air(x + CityWorks.DX[s], y + k, z + CityWorks.DZ[s], leaf);
        }
        set(x, y + h, z, leaf);
    }

    private void olive(int x, int y, int z) {
        if (style.palms()) { palm(x, y, z); return; }
        boolean birch = north() && rnd.nextInt(3) == 0;
        BlockState log = birch ? Blocks.BIRCH_LOG.defaultBlockState() : north() ? Blocks.OAK_LOG.defaultBlockState() : of("olive_log", Blocks.OAK_LOG).defaultBlockState(),
                leaf = leaf(birch ? Blocks.BIRCH_LEAVES : north() ? Blocks.OAK_LEAVES : of("olive_leaves", Blocks.OAK_LEAVES));
        int h = 2 + rnd.nextInt(2);
        for (int k = 0; k <= h; k++) set(x, y + k, z, log);
        for (int dy = -1; dy <= 2; dy++)
            for (int dz = -2; dz <= 2; dz++)
                for (int dx = -2; dx <= 2; dx++) {
                    double far = (dx * dx + dz * dz) / 5.5 + (dy - 0.4) * (dy - 0.4) / 2.6;
                    if (far > 1 || far > 0.75 && rnd.nextInt(3) == 0) continue;
                    air(x + dx, y + h + dy, z + dz, leaf);
                }
    }

    private void air(int x, int y, int z, BlockState s) { if (level.getBlockState(p.set(city.x0 + x, y, city.z0 + z)).isAir()) level.setBlock(p, s, FLAGS); }

    private void set(int x, int y, int z, BlockState s) { level.setBlock(p.set(city.x0 + x, y, city.z0 + z), s, FLAGS); }
}
