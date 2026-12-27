package io.github.iixtapout.rebuildrome.city;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.LongPredicate;

/**
 * Takes a tree away as a whole: the trunk with all its branches and exactly the leaves that grow on it. The crowns of
 * neighbouring trees stay as they are, so nothing is cut in half and nothing is left hanging in the air.
 */
public final class TreeFeller {
    private static final int LOGS = 900, SPREAD = 18, LEAF = 7;

    private TreeFeller() {}

    /** Part of a giant mushroom of the dark forest. */
    public static boolean mushroom(BlockState s) { return s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.MUSHROOM_STEM); }

    /** Something that is felled as a whole: the trunk of a tree or a giant mushroom. */
    public static boolean trunk(BlockState s) { return s.is(BlockTags.LOGS) || mushroom(s); }

    /** The trunk with its branches that {@code start} is a part of, or the whole giant mushroom. */
    public static LongOpenHashSet logs(ServerLevel level, BlockPos start, LongPredicate keep) {
        LongOpenHashSet trunk = new LongOpenHashSet();
        LongArrayFIFOQueue q = new LongArrayFIFOQueue();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        q.enqueue(start.asLong());
        trunk.add(start.asLong());
        boolean cap = mushroom(level.getBlockState(start));
        while (!q.isEmpty() && trunk.size() < LOGS) {
            long at = q.dequeueLong();
            int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
            for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy, nz = z + dz;
                if (Math.abs(nx - start.getX()) > SPREAD || Math.abs(nz - start.getZ()) > SPREAD) continue;
                long n = BlockPos.asLong(nx, ny, nz);
                if (trunk.contains(n) || keep.test(n) || !level.isLoaded(p.set(nx, ny, nz)) || !(cap ? mushroom(level.getBlockState(p)) : level.getBlockState(p).is(BlockTags.LOGS))) continue;
                trunk.add(n);
                q.enqueue(n);
            }
        }
        return trunk;
    }

    /** The trunk a wild leaf hangs on, null if there is none (left) within reach. */
    public static BlockPos trunkOf(ServerLevel level, BlockPos leaf) {
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue q = new LongArrayFIFOQueue();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        seen.add(leaf.asLong());
        q.enqueue(leaf.asLong());
        for (int ring = 0; ring < LEAF; ring++) for (int n = q.size(); n > 0; n--) {
            long at = q.dequeueLong();
            for (Direction d : Direction.values()) {
                long l = BlockPos.offset(at, d);
                if (!seen.add(l) || !level.isLoaded(p.set(l))) continue;
                BlockState s = level.getBlockState(p);
                if (s.is(BlockTags.LOGS)) return p.immutable();
                if (wild(s)) q.enqueue(l);
            }
        }
        return null;
    }

    /** A leaf nobody has put there. */
    public static boolean wild(BlockState s) { return s.is(BlockTags.LEAVES) && !(s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT)); }

    /** @param keep columns (packed position) whose logs belong to somebody's house; returns how many blocks were removed (none if it is no tree) */
    public static int fell(ServerLevel level, BlockPos start, LongPredicate keep) {
        boolean cap = mushroom(level.getBlockState(start));
        LongOpenHashSet trunk = logs(level, start, keep);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int x0 = start.getX(), y0 = start.getY(), z0 = start.getZ(), x1 = x0, y1 = y0, z1 = z0;
        for (long l : trunk) {
            int x = BlockPos.getX(l), y = BlockPos.getY(l), z = BlockPos.getZ(l);
            x0 = Math.min(x0, x); y0 = Math.min(y0, y); z0 = Math.min(z0, z);
            x1 = Math.max(x1, x); y1 = Math.max(y1, y); z1 = Math.max(z1, z);
        }
        if (cap) {
            for (long l : trunk) level.setBlock(p.set(l), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            return trunk.size();
        }
        if (built(level, trunk)) return 0;
        // leaves belong to the nearest trunk: ours and all others grow outwards at the same pace
        LongOpenHashSet mine = new LongOpenHashSet(), others = new LongOpenHashSet();
        LongArrayFIFOQueue a = new LongArrayFIFOQueue(), b = new LongArrayFIFOQueue();
        for (long l : trunk) a.enqueue(l);
        for (int y = y0 - LEAF; y <= y1 + LEAF; y++)
            for (int z = z0 - 2 * LEAF; z <= z1 + 2 * LEAF; z++)
                for (int x = x0 - 2 * LEAF; x <= x1 + 2 * LEAF; x++) {
                    long l = BlockPos.asLong(x, y, z);
                    if (!trunk.contains(l) && level.isLoaded(p.set(x, y, z)) && level.getBlockState(p).is(BlockTags.LOGS)) b.enqueue(l);
                }
        for (int ring = 0; ring < LEAF; ring++) {
            grow(level, b, others, mine);
            grow(level, a, mine, others);
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (long l : trunk) level.setBlock(p.set(l), air, Block.UPDATE_CLIENTS);
        for (long l : mine) level.setBlock(p.set(l), air, Block.UPDATE_CLIENTS);
        return trunk.size() + mine.size();
    }

    /** Log walls and timber houses are no trees: their trunks are stripped, or every other one touches something made by hand. */
    private static boolean built(ServerLevel level, LongOpenHashSet trunk) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int made = 0;
        for (long l : trunk) {
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p.set(l)).getBlock()).getPath();
            if (id.startsWith("stripped_")) return true;
            for (Direction d : Direction.values()) {
                BlockState s = level.getBlockState(p.set(BlockPos.offset(l, d)));
                if (s.blocksMotion() && !io.github.iixtapout.rebuildrome.road.RoadBuilder.natural(s)) { made++; break; }
            }
        }
        return made > 3 && made * 3 > trunk.size();
    }

    private static void grow(ServerLevel level, LongArrayFIFOQueue q, LongOpenHashSet own, LongOpenHashSet other) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = q.size(); n > 0; n--) {
            long at = q.dequeueLong();
            for (Direction d : Direction.values()) {
                long l = BlockPos.offset(at, d);
                if (own.contains(l) || other.contains(l) || !level.isLoaded(p.set(l))) continue;
                BlockState s = level.getBlockState(p);
                boolean leaf = wild(s);
                if (!leaf && !s.is(Blocks.VINE) && !s.is(Blocks.COCOA) && !s.is(Blocks.BEE_NEST) && !s.is(Blocks.SNOW)
                        && !(s.is(io.github.iixtapout.rebuildrome.road.RoadBuilder.NATURAL_GROWTH) && !s.isCollisionShapeFullBlock(level, p))) continue;
                own.add(l);
                if (leaf) q.enqueue(l);
            }
        }
    }
}
