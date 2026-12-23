package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.city.plan.CityMap;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.road.RoadBuilder;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Sets the city wall into the world from the pieces of the Roma pack: towers and gatehouses whole, the curtain slice by
 * slice, so that any length fits. Under every piece a footing of stone reaches down to the ground. Beside a tower that
 * stands higher the walkway climbs up to its door in steps.
 */
final class WallBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    /** Layer of the walkway floor in the pieces, and the plain course that is repeated where the wall rises. */
    private static final int WALK = 8, COURSE = 6;

    private final CityPlan plan;
    private final int x0, z0;
    private final CityMap land;

    /** @param land survey before the works began (used only for what must be left alone) */
    WallBuilder(CityPlan plan, int x0, int z0, CityMap land) {
        this.plan = plan;
        this.x0 = x0;
        this.z0 = z0;
        this.land = land;
    }

    /** One job per piece, walking round the city. */
    List<PlacementQueue.Job> jobs(ServerLevel level) {
        List<PlacementQueue.Job> out = new ArrayList<>();
        for (WallPlan.Curtain c : plan.wall.curtains()) out.add(PlacementQueue.once("curtain", l -> curtain(l, c)));
        Blueprint tower = load("turris"), corner = load("turris_angularis"), inner = load("turris_angularis_interna"), gate = load("porta");
        for (WallPlan.Tower t : plan.wall.towers()) {
            Blueprint b = t.corner() < 0 ? tower : t.inner() ? inner : corner;
            int turns = t.corner() < 0 ? t.side() - 2 : t.corner() - 3;
            out.add(PlacementQueue.lazy("tower", () -> piece(level, b, t.x(), t.z(), t.level(), turns, 5)));
        }
        for (WallPlan.Gate g : plan.wall.gates()) out.add(PlacementQueue.lazy("gate", () -> piece(level, gate, g.x(), g.z(), g.level(), g.side() - 2, 0)));
        return out;
    }

    private static Blueprint load(String name) {
        return BlueprintLocator.load("rebuildrome/roma/walls/" + name + ".blueprint").orElseThrow(() -> new IllegalStateException("wall piece missing: " + name));
    }

    /** World position of the anchor of a piece: ground level of the piece is the block below. */
    static BlockPos anchor(int wx, int wz, int level) { return new BlockPos(wx, level + 1, wz); }

    private PlacementQueue.Job piece(ServerLevel level, Blueprint b, int gx, int gz, int y, int turns, int half) {
        Rotation r = Rotation.values()[turns & 3];
        int[] a = BlueprintPlacer.rotate(b.anchor()[0], b.anchor()[2], b, r);
        BlockPos corner = new BlockPos(x0 + gx - a[0], y, z0 + gz - a[1]);
        int sx = BlueprintPlacer.rotatedSizeX(b, r), sz = BlueprintPlacer.rotatedSizeZ(b, r);
        return PlacementQueue.sequence(List.of(
                PlacementQueue.once("footing", l -> {
                    // stands on the ground wherever its lowest layer is stone
                    for (int z = 0; z < b.sizeZ(); z++)
                        for (int x = 0; x < b.sizeX(); x++) {
                            String id = b.blockId(x, b.groundLevel(), z);
                            if (id.endsWith("air") || id.startsWith("structurize:")) continue;
                            int[] c = BlueprintPlacer.rotate(x, z, b, r);
                            footing(l, corner.getX() + c[0], corner.getZ() + c[1], y - 1);
                        }
                    for (int z = 0; z < sz; z++)
                        for (int x = 0; x < sx; x++) clear(l, corner.getX() + x, corner.getZ() + z, y + 1, y + b.sizeY());
                }),
                PlacementQueue.blueprint(BlueprintPlacer.prepare(level, b, corner, r))));
    }

    /** Masonry from {@code y} down to firm ground. */
    private static void footing(ServerLevel level, int x, int z, int y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < 40; n++, y--) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (s.blocksMotion() && RoadBuilder.natural(s) && !s.is(net.minecraft.tags.BlockTags.LEAVES) && !s.is(net.minecraft.tags.BlockTags.LOGS)) break;
            if (!RoadBuilder.natural(s)) break;
            level.setBlock(p, masonry(x, y, z), FLAGS);
        }
    }

    static final java.util.Set<Block> MASONRY = java.util.Set.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);

    static BlockState masonry(int x, int y, int z) {
        int h = Math.floorMod((x * 73856093) ^ (y * 19349663) ^ (z * 83492791), 13);
        return (h == 0 ? Blocks.MOSSY_STONE_BRICKS : h == 1 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
    }

    /** Natural things in the way of a piece (ground, trees). */
    private static void clear(ServerLevel level, int x, int z, int from, int to) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = from; y <= to; y++) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (s.isAir() || !RoadBuilder.natural(s)) continue;
            if (s.is(net.minecraft.tags.BlockTags.LOGS)) TreeFeller.fell(level, p.immutable(), l -> false);
            else level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    private void curtain(ServerLevel level, WallPlan.Curtain c) {
        Blueprint b = load("murus");
        Rotation r = Rotation.values()[(c.out() - 2) & 3];
        var lookup = level.holderLookup(Registries.BLOCK);
        List<BlockState> states = b.palette().stream().map(t -> NbtUtils.readBlockState(lookup, t).rotate(r)).toList();
        int[] rise = rise(c);
        int axis = b.anchor()[2];
        // walking along the curtain the blueprint's x grows to the right or to the left, depending on where it looks
        boolean back = c.out() == 0 || c.out() == 1;
        int dx = io.github.iixtapout.rebuildrome.city.CityWorks.DX[c.out()], dz = io.github.iixtapout.rebuildrome.city.CityWorks.DZ[c.out()];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int n = c.length();
        for (int i = 0; i < n; i++) {
            int slice = Math.floorMod(back ? n - 1 - i : i, b.sizeX()), at = c.from() + i, up = rise[i];
            int prev = i > 0 ? rise[i - 1] : up, next = i < n - 1 ? rise[i + 1] : up;
            for (int k = 0; k < b.sizeZ(); k++) {
                int out = k - axis;                                  // blocks in front of the axis
                int gx = (c.alongX() ? at : c.line()) + dx * out, gz = (c.alongX() ? c.line() : at) + dz * out;
                if (gx < 0 || gz < 0 || gx >= plan.w || gz >= plan.d || land.fixed[gz * plan.w + gx]) continue;
                int wx = x0 + gx, wz = z0 + gz;
                boolean solid = Math.abs(out) <= WallPlan.THICK;
                if (solid || k == axis + 3) footing(level, wx, wz, c.level() - (solid ? 1 : 0));
                clear(level, wx, wz, c.level() + 1, c.level() + b.sizeY() + up + 4);
                for (int y = 0; y < b.sizeY() + up; y++) {
                    int from = y <= COURSE ? y : y <= COURSE + up ? COURSE : y - up;
                    String id = b.blockId(slice, from, k);
                    p.set(wx, c.level() + y, wz);
                    if (id.startsWith("structurize:") || id.endsWith(":air") && !solid) {
                        // hollow inside the blueprint: filled here
                        if (solid && y < WALK + up && id.startsWith("structurize:")) level.setBlock(p, Blocks.COBBLESTONE.defaultBlockState(), FLAGS);
                        continue;
                    }
                    BlockState s = states.get(b.paletteIndex(slice, from, k));
                    if (from == WALK && Math.abs(out) < WallPlan.THICK && (prev < up || next < up))
                        s = step(c, next < up);
                    level.setBlock(p, s, FLAGS);
                }
            }
        }
    }

    /** Stairs across the walkway, rising towards the higher side. */
    private static BlockState step(WallPlan.Curtain c, boolean risesBack) {
        net.minecraft.core.Direction d = c.alongX() ? (risesBack ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST)
                : (risesBack ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.SOUTH);
        return Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, d);
    }

    /** How much higher than usual every slice is: up to the towers and gates at both ends if they stand higher. */
    private int[] rise(WallPlan.Curtain c) {
        int[] r = new int[c.length()];
        int a = level(c, c.from() - 1) - c.level(), b = level(c, c.to() + 1) - c.level();
        for (int i = 0; i < r.length; i++) r[i] = Math.max(0, Math.max(a - i, b - (r.length - 1 - i)));
        return r;
    }

    /** Level of the tower or gate that stands on the axis at {@code at}. */
    private int level(WallPlan.Curtain c, int at) {
        int x = c.alongX() ? at : c.line(), z = c.alongX() ? c.line() : at;
        for (WallPlan.Tower t : plan.wall.towers()) if (Math.abs(t.x() - x) <= WallPlan.TOWER_HALF && Math.abs(t.z() - z) <= WallPlan.TOWER_HALF) return t.level();
        for (WallPlan.Gate g : plan.wall.gates()) if (Math.abs(g.x() - x) + Math.abs(g.z() - z) <= WallPlan.GATE_HALF) return g.level();
        return c.level();
    }
}
