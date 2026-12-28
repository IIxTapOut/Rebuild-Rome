package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.city.plan.CityMap;
import io.github.iixtapout.rebuildrome.road.RoadBuilder;
import io.github.iixtapout.rebuildrome.road.RoadState;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

/**
 * Reads the land around the groma, some thousand columns per tick: natural ground below trees and plants, water, and
 * everything somebody has built. Overland roads count as open ground, the city takes them over.
 */
public final class LandSurvey {
    public final ServerLevel level;
    /** World column of map column (0,0). */
    public final int x0, z0, w, d;
    private final int[] ground, water;
    private final boolean[] fixed, road;
    /** Lava pools and ravines: ground that has to be filled up, whatever is planned there. */
    final boolean[] pit;
    /** Top of an old ruin that has to go ({@link Ruins#NONE} elsewhere); such columns are open ground. */
    final int[] ruin;
    private int[] ruins;
    /** What the works of this city have laid out before; null for a first plan. */
    private CityState.City own;
    private short[] laid;
    private CityStyle style = CityStyle.ROMAN;
    private java.util.Set<net.minecraft.world.level.block.Block> works = java.util.Set.of();
    /** What was taken for somebody's work, for the log. */
    private final java.util.Map<net.minecraft.world.level.block.Block, Integer> foreign = new java.util.HashMap<>();
    private int next;

    /** @param sites two opposite corners of every building of the colony, those under construction included */
    public LandSurvey(ServerLevel level, int x0, int z0, int w, int d, List<BlockPos[]> sites) {
        this.level = level;
        this.x0 = x0;
        this.z0 = z0;
        this.w = w;
        this.d = d;
        ground = new int[w * d];
        water = new int[w * d];
        fixed = new boolean[w * d];
        road = new boolean[w * d];
        pit = new boolean[w * d];
        ruin = new int[w * d];
        Arrays.fill(ruin, Ruins.NONE);
        Arrays.fill(water, CityMap.DRY);
        for (BlockPos[] s : sites) {
            int ax = Math.min(s[0].getX(), s[1].getX()) - x0, bx = Math.max(s[0].getX(), s[1].getX()) - x0;
            int az = Math.min(s[0].getZ(), s[1].getZ()) - z0, bz = Math.max(s[0].getZ(), s[1].getZ()) - z0;
            for (int z = Math.max(0, az); z <= Math.min(d - 1, bz); z++)
                for (int x = Math.max(0, ax); x <= Math.min(w - 1, bx); x++) fixed[z * w + x] = true;
        }
        for (RoadState.Road r : RoadState.get(level).roads())
            for (int k = 0; k < r.points(); k++) {
                int px = r.px[k] - x0, pz = r.pz[k] - z0;
                if (px < -6 || pz < -6 || px > w + 6 || pz > d + 6) continue;
                for (int z = Math.max(0, pz - 6); z <= Math.min(d - 1, pz + 6); z++)
                    for (int x = Math.max(0, px - 6); x <= Math.min(w - 1, px + 6); x++) road[z * w + x] = true;
            }
    }

    /** The streets, terraces and lanterns of this city are its own work and not somebody else's. */
    LandSurvey knowing(CityState.City city) {
        own = city.laid == null ? null : city;
        style = CityStyle.of(city.people);
        works = style.blocks();
        laid = city.laid == null ? null : city.laid.clone();             // as it was before the works that begin now
        return this;
    }

    /** The land of a king nobody has lived on yet: what stands there has grown by itself (ant hills, the rubble round a portal) and goes like a ruin. */
    private boolean royal;

    LandSurvey royal(boolean yes) {
        royal = yes;
        return this;
    }

    /** Ticks somebody must have been near a piece of land before what stands there may be his work. */
    private static final long LIVED = 20 * 60 * 6;

    private boolean untouched(int x, int z) { return royal && level.getChunk(x >> 4, z >> 4).getInhabitedTime() < LIVED; }

    /** Has the city laid out this column before? */
    boolean own(int i) { return own != null && laid[i] != CityState.City.NONE; }

    /** Chunk columns the survey needs (all must be loaded before {@link #step}). */
    public boolean loaded() {
        return Chunks.ready(level, x0, z0, x0 + w - 1, z0 + d - 1);
    }

    public double progress() { return next / (double) (w * d); }

    /** Reads up to {@code columns} columns; true when done. */
    public boolean step(int columns) {
        if (ruins == null) ruins = Ruins.tops(level, x0, z0, w, d);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < columns && next < w * d; n++, next++) {
            int x = x0 + next % w, z = z0 + next / w, y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            boolean built = false;
            net.minecraft.world.level.block.Block first = null;
            int top = 0;
            if (own(next) && !own.walled && own.plan.use[next] == io.github.iixtapout.rebuildrome.city.plan.CityPlan.WALL) {
                ground[next] = laid[next];                           // a wall under construction is simply built once more
                continue;
            }
            int street = own(next) ? laid[next] : Integer.MIN_VALUE;
            for (; y > level.getMinBuildHeight(); y--) {
                BlockState s = level.getBlockState(p.set(x, y, z));
                if (s.isAir()) continue;
                boolean wild = RoadBuilder.natural(s);
                if (!wild && street != Integer.MIN_VALUE) {
                    if (fitting(s, y - street, style)) continue;
                    wild = y <= street && works.contains(s.getBlock());
                }
                if (!wild && water[next] != CityMap.DRY) wild = true;                 // a wreck on the sea bed is nobody's house
                if (!wild && s.is(net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE) && level.getBiome(p).is(net.minecraft.tags.BiomeTags.IS_TAIGA)) continue;   // boulders
                if (!wild && first == null) { first = s.getBlock(); top = y; }
                if (!s.getFluidState().isEmpty() && (s.getBlock() instanceof LiquidBlock || wild && !s.blocksMotion())) {
                    if (s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) { pit[next] = true; break; }
                    if (water[next] == CityMap.DRY) water[next] = y;
                    continue;
                }
                if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) && wild) continue;
                if (!s.blocksMotion() || plant(s)) { built |= !wild; continue; }
                built |= !wild;
                break;
            }
            ground[next] = y;
            if (built && ruins[next] != Ruins.NONE && !fixed[next] && !own(next)) ruin[next] = Math.max(ruins[next], y);
            else if (built && !road[next] && !fixed[next] && first != null && untouched(x, z)) ruin[next] = Math.max(top, y);
            else if (built && !road[next]) {
                fixed[next] = true;
                if (first != null) foreign.merge(first, 1, Integer::sum);
            }
        }
        return next >= w * d;
    }

    /** The blocks that made columns count as built on, most frequent first. */
    String foreign() {
        return foreign.entrySet().stream().sorted(java.util.Map.Entry.comparingByValue(java.util.Comparator.reverseOrder())).limit(12)
                .map(e -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(e.getKey()) + " " + e.getValue()).collect(java.util.stream.Collectors.joining(", "));
    }

    /** Lantern posts and parapets of the city, by their height above the street. */
    static boolean fitting(BlockState s, int above, CityStyle style) {
        return above >= 1 && above <= 2 && s.is(style.road().lanternPost())
                || above == 3 && s.is(net.minecraft.world.level.block.Blocks.LANTERN) || above == 1 && s.is(style.parapet());
    }

    private static boolean plant(BlockState s) {
        var b = s.getBlock();
        return b == net.minecraft.world.level.block.Blocks.BAMBOO || b == net.minecraft.world.level.block.Blocks.CACTUS || b == net.minecraft.world.level.block.Blocks.PUMPKIN
                || b == net.minecraft.world.level.block.Blocks.MELON || b == net.minecraft.world.level.block.Blocks.BEE_NEST || b == net.minecraft.world.level.block.Blocks.COCOA
                || b == net.minecraft.world.level.block.Blocks.MANGROVE_ROOTS || b == net.minecraft.world.level.block.Blocks.MUSHROOM_STEM
                || b == net.minecraft.world.level.block.Blocks.RED_MUSHROOM_BLOCK || b == net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM_BLOCK;
    }

    /** The survey as a file for the test bench (docs/systeme/stadtplaner.md): size, heights, water, what is built on. */
    public void write(java.nio.file.Path file) throws java.io.IOException {
        java.nio.file.Files.createDirectories(file.getParent());
        try (var o = new java.io.DataOutputStream(new java.util.zip.GZIPOutputStream(java.nio.file.Files.newOutputStream(file)))) {
            o.writeInt(w);
            o.writeInt(d);
            for (int i = 0; i < w * d; i++) {
                o.writeShort(ground[i]);
                o.writeShort(water[i] == CityMap.DRY ? Short.MIN_VALUE : water[i]);
                o.writeBoolean(fixed[i]);
            }
        }
    }

    /** Heights for the map on the client: two bytes per column (y, or {@code Short.MIN_VALUE} for water), packed. */
    byte[] picture() {
        var b = new java.io.ByteArrayOutputStream();
        try (var o = new java.io.DataOutputStream(new java.util.zip.GZIPOutputStream(b))) {
            for (int i = 0; i < w * d; i++) o.writeShort(water[i] != CityMap.DRY ? Short.MIN_VALUE : ground[i]);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return b.toByteArray();
    }

    /** Half the width up to which a cut in the land is closed, and how deep it must be to count as one. */
    private static final int NARROW = 7, DEEP = 5;

    /**
     * Ravines go right across the land, and a city would have to end at them. They are too narrow to matter: the planner sees the ground as if
     * they were closed, and the works fill them wherever the city comes to lie. Brooks and rivers stay, their water reaches up to the banks.
     *
     * @param g heights, changed where there is one; returns the water without that at the bottom of a ravine
     */
    private int[] ravines(int[] g) {
        int[] closed = spread(spread(g, 1), -1), wet = water.clone();
        for (int i = 0; i < g.length; i++) {
            if (fixed[i] || own(i) || closed[i] - Math.max(g[i], water[i]) < DEEP) continue;
            g[i] = closed[i];
            wet[i] = CityMap.DRY;
            pit[i] = true;
        }
        return wet;
    }

    /** Highest ({@code sign} 1) or lowest (−1) ground within {@link #NARROW} blocks, first along x, then along z. */
    private int[] spread(int[] of, int sign) {
        int[] a = new int[of.length], b = new int[of.length];
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int m = of[z * w + x] * sign;
                for (int k = Math.max(0, x - NARROW); k <= Math.min(w - 1, x + NARROW); k++) m = Math.max(m, of[z * w + k] * sign);
                a[z * w + x] = m;
            }
        for (int z = 0; z < d; z++)
            for (int x = 0; x < w; x++) {
                int m = a[z * w + x];
                for (int k = Math.max(0, z - NARROW); k <= Math.min(d - 1, z + NARROW); k++) m = Math.max(m, a[k * w + x]);
                b[z * w + x] = m * sign;
            }
        return b;
    }

    /** What is taken: that of others, and in the drawn world the land where the harbour or the pyramids of the city are to stand. */
    private boolean[] wonders() {
        if (!io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) return fixed;
        boolean[] out = null;
        for (var t : io.github.iixtapout.rebuildrome.mare.MareWorld.wonders()) {
            if (t.x() + t.reach() < x0 || t.z() + t.reach() < z0 || t.x() - t.reach() >= x0 + w || t.z() - t.reach() >= z0 + d) continue;
            if (out == null) out = fixed.clone();
            for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) if (t.on(x0 + x, z0 + z, 4)) out[z * w + x] = true;
        }
        return out == null ? fixed : out;
    }

    /** The land as the planner sees it. Under a house the ground of the surroundings is assumed, not its roof. */
    public CityMap map() {
        int[] g = ground.clone();
        ArrayDeque<Integer> q = new ArrayDeque<>();
        boolean[] known = new boolean[w * d];
        for (int i = 0; i < w * d; i++) {
            if (fixed[i] && own(i)) g[i] = laid[i];
            if ((!fixed[i] || own(i)) && ruin[i] == Ruins.NONE) { known[i] = true; q.add(i); }
        }
        while (!q.isEmpty()) {
            int i = q.poll(), x = i % w, z = i / w;
            for (int k = 0; k < 4; k++) {
                int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0), nz = z + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (nx < 0 || nz < 0 || nx >= w || nz >= d || known[nz * w + nx]) continue;
                known[nz * w + nx] = true;
                g[nz * w + nx] = g[i];
                q.add(nz * w + nx);
            }
        }
        return new CityMap(new HeightGrid(w, d, g), ravines(g), wonders());
    }
}
