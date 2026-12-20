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

    private static void run(GameTestHelper helper, String sceneName, String path, Rotation rot, IntBinaryOperator relHeight) {
        Blueprint bp = BlueprintLocator.load(path).orElse(null);
        helper.assertTrue(bp != null, "blueprint not found (is the Byzantine style pack installed?): " + path);

        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++) {
                int h = relHeight.applyAsInt(x, z);
                for (int y = 1; y <= h; y++)
                    helper.setBlock(x, y, z, y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE);
            }

        int rx = BlueprintPlacer.rotatedSizeX(bp, rot), rz = BlueprintPlacer.rotatedSizeZ(bp, rot);
        int x0 = (SIZE - rx) / 2, z0 = (SIZE - rz) / 2;
        Footprint fp = new Footprint(x0, z0, x0 + rx - 1, z0 + rz - 1);

        BlockPos origin = helper.absolutePos(new BlockPos(0, 23, 0));
        int minY = helper.absolutePos(BlockPos.ZERO).getY();
        HeightGrid grid = TerrainSampler.sample(helper.getLevel(), origin, SIZE, SIZE, minY);
        TerrainPlan plan = TerrainFitter.fit(grid, fp, TerrainFitter.Params.DEFAULT);
        TerrainApplier.apply(helper.getLevel(), origin, plan, Blocks.STONE_BRICKS.defaultBlockState());

        BlockPos anchor = new BlockPos(origin.getX() + x0, plan.floorY(), origin.getZ() + z0);
        BlueprintPlacer.Result res = BlueprintPlacer.place(helper.getLevel(), bp, anchor, rot);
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
                    // Ground layer must stand on something: no floating building.
                    if (y == bp.groundLevel() + 1 && s.blocksMotion()
                            && helper.getLevel().getBlockState(p.below()).isAir()) {
                        unsupported++;
                    }
                }
            }
        }
        helper.assertTrue(huts == 0, "MineColonies hut block placed by AI building");
        helper.assertTrue(domum > 0, "no Domum Ornamentum blocks – textures would be missing");
        helper.assertTrue(unsupported == 0, unsupported + " floor blocks have air below (floating)");
        RebuildRome.LOGGER.info("[GameTest] {} rot={} placed={} domum={} floor={} ground={}",
                path, rot, res.placed(), domum, plan.floorY(), bp.groundLevel());
        SceneExporter.export(helper.getLevel(), helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(SIZE - 1, 0, SIZE - 1)).atY(res.origin().getY() + bp.sizeY()), sceneName);
        helper.succeed();
    }
}
