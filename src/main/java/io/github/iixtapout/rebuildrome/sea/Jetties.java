package io.github.iixtapout.rebuildrome.sea;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** Landing stages of the boats: planks on piles before every village by the water that has a boat. Each is laid once, when somebody comes near. */
final class Jetties {
    private Jetties() {}

    private static final int NEAR = 150, SEA = 63;

    /** Wood of the piles, planks, slabs, fence. */
    private record Timber(Block log, Block planks, Block slab, Block fence) {}

    private static Timber timber(String people) {
        return switch (people) {
            case "egyptian", "carthaginian" -> new Timber(Blocks.STRIPPED_JUNGLE_LOG, Blocks.JUNGLE_PLANKS, Blocks.JUNGLE_SLAB, Blocks.JUNGLE_FENCE);
            case "greek", "roman" -> new Timber(Blocks.STRIPPED_OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_SLAB, Blocks.OAK_FENCE);
            default -> new Timber(Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE);
        };
    }

    static void watch(ServerLevel level) {
        ShipService.State s = ShipService.State.get(level);
        List<Seaways.Jetty> all = Seaways.jetties();
        for (int k = 0; k < all.size(); k++) {
            if (s.jetties.contains(k)) continue;
            Seaways.Jetty j = all.get(k);
            boolean near = false;
            for (ServerPlayer p : level.players()) near |= Math.hypot(p.getX() - j.x(), p.getZ() - j.z()) < NEAR;
            if (!near) continue;
            boolean loaded = true;
            for (int e = -1; e <= 1; e++) loaded &= level.isLoaded(BlockPos.containing(j.x() + j.dx() * 12 * e, SEA, j.z() + j.dz() * 12 * e));
            if (!loaded) continue;
            s.jetties.add(k);
            s.setDirty();
            build(level, j);
            return;                                                                       // one at a time
        }
    }

    /** Half a block above the water; on the land side it runs on until it meets the ground. */
    static void build(ServerLevel level, Seaways.Jetty j) {
        Timber w = timber(j.people());
        double rx = -j.dz(), rz = j.dx();
        List<BlockPos> laid = new ArrayList<>();
        int back = 0;
        while (back < 7 && ground(level, j.x() - j.dx() * back, j.z() - j.dz() * back) < SEA) back++;
        for (int x = (int) Math.floor(j.x()) - j.length() - 10; x <= j.x() + j.length() + 10; x++) for (int z = (int) Math.floor(j.z()) - j.length() - 10; z <= j.z() + j.length() + 10; z++) {
            double along = (x + 0.5 - j.x()) * j.dx() + (z + 0.5 - j.z()) * j.dz(), side = (x + 0.5 - j.x()) * rx + (z + 0.5 - j.z()) * rz;
            if (Math.abs(side) > 1.25 || along < -back - 0.5 || along > j.length()) continue;
            int g = ground(level, x + 0.5, z + 0.5);
            if (g >= SEA) continue;
            BlockPos p = new BlockPos(x, SEA, z);
            for (int y = 0; y < 4; y++) if (!level.getBlockState(p.above(y)).isAir() && !level.getBlockState(p.above(y)).blocksMotion()) set(level, p.above(y), Blocks.AIR.defaultBlockState());
            if (!level.getBlockState(p).isAir()) continue;
            set(level, p, w.slab.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM));
            laid.add(p);
        }
        for (int k = 1; k <= j.length(); k += k + 4 > j.length() && k < j.length() ? Math.max(1, j.length() - k) : 4) for (int e = -1; e <= 1; e += 2) {        // piles in pairs
            BlockPos p = BlockPos.containing(j.x() + j.dx() * (k - 0.6) + rx * e * 1.05, SEA, j.z() + j.dz() * (k - 0.6) + rz * e * 1.05);
            for (BlockPos q = p; q.getY() > SEA - 14; q = q.below()) {
                BlockState s = level.getBlockState(q);
                if (q.getY() < SEA && s.blocksMotion()) break;
                set(level, q, w.log.defaultBlockState());
            }
            if (k + 4 > j.length()) {                                                     // posts at its head, one with a light
                set(level, p.above(), w.fence.defaultBlockState());
                if (e > 0) set(level, p.above(2), Blocks.LANTERN.defaultBlockState());
            }
        }
        for (BlockPos p : laid) if (level.getBlockState(p).is(w.slab)) level.getBlockState(p).updateNeighbourShapes(level, p, Block.UPDATE_CLIENTS);
        // on the bank: what a fisherman leaves lying about
        int at = 0;
        for (double[] q : new double[][]{{-back - 1.5, 2.6}, {-back - 2.6, 2.2}, {-back - 2.0, -2.6}, {-back - 3.2, 3.2}}) {
            double x = j.x() + j.dx() * q[0] + rx * q[1], z = j.z() + j.dz() * q[0] + rz * q[1];
            int g = ground(level, x, z);
            BlockPos p = BlockPos.containing(x, g + 1, z);
            if (g < SEA || g > SEA + 4 || !level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()) { at++; continue; }
            set(level, p, switch (at++) {
                case 0 -> Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
                case 1 -> Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
                case 2 -> Blocks.COMPOSTER.defaultBlockState();
                default -> Blocks.HAY_BLOCK.defaultBlockState();
            });
        }
    }

    private static void set(ServerLevel level, BlockPos p, BlockState s) { level.setBlock(p, s, Block.UPDATE_CLIENTS); }

    /** Topmost solid block that is not a tree. */
    private static int ground(ServerLevel level, double x, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos((int) Math.floor(x), 0, (int) Math.floor(z));
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ()) - 1;
        while (y > 30 && (level.getBlockState(p.setY(y)).is(net.minecraft.tags.BlockTags.LOGS) || level.getBlockState(p).is(net.minecraft.tags.BlockTags.LEAVES) || !level.getBlockState(p).blocksMotion())) y--;
        return y;
    }
}
