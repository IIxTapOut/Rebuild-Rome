package io.github.iixtapout.rebuildrome.settlement.build;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainApplier;
import io.github.iixtapout.rebuildrome.terrain.TerrainPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Spreads world edits (terrain + buildings) over server ticks so large constructions never freeze the game.
 * Budget per tick: {@code build.blocksPerTick} (config), shared round-robin between up to {@link #MAX_ACTIVE}
 * jobs so a large settlement never blocks small jobs (e.g. the terrain pass after a player's building).
 */
public final class PlacementQueue {

    /** A unit of world work that can be executed in slices. */
    public interface Job {
        /** Do up to {@code budget} block operations; return true when finished. */
        boolean step(ServerLevel level, int budget);
        String describe();
    }

    /** Returned to callers to observe completion. */
    public static final class Ticket {
        private volatile boolean done, dropped;
        public boolean isDone() { return done; }
        /** Leaves the work as it is, as if the world had been left (tests). */
        public void drop() { dropped = true; }
    }

    private record Entry(ServerLevel level, Job job, Ticket ticket) {}

    private static final Deque<Entry> QUEUE = new ArrayDeque<>();
    /** Small jobs the player is waiting for (terrain pass after own buildings): run every tick before the rest. */
    private static final Deque<Entry> URGENT = new ArrayDeque<>();
    static final int MAX_ACTIVE = 4;

    private PlacementQueue() {}

    public static Ticket submit(ServerLevel level, Job job) {
        Ticket t = new Ticket();
        QUEUE.addLast(new Entry(level, job, t));
        return t;
    }

    /** Like {@link #submit} but ahead of all normal jobs (for small jobs the player waits for). */
    public static Ticket submitUrgent(ServerLevel level, Job job) {
        Ticket t = new Ticket();
        URGENT.addLast(new Entry(level, job, t));
        return t;
    }

    public static int pending() { return QUEUE.size() + URGENT.size(); }

    public static void onServerTick(ServerTickEvent.Post event) {
        int budget = RRConfig.BLOCKS_PER_TICK.get();
        // urgent jobs first, one at a time with up to half the budget
        if (!URGENT.isEmpty()) {
            Entry e = URGENT.peekFirst();
            if (run(e, Math.max(64, budget / 2))) URGENT.removeFirst();
            budget -= budget / 2;
        }
        if (QUEUE.isEmpty()) return;
        // real round-robin: the first MAX_ACTIVE jobs work this tick, unfinished ones move to the back
        int active = Math.min(MAX_ACTIVE, QUEUE.size());
        int slice = Math.max(64, budget / active);
        java.util.List<Entry> again = new java.util.ArrayList<>(active);
        for (int n = 0; n < active; n++) {
            Entry e = QUEUE.pollFirst();
            if (!run(e, slice)) again.add(e);
        }
        QUEUE.addAll(again);
    }

    private static boolean run(Entry e, int slice) {
        boolean finished;
        long t = System.nanoTime();
        String what = RebuildRome.LOGGER.isDebugEnabled() ? e.job().describe() : "";
        try {
            finished = e.ticket().dropped || e.job().step(e.level(), slice);
        } catch (RuntimeException ex) {
            RebuildRome.LOGGER.error("Placement job failed: {}", e.job().describe(), ex);
            finished = true;
        }
        long ms = (System.nanoTime() - t) / 1_000_000;
        if (ms > 120) RebuildRome.LOGGER.debug("Building took {} ms in one tick: {}", ms, what);
        if (finished) e.ticket().done = true;
        return finished;
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        QUEUE.clear();
        URGENT.clear();
    }

    // ---------------------------------------------------------------- standard jobs

    /**
     * Sends the light of the area to everybody who sees it, as soon as the server itself has worked it out (two seconds
     * from now or later). Clients work out the light of changed blocks themselves and leave ground that was cut below the old surface pitch
     * black; and who arrives while the server is still at it gets half-finished light and never hears of the rest.
     */
    public static Job light(BlockPos center, int radius) {
        return new Job() {
            private final int x0 = (center.getX() - radius) >> 4, z0 = (center.getZ() - radius) >> 4;
            private final int w = ((center.getX() + radius) >> 4) - x0 + 1, d = ((center.getZ() + radius) >> 4) - z0 + 1;
            private long due = -1;
            private java.util.concurrent.CompletableFuture<?> worked;
            private int next;

            @Override
            public boolean step(ServerLevel level, int budget) {
                long now = level.getGameTime();
                if (due < 0) due = now + 40;
                if (now < due) return false;
                if (worked == null) {
                    var all = new java.util.concurrent.CompletableFuture<?>[w * d];
                    for (int i = 0; i < all.length; i++) all[i] = level.getChunkSource().getLightEngine().waitForPendingTasks(x0 + i % w, z0 + i / w);
                    worked = java.util.concurrent.CompletableFuture.allOf(all);
                }
                if (!worked.isDone() && now < due + 1200) return false;
                for (int k = 0; k < 24 && next < w * d; k++, next++) {
                    if (next == 0) LightCare.built(level, x0, z0, x0 + w - 1, z0 + d - 1);
                    LightCare.send(level, new net.minecraft.world.level.ChunkPos(x0 + next % w, z0 + next / w), level.players());
                }
                return next >= w * d;
            }

            @Override
            public String describe() { return "light " + center.toShortString(); }
        };
    }

    /** What has been built in a land of snow is snowed over like everything around it, by the rules of the weather: nothing green cut out of the white. */
    public static Job snow(BlockPos center, int radius) {
        return new Job() {
            private int column;

            @Override
            public boolean step(ServerLevel level, int budget) {
                int size = 2 * radius + 1;
                long end = System.nanoTime() + 6_000_000L;
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                BlockState snow = net.minecraft.world.level.block.Blocks.SNOW.defaultBlockState();
                for (int n = 0; column < size * size; column++, n++) {
                    if ((n & 63) == 63 && System.nanoTime() > end) return false;
                    int x = center.getX() - radius + column % size, z = center.getZ() - radius + column / size;
                    if (!level.isLoaded(p.set(x, center.getY(), z))) continue;
                    p.setY(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z));
                    BlockState there = level.getBlockState(p);
                    if ((there.isAir() || there.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS)) && level.getBiome(p).value().coldEnoughToSnow(p)
                            && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p) < 10 && snow.canSurvive(level, p)) level.setBlock(p, snow, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                }
                return true;
            }

            @Override
            public String describe() { return "snow " + center.toShortString(); }
        };
    }

    /** Applies a terrain plan column by column (one column ≈ 8 budget units). */
    public static Job terrain(BlockPos origin, TerrainPlan plan, BlockState foundation) {
        return terrain(origin, plan, foundation, (x, z) -> true);
    }

    /** @param allowed world-column filter (world x, world z); protected columns (finished buildings) are skipped */
    public static Job terrain(BlockPos origin, TerrainPlan plan, BlockState foundation,
                              java.util.function.BiPredicate<Integer, Integer> allowed) {
        return new Job() {
            private int next;
            @Override public boolean step(ServerLevel level, int budget) {
                HeightGrid g = plan.original();
                int total = g.width() * g.depth();
                int columns = Math.max(1, budget / 8);
                for (int n = 0; n < columns && next < total; n++, next++) {
                    int x = next % g.width(), z = next / g.width();
                    if (allowed.test(origin.getX() + x, origin.getZ() + z)) {
                        TerrainApplier.applyColumn(level, origin, plan, foundation, x, z);
                    }
                }
                return next >= total;
            }
            @Override public String describe() { return "terrain@" + origin; }
        };
    }

    /** Places a prepared blueprint layer by layer. */
    public static Job blueprint(BlueprintPlacer.Placement placement) {
        return new Job() {
            @Override public boolean step(ServerLevel level, int budget) { return placement.step(level, budget); }
            @Override public String describe() { return "blueprint"; }
        };
    }

    /** Creates the real job only when it starts, so it sees the world as left by previous jobs. */
    public static Job lazy(String name, java.util.function.Supplier<Job> factory) {
        return new Job() {
            private Job inner;
            @Override public boolean step(ServerLevel level, int budget) {
                if (inner == null) inner = factory.get();
                return inner.step(level, budget);
            }
            @Override public String describe() { return inner == null ? name + " (begin)" : name + ": " + inner.describe(); }
        };
    }

    /** A small one-shot action. */
    /** Clears a box to air (no drops), e.g. before rebuilding a building at a higher level. Inclusive corners. */
    public static Job clearBox(BlockPos min, BlockPos max) {
        return new Job() {
            final int sx = max.getX() - min.getX() + 1, sz = max.getZ() - min.getZ() + 1, sy = max.getY() - min.getY() + 1;
            final long total = (long) sx * sy * sz;
            long cursor = 0;
            final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

            @Override
            public boolean step(ServerLevel level, int budget) {
                for (int n = 0; n < budget && cursor < total; n++, cursor++) {
                    long i = cursor;
                    int x = (int) (i % sx);
                    i /= sx;
                    int z = (int) (i % sz);
                    int y = (int) (i / sz);
                    // top down, so nothing above loses its support while we work
                    p.set(min.getX() + x, max.getY() - y, min.getZ() + z);
                    if (!level.getBlockState(p).isAir())
                        level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                }
                return cursor >= total;
            }

            @Override
            public String describe() {
                return "clear " + min + " .. " + max;
            }
        };
    }

    public static Job once(String name, java.util.function.Consumer<ServerLevel> action) {
        return new Job() {
            @Override public boolean step(ServerLevel level, int budget) { action.accept(level); return true; }
            @Override public String describe() { return name; }
        };
    }

    public static Job noop() {
        return once("noop", l -> {});
    }

    /** Runs jobs one after another (e.g. earthworks first, then the building). */
    public static Job sequence(List<Job> jobs) {
        return new Job() {
            private int index;
            @Override public boolean step(ServerLevel level, int budget) {
                if (index < jobs.size() && jobs.get(index).step(level, budget)) index++;
                return index >= jobs.size();
            }
            @Override public String describe() { return index < jobs.size() ? jobs.get(index).describe() : "sequence(" + jobs.size() + ")"; }
        };
    }
}
