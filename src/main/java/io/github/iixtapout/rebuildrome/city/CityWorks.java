package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.plan.CityMap;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.city.plan.Street;
import io.github.iixtapout.rebuildrome.road.RoadBuilder;
import io.github.iixtapout.rebuildrome.road.RoadStyle;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Brings one stage of the plan into the world, from the crossing outwards: trees, ground, paving with steps, terrace
 * walls, lanterns, and on request the city wall. Works on the ground as it is now, so it can be repeated at any time;
 * what somebody has built is never touched.
 */
public final class CityWorks implements PlacementQueue.Job {
    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    /** Slopes beside streets and houses higher than this become terrace walls, up to a height that is a cliff. */
    private static final int STEP = 2, CLIFF = 16;

    private enum Phase { SURVEY, PLAN, GROUND, LEAVES, PAVE, TERRACES, LANTERNS, SQUARES, GARDENS, WALL, DONE }

    private final CityState.City city;
    private final CityStyle style;
    private final CityPlan plan;
    final LandSurvey survey;
    private final java.util.Set<Block> own;
    private final int x0, z0, tier;
    private final boolean wall;
    private final java.util.function.Consumer<ServerLevel> done;

    private Phase phase = Phase.SURVEY;
    private CityMap now;
    private byte[] use;
    private CompletableFuture<int[]> grading;
    private int[] ground;
    private int[] order;
    private int next;
    private PlacementQueue.Job wallJob;
    private Gardens gardens;
    private List<Integer> squares = List.of();
    private PlacementQueue.Job square;

    /**
     * @param sites buildings of the colony (two corners each)
     * @param wall  build the wall and the lane behind it as well
     * @param done  runs when everything stands; may be null
     */
    public CityWorks(ServerLevel level, CityState.City city, List<BlockPos[]> sites, int tier, boolean wall, java.util.function.Consumer<ServerLevel> done) {
        this.city = city;
        this.style = CityStyle.of(city.people);
        this.own = style.blocks();
        this.plan = city.plan;
        this.x0 = city.x0;
        this.z0 = city.z0;
        this.tier = tier;
        this.wall = wall;
        this.done = done;
        this.survey = new LandSurvey(level, x0, z0, plan.w, plan.d, sites).knowing(city);
    }

    @Override public String describe() { return "city works, tier " + tier + (wall ? " with wall" : ""); }

    /** Is there a player close enough to see the city grow? */
    boolean watched() {
        double r = Math.max(plan.w, plan.d) / 2.0 + 160;
        return survey.level.players().stream().anyMatch(p -> Math.abs(p.getX() - x0 - plan.w / 2.0) < r && Math.abs(p.getZ() - z0 - plan.d / 2.0) < r);
    }

    boolean foreign() { return city.foreign(); }

    /** 0–1, for the progress bar. */
    public double progress() {
        return switch (phase) {
            case SURVEY -> 0.1 * survey.progress();
            case PLAN -> 0.1;
            case GROUND -> 0.1 + 0.5 * next / Math.max(1, order.length);
            case LEAVES -> 0.6;
            case PAVE -> 0.6 + 0.15 * next / Math.max(1, order.length);
            case TERRACES, LANTERNS, SQUARES, GARDENS -> 0.75;
            case WALL -> 0.8;
            case DONE -> 1;
        };
    }

    @Override
    public boolean step(ServerLevel level, int budget) {
        if (phase != Phase.PLAN && !survey.loaded()) return false;   // waits until somebody is there again
        switch (phase) {
            case SURVEY -> {
                if (survey.step(budget * 2)) {
                    now = plan.land(survey.map());
                    use = new byte[plan.w * plan.d];
                    grading = CompletableFuture.supplyAsync(() -> plan.ground(now, tier, wall, use));
                    phase = Phase.PLAN;
                }
            }
            case PLAN -> {
                if (!grading.isDone()) return false;
                ground = grading.join();
                if (style.rich()) cover();
                order = order();
                // noted before the first block is set: a restart in the middle finds its own works again
                if (city.laid == null) { city.laid = new short[plan.w * plan.d]; Arrays.fill(city.laid, CityState.City.NONE); }
                for (int i : order) city.laid[i] = (short) (use[i] == CityPlan.WALL ? Math.min(ground[i], now.g(i % plan.w, i / plan.w)) : ground[i]);
                CityState.get(level).setDirty();
                next = 0;
                phase = Phase.GROUND;
            }
            case GROUND -> {
                for (int n = Math.max(1, budget / 10); n > 0 && next < order.length; n--, next++) shape(level, order[next]);
                if (next >= order.length) { next = 0; phase = Phase.LEAVES; }
            }
            case LEAVES -> {
                int s = LooseLeaves.SIDE, cols = (plan.w + 2 * FRINGE + s - 1) / s, rows = (plan.d + 2 * FRINGE + s - 1) / s;
                if (next < cols * rows) {
                    LooseLeaves.sweep(level, x0 - FRINGE + next % cols * s, z0 - FRINGE + next / cols * s, this::swept);
                    next++;
                    return false;
                }
                next = 0;
                phase = Phase.PAVE;
            }
            case PAVE -> {
                for (int n = Math.max(1, budget / 4); n > 0 && next < order.length; n--, next++) pave(level, order[next]);
                if (next >= order.length) { next = 0; phase = Phase.TERRACES; }
            }
            case TERRACES -> {
                for (int n = Math.max(1, budget / 4); n > 0 && next < order.length; n--, next++) terrace(level, order[next]);
                if (next >= order.length) { next = 0; phase = Phase.LANTERNS; }
            }
            case LANTERNS -> {
                lanterns(level);
                next = 0;
                squares = CityService.squares(city, tier);
                phase = Phase.SQUARES;
            }
            case SQUARES -> {
                if (square != null) {
                    if (!square.step(level, budget)) return false;
                    square = null;
                    city.lots.put(squares.get(next++), CityState.Lot.BUILT);
                    CityState.get(level).setDirty();
                }
                if (next < squares.size()) { square = square(level, squares.get(next)); return false; }
                next = 0;
                phase = Phase.GARDENS;
            }
            case GARDENS -> {
                if (gardens == null) gardens = new Gardens(level, city, now, ground, use);
                for (int n = 0; n < 2 && next < plan.insulae.size(); n++, next++) {
                    var block = plan.insulae.get(next);
                    if (block.tier() <= tier && block.tier() > city.greened) gardens.plant(block.rect());
                }
                if (next < plan.insulae.size()) return false;
                city.greened = Math.max(city.greened, tier);
                boolean build = wall && !city.walled;
                phase = build ? Phase.WALL : Phase.DONE;
                if (build) wallJob = PlacementQueue.sequence(new WallBuilder(plan, x0, z0, now, style).jobs(level));
            }
            case WALL -> { if (wallJob.step(level, budget)) phase = Phase.DONE; }
            case DONE -> {
                PlacementQueue.submit(level, PlacementQueue.light(new BlockPos(x0 + plan.cx, 64, z0 + plan.cz), Math.max(plan.w, plan.d) / 2));
                if (done != null) done.accept(level);
                RebuildRome.LOGGER.info("City works finished: tier {}{}", tier, wall ? " with wall" : "");
                return true;
            }
        }
        return false;
    }

    /** A fountain or garden of the plan; where somebody has built in the meantime nothing happens. */
    private PlacementQueue.Job square(ServerLevel level, int i) {
        Lot l = plan.lots.get(i);
        for (int z = l.rect().minZ(); z <= l.rect().maxZ(); z++)
            for (int x = l.rect().minX(); x <= l.rect().maxX(); x++) if (now.fixed[z * plan.w + x]) return PlacementQueue.noop();
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().join().get(l.wish().id());
        var bp = io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load(b.pack().path() + "/" + b.entry().path() + ".blueprint");
        return bp.isEmpty() ? PlacementQueue.noop() : PlacementQueue.blueprint(CityService.placement(level, city, i, b, bp.get()));
    }

    /** Untouched ground whose neighbour has been cut away: it needs a retaining wall. */
    private boolean aboveCut(int i) {
        int x = i % plan.w, z = i / plan.w;
        for (int k = 0; k < 4; k++) {
            int nx = x + DX[k], nz = z + DZ[k], j = nz * plan.w + nx;
            if (nx >= 0 && nz >= 0 && nx < plan.w && nz < plan.d && use[j] != CityPlan.NATURAL && use[j] != CityPlan.WALL && ground[i] - ground[j] >= STEP) return true;
        }
        return false;
    }

    /** Columns with something to do, nearest to the crossing first. */
    private int[] order() {
        int w = plan.w, n = 0;
        long[] key = new long[w * plan.d];
        boolean[] ruin = ruins();
        for (int i = 0; i < w * plan.d; i++) {
            if (now.fixed[i] || untouched(i) && !ruin[i] && !cleared(i)) continue;
            int dx = i % w - plan.cx, dz = i / w - plan.cz;
            key[n++] = ((long) (dx * dx + dz * dz) << 32) | i;
        }
        key = Arrays.copyOf(key, n);
        Arrays.sort(key);
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = (int) key[i];
        return out;
    }

    /** Land around the city whose tree tops are looked over as well. */
    private static final int FRINGE = 8;

    /** A quarter that is laid out now for the first time: its wild trees go, gardens take their place. */
    private boolean cleared(int i) { return plan.inside[i] && plan.stage(i) <= tier && plan.stage(i) > city.greened && !now.fixed[i]; }

    /** Ground of a world column in or beside a cleared quarter, a street or a building site, {@link Integer#MIN_VALUE} elsewhere. */
    private int swept(int x, int z) {
        int gx = x - x0, gz = z - z0, w = plan.w;
        for (int dz = -FRINGE; dz <= FRINGE; dz += FRINGE) for (int dx = -FRINGE; dx <= FRINGE; dx += FRINGE) {
            int a = gx + dx, b = gz + dz;
            if (a < 0 || b < 0 || a >= w || b >= plan.d || !cleared(b * w + a) && use[b * w + a] == CityPlan.NATURAL) continue;
            int c = Math.clamp(gx, 0, w - 1), e = Math.clamp(gz, 0, plan.d - 1);
            return Math.min(ground[e * w + c], now.g(c, e));
        }
        return Integer.MIN_VALUE;
    }

    /** Nothing to do for the ground itself. */
    private boolean untouched(int i) {
        return !rich(i) && use[i] == CityPlan.NATURAL && ground[i] == now.g(i % plan.w, i / plan.w) && !aboveCut(i) && !(survey.pit[i] && plan.inside[i]);
    }

    /** Columns of old ruins that go now: those in the quarters built by this tier, and what hangs together with a part that goes – no half a ruin is left. */
    private boolean[] ruins() {
        int w = plan.w;
        boolean[] out = new boolean[w * plan.d];
        java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
        for (int i = 0; i < out.length; i++)
            if (survey.ruin[i] != Ruins.NONE && plan.inside[i] && (plan.stage(i) <= tier || !untouched(i))) { out[i] = true; q.add(i); }
        while (!q.isEmpty()) {
            int i = q.poll();
            for (int k = 0; k < 4; k++) {
                int x = i % w + DX[k], z = i / w + DZ[k], j = z * w + x;
                if (!now.in(x, z) || out[j] || survey.ruin[j] == Ruins.NONE || !plan.inside[j]) continue;
                out[j] = true;
                q.add(j);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ ground

    private void shape(ServerLevel level, int i) {
        int w = plan.w, x = x0 + i % w, z = z0 + i / w, g = now.g(i % w, i / w), t = ground[i];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean given = use[i] == CityPlan.STREET || use[i] == CityPlan.SITE || use[i] == CityPlan.WALL;
        if (use[i] == CityPlan.WALL) t = Math.min(t, g);                 // the wall brings its own footing
        boolean rich = rich(i), wild = cleared(i);
        given |= rich;
        if (survey.own(i)) {
            tidy(level, i);
            if (t == g && use[i] != CityPlan.STREET && plan.stage(i) <= city.greened) return;             // laid out before: what grows there now is a garden
        }
        if (survey.ruin[i] != Ruins.NONE) { raze(level, i, t); g = t; }
        // trees and plants
        int top = Math.max(g, t) + (given || wild ? 26 : 4);
        for (int y = g + 1; y <= top; y++) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (s.isAir()) continue;
            if (!RoadBuilder.natural(s) && !s.is(Blocks.MOSSY_COBBLESTONE)) break;         // (the survey has told boulders from walls)
            if (TreeFeller.trunk(s)) { if (given || wild || t != g || TreeFeller.mushroom(s)) TreeFeller.fell(level, p.immutable(), this::keep); }
            else if (given && TreeFeller.wild(s)) {                      // a crown that reaches over from outside: the whole tree goes, not half of it
                BlockPos trunk = TreeFeller.trunkOf(level, p);
                if (trunk != null) TreeFeller.fell(level, trunk, this::keep);
                level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
            }
            else if (!s.getFluidState().isEmpty() && s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock && y > t) continue;
            else if (given || wild && s.is(BlockTags.LEAVES) || !s.is(BlockTags.LEAVES) && (t != g || y <= t || now.pond(i))) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        BlockState surface = surface(level, p.set(x, g, z));
        if (now.pond(i) || survey.pit[i]) {                             // a swamp, a puddle, a lava pool or a ravine: filled from its bed
            int bed = g;
            while (bed > g - (survey.pit[i] ? 60 : 12) && !level.getBlockState(p.set(x, bed, z)).blocksMotion()) bed--;
            for (int y = bed + 1; y <= t; y++) level.setBlock(p.set(x, y, z), y == t ? surface : t - y <= 3 ? subsoil(surface) : Blocks.STONE.defaultBlockState(), FLAGS);
            for (int y = g; y > t; y--) level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
            if (bed >= t) level.setBlock(p.set(x, t, z), surface, FLAGS);
        } else if (t > g) {
            BlockState sub = subsoil(surface);
            for (int y = g; y <= t; y++) level.setBlock(p.set(x, y, z), y == t ? surface : t - y <= 3 ? sub : Blocks.STONE.defaultBlockState(), FLAGS);
        } else if (t < g) {
            for (int y = g; y > t; y--) level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
            level.setBlock(p.set(x, t, z), surface, FLAGS);
            // no hole into a cave under the new surface
            for (int y = t - 1; y > t - 4; y--) {
                BlockState s = level.getBlockState(p.set(x, y, z));
                if (s.blocksMotion()) break;
                level.setBlock(p, y == t - 1 ? subsoil(surface) : Blocks.STONE.defaultBlockState(), FLAGS);
            }
        }
        if (rich) { level.setBlock(p.set(x, t, z), cover[i] == PAVED ? pavement(i) : style.soil().defaultBlockState(), FLAGS); return; }
        // bare rock between houses gets a cover of soil
        if (plan.inside[i] && use[i] != CityPlan.STREET && use[i] != CityPlan.WALL) {
            BlockState s = level.getBlockState(p.set(x, t, z));
            if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL)) level.setBlock(p, style.soil().defaultBlockState(), FLAGS);
        }
    }

    /** Ground of a rich city that is neither street nor house: narrow strips are paved, wider ones become lawns for the gardens. */
    private static final byte PAVED = 1, LAWN = 2;
    private byte[] cover;

    private boolean rich(int i) { return style.rich() && plan.inside[i] && use[i] != CityPlan.STREET && use[i] != CityPlan.SITE && use[i] != CityPlan.WALL && !now.fixed[i]; }

    private void cover() {
        int w = plan.w, d = plan.d;
        cover = new byte[w * d];
        boolean[] free = new boolean[w * d];
        for (int i = 0; i < free.length; i++) free[i] = rich(i);
        for (int z = 2; z < d - 2; z++) for (int x = 2; x < w - 2; x++) {       // middles of free squares of five blocks
            boolean open = true;
            for (int b = -2; b <= 2 && open; b++) for (int a = -2; a <= 2 && open; a++) open = free[(z + b) * w + x + a];
            if (!open) continue;
            for (int b = -1; b <= 1; b++) for (int a = -1; a <= 1; a++) cover[(z + b) * w + x + a] = LAWN;
        }
        for (int i = 0; i < free.length; i++) if (free[i] && cover[i] == 0) cover[i] = PAVED;
    }

    private BlockState pavement(int i) {
        int x = x0 + i % plan.w, z = z0 + i / plan.w;
        return (Math.floorMod(x, 4) == 0 || Math.floorMod(z, 4) == 0 ? style.border() : style.joint()).defaultBlockState();
    }

    /** A column of a broad street beside its roadway: kerb, a border, a field with lozenges of marble. */
    private BlockState promenade(CityPlan.Promenade r, int gx, int gz) {
        int off = Math.abs(r.off(gx, gz)) - r.road(), half = (r.alongX() ? r.rect().sizeZ() : r.rect().sizeX()) / 2 - r.road(), t = Math.floorMod(r.alongX() ? gx - plan.cx : gz - plan.cz, 14);
        if (off == 1 || off == half) return style.border().defaultBlockState();
        int a = Math.abs(off - (half + 1) / 2), b = Math.min(Math.abs(t - 7), 7);
        return a + b == 2 || a + b == 0 ? LOZENGE : a + b < 2 ? Blocks.POLISHED_GRANITE.defaultBlockState() : style.joint().defaultBlockState();
    }

    private static final BlockState LOZENGE = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "marble_bricks")).orElse(Blocks.SMOOTH_QUARTZ).defaultBlockState();

    /** An old ruin goes down to the new ground, and its cellar is filled. */
    private void raze(ServerLevel level, int i, int t) {
        int x = x0 + i % plan.w, z = z0 + i / plan.w;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = Math.max(survey.ruin[i], t + 1); y > t; y--) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (!s.isAir() && (!RoadBuilder.natural(s) || !s.getFluidState().isEmpty() || !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES))) Ruins.clear(level, p.immutable());
        }
        BlockState surface = around(level, i), sub = subsoil(surface);
        for (int y = t; y > t - 16; y--) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (y < t && s.blocksMotion() && RoadBuilder.natural(s)) break;
            if (level.getBlockEntity(p) != null) Ruins.clear(level, p.immutable());
            level.setBlock(p, y == t ? surface : t - y <= 3 ? sub : Blocks.STONE.defaultBlockState(), FLAGS);
        }
    }

    /** The cover of the land beside a ruin. */
    private BlockState around(ServerLevel level, int i) {
        int gx = i % plan.w, gz = i / plan.w;
        for (int r = 1; r <= 24; r++)
            for (int k = 0; k < 4; k++) {
                int nx = gx + DX[k] * r, nz = gz + DZ[k] * r, j = nz * plan.w + nx;
                if (!now.in(nx, nz) || survey.ruin[j] != Ruins.NONE || now.fixed[j]) continue;
                for (int y : new int[]{ground[j], now.g(nx, nz)}) {
                    BlockPos at = new BlockPos(x0 + nx, y, z0 + nz);
                    BlockState s = level.getBlockState(at);
                    if (s.blocksMotion() && RoadBuilder.natural(s) && !own.contains(s.getBlock())) return surface(level, at);
                }
            }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    /** A lantern where a new street runs now, a parapet above ground that has risen, masonry that holds nothing any more. */
    private void tidy(ServerLevel level, int i) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x0 + i % plan.w, 0, z0 + i / plan.w);
        int y = now.g(i % plan.w, i / plan.w);
        if (use[i] == CityPlan.STREET || use[i] == CityPlan.SITE)
            for (int k = 3; k > 0; k--) if (LandSurvey.fitting(level.getBlockState(p.setY(y + k)), k, style)) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        if (ground[i] == y && use[i] != CityPlan.STREET && style.masonry().contains(level.getBlockState(p.setY(y)).getBlock())) level.setBlock(p, surface(level, p), FLAGS);
    }

    /** Logs in a column somebody has built on are his. */
    private boolean keep(long pos) {
        int gx = BlockPos.getX(pos) - x0, gz = BlockPos.getZ(pos) - z0;
        return gx >= 0 && gz >= 0 && gx < plan.w && gz < plan.d && now.fixed[gz * plan.w + gx];
    }

    /** The natural cover of a column: grass, sand, snow … never bare earth or the paving of an old road. */
    private BlockState surface(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (own.contains(s.getBlock()))                                  // paved before: whatever grows around it
            for (int r = 2; r <= 8 && own.contains(s.getBlock()); r += 2)
                for (int k = 0; k < 4 && own.contains(s.getBlock()); k++) {
                    int gx = at.getX() - x0 + DX[k] * r, gz = at.getZ() - z0 + DZ[k] * r;
                    if (now.in(gx, gz)) s = level.getBlockState(new BlockPos(x0 + gx, now.g(gx, gz), z0 + gz));
                }
        if (s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM) || s.is(Blocks.SNOW_BLOCK) || s.is(BlockTags.TERRACOTTA)) return s;
        if (s.is(BlockTags.BASE_STONE_OVERWORLD)) return s;
        if (s.blocksMotion() && s.is(RoadBuilder.NATURAL_GROUND) && !s.is(BlockTags.DIRT)
                && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft")) return s;
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    private static BlockState subsoil(BlockState surface) {
        if (surface.is(Blocks.SAND)) return Blocks.SANDSTONE.defaultBlockState();
        if (surface.is(Blocks.RED_SAND)) return Blocks.RED_SANDSTONE.defaultBlockState();
        if (surface.is(BlockTags.BASE_STONE_OVERWORLD) || surface.is(BlockTags.TERRACOTTA)) return surface;
        return Blocks.DIRT.defaultBlockState();
    }

    // ------------------------------------------------------------------ paving

    private boolean street(int x, int z) { return x >= 0 && z >= 0 && x < plan.w && z < plan.d && use[z * plan.w + x] == CityPlan.STREET && (!now.fixed[z * plan.w + x] || survey.own(z * plan.w + x)); }

    private void pave(ServerLevel level, int i) {
        int w = plan.w, gx = i % w, gz = i / w;
        BlockPos at = new BlockPos(x0 + gx, ground[i], z0 + gz);
        if (use[i] == CityPlan.STREET) {
            level.setBlock(at, stone(i, gx, gz), FLAGS);
            return;
        }
        if (use[i] != CityPlan.SITE && level(i) == null) return;
        Lot forum = plan.forum();
        if (forum.rect().contains(gx, gz)) {
            if (now.fixed[i]) return;
            Rect r = forum.rect();
            int a = Math.min(gx - r.minX(), r.maxX() - gx), b = Math.min(gz - r.minZ(), r.maxZ() - gz);
            Block s = Math.min(a, b) <= 1 ? style.border() : (gx - r.minX()) % 6 == 0 || (gz - r.minZ()) % 6 == 0 ? style.joint()
                    : ((gx - r.minX()) / 6 + (gz - r.minZ()) / 6) % 2 == 0 ? style.field()[0] : style.field()[1];
            level.setBlock(at, s.defaultBlockState(), FLAGS);
            return;
        }
        // the threshold: from the entrance to the street
        for (Lot l : plan.lots) {
            if (l == forum || l.tier() > tier) continue;
            int along = l.side() % 2 == 0 ? gx - l.doorX() : gz - l.doorZ(), out = (gx - l.doorX()) * DX[l.side()] + (gz - l.doorZ()) * DZ[l.side()];
            if (Math.abs(along) <= 1 && out >= 1 && out <= 2) { level.setBlock(at, style.threshold().defaultBlockState(), FLAGS); return; }
        }
    }

    private Integer level(int i) { return plan.level[i] == CityPlan.FREE ? null : plan.level[i]; }

    /** Roman paving: dark basalt with a pale kerb; a step is a row of stairs across the street. */
    private BlockState stone(int i, int gx, int gz) {
        int y = ground[i];
        for (int k = 0; k < 4; k++) {
            int bx = gx + DX[k], bz = gz + DZ[k], fx = gx - DX[k], fz = gz - DZ[k];
            if (!street(bx, bz) || ground[bz * plan.w + bx] >= y) continue;
            if (street(fx, fz) && ground[fz * plan.w + fx] < y) continue;     // a crest: no room for a step
            Direction up = Direction.fromDelta(-DX[k], 0, -DZ[k]);
            return style.step().defaultBlockState().setValue(StairBlock.FACING, up);
        }
        Street.Kind kind = Street.Kind.values()[plan.streetKind[i]];
        boolean kerb = false;
        for (int k = 0; k < 4; k++) kerb |= !street(gx + DX[k], gz + DZ[k]);
        int r = Math.floorMod((x0 + gx) * 73856093 ^ (z0 + gz) * 19349663, 97);
        if (kind == Street.Kind.OUTSIDE && !main(gx, gz)) {
            Block[] track = style.road().shoulderBlocks();
            return track[r % track.length].defaultBlockState();
        }
        CityPlan.Promenade broad = plan.promenade(gx, gz);
        if (broad != null && Math.abs(broad.off(gx, gz)) > broad.road()) return promenade(broad, gx, gz);
        if (broad != null) kerb = Math.abs(broad.off(gx, gz)) == broad.road();
        Block[] of = kerb ? style.road().curbBlocks() : style.road().paveBlocks();
        return of[r % of.length].defaultBlockState();
    }

    /** On the axis of a main street (the stretch outside the gate included). */
    private boolean main(int gx, int gz) { return Math.min(Math.abs(gx - plan.cx), Math.abs(gz - plan.cz)) <= 3; }

    // ------------------------------------------------------------------ terraces and lanterns

    /** Where a step of two blocks and more is left beside streets and houses, masonry holds the ground. */
    private void terrace(ServerLevel level, int i) {
        int w = plan.w, gx = i % w, gz = i / w, top = ground[i], low = top;
        if (use[i] == CityPlan.WALL) return;
        for (int k = 0; k < 4; k++) {
            int nx = gx + DX[k], nz = gz + DZ[k];
            if (nx < 0 || nz < 0 || nx >= w || nz >= plan.d || now.fixed[nz * w + nx]) continue;
            low = Math.min(low, ground[nz * w + nx]);
        }
        if (top - low < STEP || top - low > CLIFF) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int x = x0 + gx, z = z0 + gz;
        for (int y = low + 1; y < top; y++)
            if (RoadBuilder.natural(level.getBlockState(p.set(x, y, z)))) level.setBlock(p, style.masonry(x, y, z), FLAGS);
        if (use[i] == CityPlan.GRADED || use[i] == CityPlan.NATURAL && RoadBuilder.natural(level.getBlockState(p.set(x, top, z)))) {
            level.setBlock(p.set(x, top, z), style.masonry(x, top, z), FLAGS);
        } else if (use[i] == CityPlan.STREET && top - low >= 3 && plan.streetKind[i] == Street.Kind.MAIN.ordinal()) {
            // a parapet where a main street runs above a terrace
            level.setBlock(p.set(x, top + 1, z), Block.updateFromNeighbourShapes(style.parapet().defaultBlockState(), level, p.immutable()), Block.UPDATE_ALL);
        }
    }

    /** Lanterns on the kerb of the main streets and beside the others, never in front of a door. */
    private void lanterns(ServerLevel level) {
        List<int[]> posts = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < plan.w * plan.d; i++)                       // those that stand already
            if (city.laid[i] != CityState.City.NONE && level.getBlockState(at.set(x0 + i % plan.w, city.laid[i] + 3, z0 + i / plan.w)).is(Blocks.LANTERN)) posts.add(new int[]{i % plan.w, i / plan.w});
        for (int i : order) {
            int gx = i % plan.w, gz = i / plan.w;
            boolean main = use[i] == CityPlan.STREET && plan.streetKind[i] == Street.Kind.MAIN.ordinal();
            boolean beside = false;
            if (main) {
                int off = Math.min(Math.abs(gx - plan.cx), Math.abs(gz - plan.cz));
                if (plan.promenade(gx, gz) != null) continue;             // it has its own lights
                if (off != 3 || Math.max(Math.abs(gx - plan.cx), Math.abs(gz - plan.cz)) < 6) continue;
            } else {
                if (use[i] == CityPlan.STREET || use[i] == CityPlan.WALL || use[i] == CityPlan.SITE) continue;
                for (int k = 0; k < 4; k++) beside |= street(gx + DX[k], gz + DZ[k]);
                if (!beside) continue;
                boolean broad = false;
                for (int k = 0; k < 4; k++) broad |= gx + DX[k] >= 0 && gz + DZ[k] >= 0 && gx + DX[k] < plan.w && gz + DZ[k] < plan.d && plan.promenade(gx + DX[k], gz + DZ[k]) != null;
                if (broad) continue;
            }
            boolean ok = true;
            for (int[] q : posts) if (Math.abs(q[0] - gx) + Math.abs(q[1] - gz) < (main ? 13 : 17)) { ok = false; break; }
            if (!ok) continue;
            for (Lot l : plan.lots) if (Math.abs(l.doorX() + DX[l.side()] * 2 - gx) <= 2 && Math.abs(l.doorZ() + DZ[l.side()] * 2 - gz) <= 2) { ok = false; break; }
            for (int k = 0; k < 4 && ok; k++) {                          // not on a step, not where a street branches off
                int nx = gx + DX[k], nz = gz + DZ[k];
                if (nx < 0 || nz < 0 || nx >= plan.w || nz >= plan.d) continue;
                if (Math.abs(ground[nz * plan.w + nx] - ground[i]) > 0 || use[nz * plan.w + nx] == CityPlan.WALL) ok = false;
            }
            for (var g : plan.wall.gates()) if (Math.abs(g.x() - gx) <= 14 && Math.abs(g.z() - gz) <= 14) ok = false;
            if (!ok) continue;
            BlockPos base = new BlockPos(x0 + gx, ground[i] + 1, z0 + gz);
            boolean free = true;
            for (int y = 0; y < 3; y++) free &= RoadBuilder.natural(level.getBlockState(base.above(y)));
            if (!free) continue;
            posts.add(new int[]{gx, gz});
            BlockState post = style.road().lanternPost().defaultBlockState();
            level.setBlock(base, post, FLAGS);
            level.setBlock(base.above(), post, FLAGS);
            level.setBlock(base.above(2), Blocks.LANTERN.defaultBlockState(), FLAGS);
        }
    }
}
