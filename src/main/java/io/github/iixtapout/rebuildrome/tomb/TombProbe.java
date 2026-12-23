package io.github.iixtapout.rebuildrome.tomb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** What tests may see of the tombs. */
public final class TombProbe {
    private TombProbe() {}

    public static void trapsForEverybody(boolean on) { TombService.ALWAYS = on; }

    public static Mob guardian(ServerLevel level, TombState.Tomb t) { return TombService.guardian(level, t); }

    public static int guards(ServerLevel level, TombState.Tomb t) { return TombService.guards(level, t); }

    public static boolean gas(ServerLevel level, BlockPos chest) { return TombService.gas(level, chest); }

    public static void remove(ServerLevel level, TombState.Tomb t) { TombState.get(level).remove(t); }

    /**
     * Steps an ordinary player needs from the ground outside to every place inside the box (walking, jumping one up,
     * dropping four, ladders). Weak floors carry him, as they do when he sneaks.
     */
    public static Map<BlockPos, Integer> walk(ServerLevel level, TombState.Tomb t) {
        Map<BlockPos, Integer> steps = new HashMap<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        for (int x = t.min.getX() - 1; x <= t.max.getX() + 1; x++)
            for (int z = t.min.getZ() - 1; z <= t.max.getZ() + 1; z++) {
                if (x >= t.min.getX() && x <= t.max.getX() && z >= t.min.getZ() && z <= t.max.getZ()) continue;
                for (int y = t.center.getY() + 4; y > t.center.getY() - 6; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (stand(level, p)) { steps.put(p, 0); open.add(p); break; }
                }
            }
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            int n = steps.get(p) + 1;
            for (Direction d : Direction.Plane.HORIZONTAL)
                for (int dy = 1; dy >= -4; dy--) {
                    BlockPos q = p.relative(d).above(dy);
                    if (dy == 1 && !free(level, p.above(2))) continue;
                    if (dy < 0 && !free(level, p.relative(d).above(dy + 2))) break;
                    if (stand(level, q) || climb(level, q)) { add(steps, open, q, n, t); break; }
                }
            if (climb(level, p) || climb(level, p.above())) add(steps, open, p.above(), n, t);
            if (climb(level, p.below())) add(steps, open, p.below(), n, t);
        }
        return steps;
    }

    private static void add(Map<BlockPos, Integer> steps, ArrayDeque<BlockPos> open, BlockPos q, int n, TombState.Tomb t) {
        if (!t.contains(q, 2) || steps.containsKey(q)) return;
        steps.put(q.immutable(), n);
        open.add(q.immutable());
    }

    private static boolean climb(ServerLevel level, BlockPos p) { return level.getBlockState(p).getBlock() instanceof LadderBlock; }

    private static boolean free(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getCollisionShape(level, p).isEmpty() || climb(level, p);
    }

    private static boolean stand(ServerLevel level, BlockPos p) {
        BlockState at = level.getBlockState(p);
        var shape = at.getCollisionShape(level, p);
        boolean low = shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.5;                 // slabs and carpets
        return (low || climb(level, p)) && free(level, p.above()) && (!shape.isEmpty() || !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty());
    }
}
