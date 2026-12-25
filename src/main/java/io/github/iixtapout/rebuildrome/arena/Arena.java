package io.github.iixtapout.rebuildrome.arena;

import io.github.iixtapout.rebuildrome.monument.MonumentState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The sand of a finished amphitheatre: an ellipse, 13 blocks to both gates and 8 to the sides (tools/roma/monuments.py,
 * {@code amphitheatrum}). {@code centre} = feet height in the middle, {@code entry} = side of the entrance where the
 * lanista waits; the gates lie to its left and right.
 */
public record Arena(BlockPos centre, Direction entry, BlockPos lanista, int length, int depth) {
    public Arena(BlockPos centre, Direction entry, BlockPos lanista) { this(centre, entry, lanista, LONG, SHORT); }

    /** Not that of a colony but the Colosseum. */
    public boolean great() { return length > LONG; }

    static final int LONG = 13, SHORT = 8;
    /** From the anchor of the blueprint (middle of the south front) to the middle of the arena. */
    private static final int INWARDS = 25;
    /** Rows of seats around the sand. */
    static final int ROWS = 14;

    public static final String PATH = "entertainment/amphitheatrum";

    /** Finds the arena of a finished amphitheatre; the blueprint may have been turned, so all four sides are tried. */
    public static Arena of(ServerLevel level, MonumentState.Site site) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos c = site.pos().relative(d, INWARDS);
            Direction along = d.getClockWise();
            int sand = 0;
            for (int k = 2; k <= 5; k++) for (int s = -1; s <= 1; s += 2) if (level.getBlockState(c.relative(along, k * s).below()).is(Blocks.SAND)) sand++;
            if (sand >= 6) return new Arena(c, d.getOpposite(), site.pos().relative(d.getOpposite(), 2));
        }
        return null;
    }

    private Direction along() { return entry.getClockWise(); }

    /** Inside the ring wall gate {@code 0} or {@code 1}, some steps apart for several men. */
    Vec3 gate(int which, int man) {
        Direction a = which == 0 ? along() : along().getOpposite();
        double side = man == 0 ? 0 : (man % 2 == 0 ? 1 : -1) * (man + 1) / 2 * 1.8;
        return new Vec3(centre.getX() + 0.5 + a.getStepX() * (length - 3) + entry.getStepX() * side, centre.getY(), centre.getZ() + 0.5 + a.getStepZ() * (length - 3) + entry.getStepZ() * side);
    }

    /** Looking direction from a gate towards the middle. */
    float yaw(int which) { return (which == 0 ? along().getOpposite() : along()).toYRot(); }

    /** 0 in the middle, 1 at the wall. */
    double reach(double x, double z) {
        double dx = x - centre.getX() - 0.5, dz = z - centre.getZ() - 0.5;
        boolean alongX = along().getAxis() == Direction.Axis.X;
        return Math.sqrt(Math.pow((alongX ? dx : dz) / length, 2) + Math.pow((alongX ? dz : dx) / depth, 2));
    }

    boolean inside(Vec3 p) { return reach(p.x, p.z) <= 1 && p.y > centre.getY() - 2 && p.y < centre.getY() + 5; }

    /** A seat: row 1–{@link #ROWS}, angle in radians. */
    BlockPos seat(ServerLevel level, int row, double angle) {
        double u = (length + row) * Math.cos(angle), v = (depth + row) * Math.sin(angle);
        boolean alongX = along().getAxis() == Direction.Axis.X;
        int x = (int) Math.floor(centre.getX() + 0.5 + (alongX ? u : v)), z = (int) Math.floor(centre.getZ() + 0.5 + (alongX ? v : u));
        for (int y = centre.getY() + ROWS + 2; y > centre.getY(); y--)
            if (level.getBlockState(new BlockPos(x, y - 1, z)).blocksMotion()) return new BlockPos(x, y, z);
        return null;
    }
}
