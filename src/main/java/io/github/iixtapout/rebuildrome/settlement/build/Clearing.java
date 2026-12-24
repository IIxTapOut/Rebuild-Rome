package io.github.iixtapout.rebuildrome.settlement.build;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.TreeFeller;
import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.plan.SettlementPlan;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * People who live in a forest cut a clearing for their village: whole trees go, a few stand on between the houses, here and there a
 * stump is left. Without it the roofs of a village in a dark forest cannot be seen, not even from its own square.
 */
final class Clearing implements PlacementQueue.Job {
    /** Trees whose trunk stands closer to a house or square than this fall; to a street; blocks between two that stay. */
    private static final int HOUSE = 6, STREET = 4;
    private static final int MILLIS = 10;

    private final BlockPos base;
    private final int cx, cz, w, d, reach, spacing, minY, x0, z0, size;
    private final double phase;
    /** Cells near a house or street, by the grid of the plan; {@code standing} = houses that are there already: their garden trees stay. */
    private final boolean[] near;
    private final List<Rect> standing;
    private final LongOpenHashSet seen = new LongOpenHashSet();
    private final List<int[]> kept = new ArrayList<>();
    private int column, felled;

    /** @param reach blocks from the centre to the edge of the forest, {@code spacing} between two trees that stay */
    Clearing(BlockPos base, SettlementPlan plan, List<SettlementPlan.Plot> built, List<Rect> standing, int reach, int spacing, int minY) {
        this.base = base;
        this.cx = plan.centerX();
        this.cz = plan.centerZ();
        this.w = plan.width();
        this.d = plan.depth();
        this.reach = reach;
        this.spacing = spacing;
        this.minY = minY;
        this.standing = standing;
        this.phase = (base.getX() * 31L + base.getZ() & 63) / 10.0;
        this.x0 = cx - reach - 8;
        this.z0 = cz - reach - 8;
        this.size = 2 * (reach + 8) + 1;
        near = new boolean[w * d];
        mark(plan.plaza(), HOUSE);
        for (var p : built) mark(p.footprint(), p.spec().role().equals("decor") ? 2 : HOUSE);
        for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) if (plan.isRoad(x, z)) mark(new Rect(x, z, x, z), STREET);
    }

    /** How far a village cuts the forest back: a little beyond its last house, or beyond its wall. */
    static int reach(SettlementPlan plan, List<SettlementPlan.Plot> built, boolean walled) {
        if (walled) return io.github.iixtapout.rebuildrome.settlement.plan.MainStreets.GATE_RADIUS + 7;
        double far = 0;
        for (var p : built) {
            Rect r = p.footprint();
            for (int[] c : new int[][]{{r.minX(), r.minZ()}, {r.maxX(), r.minZ()}, {r.minX(), r.maxZ()}, {r.maxX(), r.maxZ()}})
                far = Math.max(far, Math.hypot(c[0] - plan.centerX(), c[1] - plan.centerZ()));
        }
        return (int) Math.max(34, Math.min(64, far + 10));
    }

    private void mark(Rect r, int by) {
        Rect m = r.expand(by);
        for (int z = Math.max(0, m.minZ()); z <= Math.min(d - 1, m.maxZ()); z++) for (int x = Math.max(0, m.minX()); x <= Math.min(w - 1, m.maxX()); x++) near[z * w + x] = true;
    }

    /** The edge of the clearing is no circle. */
    private boolean inside(int x, int z) {
        double a = Math.atan2(z - cz, x - cx);
        return Math.hypot(x - cx, z - cz) <= reach + 4 * Math.sin(5 * a + phase) + 3 * Math.sin(3 * a - phase);
    }

    @Override
    public boolean step(ServerLevel level, int budget) {
        long end = System.nanoTime() + MILLIS * 1_000_000L;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (; column < size * size; column++) {
            if ((column & 15) == 0 && System.nanoTime() > end) return false;
            int x = x0 + column % size, z = z0 + column / size;
            if (!inside(x, z)) continue;
            int wx = base.getX() + x, wz = base.getZ() + z;
            if (!Chunks.readyAt(level, wx, wz) || inGarden(x, z)) continue;
            for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz); y > minY; y--) {
                BlockState s = level.getBlockState(p.set(wx, y, wz));
                if (TreeFeller.trunk(s)) {
                    if (!seen.contains(p.asLong())) tree(level, p.immutable());
                } else if (s.blocksMotion() && !s.is(BlockTags.LEAVES)) break;
            }
        }
        if (felled > 0) RebuildRome.LOGGER.debug("Clearing: {} trees felled, {} left", felled, kept.size());
        return true;
    }

    private boolean inGarden(int x, int z) {
        for (Rect r : standing) if (r.expand(1).contains(x, z)) return true;
        return false;
    }

    private void tree(ServerLevel level, BlockPos start) {
        boolean cap = TreeFeller.mushroom(level.getBlockState(start));
        LongOpenHashSet logs = TreeFeller.logs(level, start, l -> false);
        long foot = start.asLong();
        int minX = start.getX(), maxX = minX, minZ = start.getZ(), maxZ = minZ;
        for (LongIterator i = logs.iterator(); i.hasNext(); ) {
            long l = i.nextLong();
            seen.add(l);
            if (BlockPos.getY(l) < BlockPos.getY(foot)) foot = l;
            minX = Math.min(minX, BlockPos.getX(l)); maxX = Math.max(maxX, BlockPos.getX(l));
            minZ = Math.min(minZ, BlockPos.getZ(l)); maxZ = Math.max(maxZ, BlockPos.getZ(l));
        }
        int x = BlockPos.getX(foot) - base.getX(), z = BlockPos.getZ(foot) - base.getZ();
        if (inGarden(x, z)) return;
        boolean close = x >= 0 && z >= 0 && x < w && z < d && near[z * w + x];
        if (!close && !inside(x, z)) return;                                    // only a branch reaches in here
        boolean one = maxX - minX <= 11 && maxZ - minZ <= 11;                   // not a whole grove grown together
        if (!close && one && !cap && kept.stream().allMatch(k -> Math.hypot(k[0] - x, k[1] - z) >= spacing)) {
            kept.add(new int[]{x, z});
            return;
        }
        BlockPos at = BlockPos.of(foot);
        BlockState log = level.getBlockState(at);
        if (TreeFeller.fell(level, start, l -> false) == 0) return;             // somebody built it
        felled++;
        if (!close && !cap && (at.hashCode() & 7) == 0 && level.getBlockState(at.below()).is(BlockTags.DIRT) && (!log.hasProperty(RotatedPillarBlock.AXIS) || log.getValue(RotatedPillarBlock.AXIS).isVertical()))
            level.setBlock(at, log, Block.UPDATE_CLIENTS);
    }

    @Override public String describe() { return "clearing the forest"; }
}
