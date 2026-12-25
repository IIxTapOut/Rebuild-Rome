package io.github.iixtapout.rebuildrome.life;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A way into a building: from the street up to the door and one step behind it, where a townsman can vanish without anybody
 * seeing it. A gate has no way in, people simply walk on.
 *
 * @param access column of the map in front of it
 * @param way    world points {x, y, z} from there to the inside
 * @param door   lower half of the door, null for an open entrance
 */
public record Door(Place.Use use, int access, List<double[]> way, BlockPos door, String id) {
    private static final int FAR = 18;

    boolean gate() { return use == null; }

    static Door gate(WalkMap map, int column) { return new Door(null, column, List.of(), null, ""); }

    /** Looks for the door as somebody who comes from the street would; null if the house cannot be entered. */
    static Door find(ServerLevel level, Place p, WalkMap map, Place.Building b) {
        int[] out = new int[]{b.x() + WalkMap.DX[b.side()], b.z() + WalkMap.DZ[b.side()]};
        int access = -1;
        for (int k = 0; k < 4 && access < 0; k++) {
            int mx = out[0] - p.x0() + WalkMap.DX[b.side()] * k, mz = out[1] - p.z0() + WalkMap.DZ[b.side()] * k;
            if (map.open(mx, mz)) access = mz * map.w + mx;
        }
        if (access < 0) return null;
        Map<Cell, Cell> from = new HashMap<>();
        Map<Cell, Double> feet = new HashMap<>();
        ArrayDeque<Cell> q = new ArrayDeque<>();
        Cell start = new Cell(p.x0() + access % map.w, p.z0() + access / map.w);
        from.put(start, null);
        feet.put(start, (double) map.feet[access]);
        q.add(start);
        Cell covered = null;
        while (!q.isEmpty()) {
            Cell c = q.poll();
            double y = feet.get(c);
            List<double[]> way = way(from, feet, c);
            if (way.size() > FAR) continue;
            for (int k = 0; k < 4; k++) {
                Cell n = new Cell(c.x + WalkMap.DX[k], c.z + WalkMap.DZ[k]);
                if (from.containsKey(n)) continue;
                boolean mine = n.x >= b.minX() && n.x <= b.maxX() && n.z >= b.minZ() && n.z <= b.maxZ();
                if (!mine && way.size() > 5) continue;
                for (int dy = 0; dy >= -1; dy--) {
                    BlockPos at = BlockPos.containing(n.x, Math.ceil(y - 0.01) + dy, n.z);
                    BlockState s = level.getBlockState(at);
                    if (!mine || !(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
                    Direction f = s.getValue(DoorBlock.FACING);
                    if ((f.getAxis() == Direction.Axis.X) != (k % 2 == 1)) continue;                   // one goes through it, not along it
                    way.add(new double[]{n.x + 0.5, at.getY(), n.z + 0.5});
                    way.add(new double[]{n.x + 0.5 + WalkMap.DX[k], at.getY(), n.z + 0.5 + WalkMap.DZ[k]});
                    return new Door(b.use(), access, way, at, b.id());
                }
                double g = io.github.iixtapout.rebuildrome.military.tactics.FormationService.ground(level, n.x + 0.5, n.z + 0.5, y);
                if (Double.isNaN(g) || Math.abs(g - y) > 1.05 || !level.getBlockState(BlockPos.containing(n.x, g + 0.1, n.z)).getFluidState().isEmpty()) continue;
                from.put(n, c);
                feet.put(n, g);
                q.add(n);
                if (covered == null && mine && way.size() >= 5 && roof(level, n.x, g, n.z)) covered = n;
            }
        }
        return covered == null ? null : new Door(b.use(), access, way(from, feet, covered), null, b.id());
    }

    private record Cell(int x, int z) {}

    private static List<double[]> way(Map<Cell, Cell> from, Map<Cell, Double> feet, Cell to) {
        ArrayDeque<double[]> l = new ArrayDeque<>();
        for (Cell c = to; c != null; c = from.get(c)) l.addFirst(new double[]{c.x + 0.5, feet.get(c), c.z + 0.5});
        return new ArrayList<>(l);
    }

    private static boolean roof(ServerLevel level, int x, double y, int z) {
        for (int k = 2; k < 8; k++) if (level.getBlockState(BlockPos.containing(x, y + k, z)).blocksMotion()) return true;
        return false;
    }

    void swing(ServerLevel level, boolean open) {
        if (door == null || !(level.getBlockState(door).getBlock() instanceof DoorBlock d)) return;
        BlockState s = level.getBlockState(door);
        if (s.getValue(DoorBlock.OPEN) != open) d.setOpen(null, level, s, door, open);
    }
}
