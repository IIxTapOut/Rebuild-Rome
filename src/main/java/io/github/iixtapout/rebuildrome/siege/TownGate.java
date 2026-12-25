package io.github.iixtapout.rebuildrome.siege;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** One gate of a walled place, from the first time an enemy came near it. */
public final class TownGate {
    /** Middle of the opening on the ground, and the side it looks out to. */
    public final BlockPos foot;
    public final Direction out;
    /** What the leaves fill. */
    public final List<BlockPos> cells;
    public final String place;
    public int full, left;
    public boolean closed, broken;
    /** Game time of the last enemy near it, of the last blow, and until when it stands open for one of the town's people. */
    public long enemy, struck, ajar;

    TownGate(String place, BlockPos foot, Direction out, List<BlockPos> cells, int full) {
        this.place = place;
        this.foot = foot;
        this.out = out;
        this.cells = List.copyOf(cells);
        this.full = this.left = full;
    }

    public boolean holds() { return closed && !broken; }

    /** Point on the ground {@code ahead} blocks before the gate (outside). */
    public net.minecraft.world.phys.Vec3 before(double ahead) {
        return new net.minecraft.world.phys.Vec3(foot.getX() + 0.5 + out.getStepX() * ahead, foot.getY(), foot.getZ() + 0.5 + out.getStepZ() * ahead);
    }

    /** Is this point on the outer side? */
    public boolean outside(double x, double z) { return (x - foot.getX() - 0.5) * out.getStepX() + (z - foot.getZ() - 0.5) * out.getStepZ() > 0; }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("place", place);
        t.putLong("foot", foot.asLong());
        t.putInt("out", out.get2DDataValue());
        t.putLongArray("cells", cells.stream().mapToLong(BlockPos::asLong).toArray());
        t.putIntArray("n", new int[]{full, left, closed ? 1 : 0, broken ? 1 : 0});
        t.putLongArray("t", new long[]{enemy, struck});
        return t;
    }

    static TownGate load(CompoundTag t) {
        TownGate g = new TownGate(t.getString("place"), BlockPos.of(t.getLong("foot")), Direction.from2DDataValue(t.getInt("out")),
                java.util.Arrays.stream(t.getLongArray("cells")).mapToObj(BlockPos::of).toList(), 1);
        int[] n = t.getIntArray("n");
        long[] w = t.getLongArray("t");
        g.full = n[0]; g.left = n[1]; g.closed = n[2] == 1; g.broken = n[3] == 1;
        g.enemy = w[0]; g.struck = w[1];
        return g;
    }
}
