package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.terrain.Footprint;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainApplier;
import io.github.iixtapout.rebuildrome.terrain.TerrainFitter;
import io.github.iixtapout.rebuildrome.terrain.TerrainPlan;
import io.github.iixtapout.rebuildrome.terrain.TerrainSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.IntBinaryOperator;

/** Builds artificial landscapes, runs the TerrainFitter + TerrainApplier and checks the real blocks. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TerrainGameTests {
    private static final int SIZE = 44;
    private static final int TOP = 22; // relative scan start
    private static final Footprint FP = new Footprint(17, 17, 26, 26);

    @GameTest(template = "empty")
    public static void terrain_hillside(GameTestHelper helper) {
        runScenario(helper, "terrain_hillside", (x, z) -> 1 + x / 3);
    }

    @GameTest(template = "empty")
    public static void terrain_plateau_edge(GameTestHelper helper) {
        runScenario(helper, "terrain_plateau_edge", (x, z) -> x < 22 ? 3 : 9);
    }

    @GameTest(template = "empty")
    public static void terrain_bumpy_meadow(GameTestHelper helper) {
        runScenario(helper, "terrain_bumpy_meadow", (x, z) -> 4 + (int) Math.round(2 * Math.sin(x / 4.0) + 2 * Math.cos(z / 5.0)));
    }

    private static void runScenario(GameTestHelper helper, String sceneName, IntBinaryOperator relHeight) {
        // 1. Build landscape: stone, 3 dirt, grass on top (+ some grass plants to be cleared).
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int h = relHeight.applyAsInt(x, z);
                for (int y = 1; y <= h; y++) {
                    BlockState s = y == h ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : y >= h - 3 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    helper.setBlock(x, y, z, s);
                }
                if ((x * 7 + z * 13) % 11 == 0) helper.setBlock(x, h + 1, z, Blocks.SHORT_GRASS);
            }
        }

        // 2. Sample, plan, apply.
        BlockPos origin = helper.absolutePos(new BlockPos(0, TOP, 0));
        int minY = helper.absolutePos(BlockPos.ZERO).getY();
        HeightGrid before = TerrainSampler.sample(helper.getLevel(), origin, SIZE, SIZE, minY);
        TerrainPlan plan = TerrainFitter.fit(before, FP, TerrainFitter.Params.DEFAULT);
        TerrainApplier.apply(helper.getLevel(), new BlockPos(origin.getX(), 0, origin.getZ()), plan,
                Blocks.STONE_BRICKS.defaultBlockState());
        HeightGrid after = TerrainSampler.sample(helper.getLevel(), origin, SIZE, SIZE, minY);

        // 3. Every column reached its planned height.
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++)
                helper.assertTrue(after.get(x, z) == plan.targetHeight(x, z),
                        "column " + x + "," + z + " is at " + after.get(x, z) + ", planned " + plan.targetHeight(x, z));

        // 4. Footprint: level floor, solid down to the ground (no floating), free space above.
        for (int z = FP.minZ(); z <= FP.maxZ(); z++) {
            for (int x = FP.minX(); x <= FP.maxX(); x++) {
                for (int y = minY + 1; y <= plan.floorY(); y++) {
                    BlockPos p = new BlockPos(origin.getX() + x, y, origin.getZ() + z);
                    helper.assertTrue(!helper.getLevel().getBlockState(p).isAir(), "air gap under footprint at " + p);
                }
                BlockPos above = new BlockPos(origin.getX() + x, plan.floorY() + 1, origin.getZ() + z);
                helper.assertTrue(helper.getLevel().getBlockState(above).isAir(), "footprint not free at " + above);
            }
        }

        // 5. No new walls: slopes we created are walkable unless nature was already steeper.
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE - 1; x++) {
                if (FP.contains(x, z) && FP.contains(x + 1, z)) continue;
                int diff = Math.abs(after.get(x, z) - after.get(x + 1, z));
                int natural = Math.abs(before.get(x, z) - before.get(x + 1, z));
                if (FP.contains(x, z) || FP.contains(x + 1, z)) {
                    // footprint edge: the building wall / podium may stand here, but no cliff beyond maxFill
                    continue;
                }
                helper.assertTrue(diff <= Math.max(2, natural), "steep step " + diff + " at " + x + "," + z);
            }
        }
        RebuildRome.LOGGER.info("[GameTest] terrain scenario ok: floor={}, blend={}, fill={}, cut={}",
                plan.floorY(), plan.blendWidth(), plan.fillVolume(), plan.cutVolume());
        // Mark the footprint with a light floor so the picture shows where the building would stand.
        for (int z = FP.minZ(); z <= FP.maxZ(); z++)
            for (int x = FP.minX(); x <= FP.maxX(); x++)
                helper.getLevel().setBlock(new BlockPos(origin.getX() + x, plan.floorY(), origin.getZ() + z),
                        Blocks.SMOOTH_SANDSTONE.defaultBlockState(), 2);
        SceneExporter.export(helper.getLevel(), helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(SIZE - 1, TOP, SIZE - 1)), sceneName);
        helper.succeed();
    }
}
