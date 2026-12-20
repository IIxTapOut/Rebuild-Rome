package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.terrain.Footprint;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainApplier;
import io.github.iixtapout.rebuildrome.terrain.TerrainFitter;
import io.github.iixtapout.rebuildrome.terrain.TerrainPlan;
import io.github.iixtapout.rebuildrome.terrain.TerrainSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.terrain.BuildingTerrainPass;

import java.util.List;
import java.util.function.IntBinaryOperator;

/** Terrain + blueprint end-to-end: a real Byzantine building on generated slopes, without a colony. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlueprintGameTests {
    private static final int SIZE = 44;

    @GameTest(template = "empty")
    public static void byzantine_house_on_hillside(GameTestHelper helper) {
        run(helper, "byzantine_house_on_hillside", "byzantine/Byzantine_for_1.20/fundamentals/house/classic1.blueprint", Rotation.NONE, (x, z) -> 2 + x / 3);
    }

    @GameTest(template = "empty")
    public static void byzantine_house_rotated_on_meadow(GameTestHelper helper) {
        run(helper, "byzantine_house_rotated_on_meadow", "byzantine/Byzantine_for_1.20/fundamentals/house/hillside1.blueprint", Rotation.CLOCKWISE_90,
                (x, z) -> 5 + (int) Math.round(2 * Math.sin(x / 4.0) + 2 * Math.cos(z / 5.0)));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void placement_queue_builds_house_over_ticks(GameTestHelper helper) {
        run(helper, "placement_queue_house", "byzantine/Byzantine_for_1.20/fundamentals/house/classic3.blueprint",
                Rotation.CLOCKWISE_180, (x, z) -> 3 + z / 4, true);
    }

    /** Simulates a MineColonies builder: building placed as-is on a slope, then our terrain pass blends around it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void player_building_terrain_pass(GameTestHelper helper) {
        Blueprint bp = BlueprintLocator.load("byzantine/Byzantine_for_1.20/fundamentals/house/classic3.blueprint").orElse(null);
        helper.assertTrue(bp != null, "blueprint not found");
        IntBinaryOperator height = (x, z) -> 2 + x / 2;
        buildLand(helper, height);

        int x0 = (SIZE - bp.sizeX()) / 2, z0 = (SIZE - bp.sizeZ()) / 2;
        int floorRel = height.applyAsInt(SIZE / 2, SIZE / 2);
        BlockPos base = helper.absolutePos(BlockPos.ZERO);
        BlockPos anchor = new BlockPos(base.getX() + x0, base.getY() + floorRel, base.getZ() + z0);
        BlueprintPlacer.Result res = BlueprintPlacer.place(helper.getLevel(), bp, anchor, Rotation.NONE);
        BlockPos min = res.origin();
        BlockPos max = res.origin().offset(res.sizeX() - 1, bp.sizeY() - 1, res.sizeZ() - 1);
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> snapshot = new java.util.HashMap<>();
        for (BlockPos q : BlockPos.betweenClosed(min, max)) snapshot.put(q.immutable(), helper.getLevel().getBlockState(q));

        TerrainFitter.Params params = TerrainFitter.Params.DEFAULT;
        PlacementQueue.Ticket ticket = BuildingTerrainPass.schedule(helper.getLevel(), min, max, anchor.getY(), params);

        helper.succeedWhen(() -> {
            helper.assertTrue(ticket.isDone(), "terrain pass still running");
            SceneExporter.export(helper.getLevel(), base, base.offset(SIZE - 1, 0, SIZE - 1).atY(max.getY()), "player_building_terrain_pass");
            int changed = 0; String example = "";
            for (var en : snapshot.entrySet()) {
                var now = helper.getLevel().getBlockState(en.getKey());
                // Shape updates (walls/fences connecting to the new ground) are fine; replaced blocks are not.
                if (now.getBlock() != en.getValue().getBlock()) {
                    if (changed++ == 0) example = en.getKey().subtract(min) + ": " + en.getValue() + " -> " + now;
                }
            }
            helper.assertTrue(changed == 0, "terrain pass modified the building itself: " + changed + " blocks, e.g. " + example);
            BlockPos scanTop = new BlockPos(base.getX(), anchor.getY() + 20, base.getZ());
            HeightGrid after = TerrainSampler.sample(helper.getLevel(), scanTop, SIZE, SIZE, base.getY());
            int fx0 = min.getX() - base.getX(), fz0 = min.getZ() - base.getZ();
            Footprint fp = new Footprint(fx0, fz0, fx0 + res.sizeX() - 1, fz0 + res.sizeZ() - 1);
            for (int z = fp.minZ() - 1; z <= fp.maxZ() + 1; z++)
                for (int x = fp.minX() - 1; x <= fp.maxX() + 1; x++)
                    if (!fp.contains(x, z)) {
                        int d = Math.abs(after.get(x, z) - anchor.getY());
                        helper.assertTrue(d <= 1, "ground next to building at " + x + "," + z + " is at " + after.get(x, z)
                                + ", floor " + anchor.getY() + " (fp " + fp + ")");
                    }
            for (int z = 0; z < SIZE; z++)
                for (int x = 0; x < SIZE - 1; x++) {
                    if (fp.contains(x, z) || fp.contains(x + 1, z)) continue;
                    int diff = Math.abs(after.get(x, z) - after.get(x + 1, z));
                    int natural = Math.abs(height.applyAsInt(x, z) - height.applyAsInt(x + 1, z));
                    helper.assertTrue(diff <= Math.max(2, natural), "steep step " + diff + " at " + x + "," + z);
                }
        });
    }

    private static void buildLand(GameTestHelper helper, IntBinaryOperator relHeight) {
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int h = relHeight.applyAsInt(x, z);
                for (int y = 1; y <= h; y++)
                    helper.setBlock(x, y, z, y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE);
            }
    }

    private static void run(GameTestHelper helper, String sceneName, String path, Rotation rot, IntBinaryOperator relHeight) {
        run(helper, sceneName, path, rot, relHeight, false);
    }

    private static void run(GameTestHelper helper, String sceneName, String path, Rotation rot, IntBinaryOperator relHeight,
                            boolean queued) {
        Blueprint bp = BlueprintLocator.load(path).orElse(null);
        helper.assertTrue(bp != null, "blueprint not found (is the Byzantine style pack installed?): " + path);

        buildLand(helper, relHeight);

        int rx = BlueprintPlacer.rotatedSizeX(bp, rot), rz = BlueprintPlacer.rotatedSizeZ(bp, rot);
        int x0 = (SIZE - rx) / 2, z0 = (SIZE - rz) / 2;
        Footprint fp = new Footprint(x0, z0, x0 + rx - 1, z0 + rz - 1);

        BlockPos origin = helper.absolutePos(new BlockPos(0, 23, 0));
        int minY = helper.absolutePos(BlockPos.ZERO).getY();
        HeightGrid grid = TerrainSampler.sample(helper.getLevel(), origin, SIZE, SIZE, minY);
        TerrainPlan plan = TerrainFitter.fit(grid, fp, TerrainFitter.Params.DEFAULT);
        BlockPos anchor = new BlockPos(origin.getX() + x0, plan.floorY(), origin.getZ() + z0);
        if (!queued) {
            TerrainApplier.apply(helper.getLevel(), origin, plan, Blocks.STONE_BRICKS.defaultBlockState());
            BlueprintPlacer.Result res = BlueprintPlacer.place(helper.getLevel(), bp, anchor, rot);
            verify(helper, sceneName, path, rot, bp, plan, res);
            helper.succeed();
            return;
        }
        // Queued: earthworks first, then the building – spread over ticks with a small budget.
        BlueprintPlacer.Placement placement = BlueprintPlacer.prepare(helper.getLevel(), bp, anchor, rot);
        PlacementQueue.Ticket ticket = PlacementQueue.submit(helper.getLevel(), PlacementQueue.sequence(List.of(
                PlacementQueue.terrain(origin, plan, Blocks.STONE_BRICKS.defaultBlockState()),
                PlacementQueue.blueprint(placement))));
        long startTick = helper.getTick();
        helper.succeedWhen(() -> {
            helper.assertTrue(ticket.isDone(), "placement still running");
            helper.assertTrue(helper.getTick() - startTick >= 2, "job finished in a single tick – not spread out");
            verify(helper, sceneName, path, rot, bp, plan, placement.result());
        });
    }

    private static void verify(GameTestHelper helper, String sceneName, String path, Rotation rot, Blueprint bp,
                               TerrainPlan plan, BlueprintPlacer.Result res) {
        int rx = res.sizeX(), rz = res.sizeZ();
        helper.assertTrue(res.placed() > 300, "too few blocks placed: " + res.placed());

        int domum = 0, unsupported = 0, huts = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < bp.sizeY(); y++) {
            for (int z = 0; z < rz; z++) {
                for (int x = 0; x < rx; x++) {
                    p.set(res.origin().getX() + x, res.origin().getY() + y, res.origin().getZ() + z);
                    BlockState s = helper.getLevel().getBlockState(p);
                    String ns = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace();
                    if (ns.equals("domum_ornamentum")) {
                        domum++;
                        if (s.hasBlockEntity()) {
                            helper.assertTrue(helper.getLevel().getBlockEntity(p) != null, "domum block without data at " + p);
                        }
                    }
                    if (BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("blockhut")) huts++;
                }
            }
        }
        // No floating: wherever the blueprint expects terrain at its ground layer (substitution blocks), there must be ground.
        for (int z = 0; z < bp.sizeZ(); z++) {
            for (int x = 0; x < bp.sizeX(); x++) {
                BlueprintPlacer.Kind k = BlueprintPlacer.classify(bp.blockId(x, bp.groundLevel(), z));
                if (k != BlueprintPlacer.Kind.KEEP && k != BlueprintPlacer.Kind.SOLID) continue;
                int[] r = BlueprintPlacer.rotate(x, z, bp, rot);
                p.set(res.origin().getX() + r[0], res.origin().getY() + bp.groundLevel(), res.origin().getZ() + r[1]);
                if (helper.getLevel().getBlockState(p).isAir()) unsupported++;
            }
        }
        helper.assertTrue(huts == 0, "MineColonies hut block placed by AI building");
        helper.assertTrue(domum > 0, "no Domum Ornamentum blocks – textures would be missing");
        helper.assertTrue(unsupported == 0, unsupported + " floor blocks have air below (floating)");
        RebuildRome.LOGGER.info("[GameTest] {} rot={} placed={} domum={} floor={} ground={}",
                path, rot, res.placed(), domum, plan.floorY(), bp.groundLevel());
        SceneExporter.export(helper.getLevel(), helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(SIZE - 1, 0, SIZE - 1)).atY(res.origin().getY() + bp.sizeY()), sceneName);
    }
}
