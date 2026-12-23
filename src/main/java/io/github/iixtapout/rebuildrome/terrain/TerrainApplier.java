package io.github.iixtapout.rebuildrome.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Applies a {@link TerrainPlan} to the world.
 * Synchronous for now; large plans will go through the PlacementQueue (settlement.build) later.
 *
 * Fill: surface block on top (taken from the original column), 3 layers of subsoil, stone below.
 * Podium columns (fill deeper than maxFill inside the footprint) use the culture's foundation block.
 * Cut: removes ground above the target and re-exposes a natural surface block.
 */
public final class TerrainApplier {
    private static final int SUBSOIL_DEPTH = 3;
    private static final int CLEAR_ABOVE = 6;

    private TerrainApplier() {}

    public static void apply(Level level, BlockPos origin, TerrainPlan plan, BlockState foundation) {
        HeightGrid g = plan.original();
        for (int z = 0; z < g.depth(); z++)
            for (int x = 0; x < g.width(); x++)
                applyColumn(level, origin, plan, foundation, x, z);
    }

    /** Applies one grid column; used by the PlacementQueue to spread work over ticks. */
    public static void applyColumn(Level level, BlockPos origin, TerrainPlan plan, BlockState foundation, int x, int z) {
        TerrainPlan.Kind kind = plan.kind(x, z);
        if (kind == TerrainPlan.Kind.UNCHANGED) return;
        HeightGrid g = plan.original();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int wx = origin.getX() + x, wz = origin.getZ() + z;
        int orig = g.get(x, z);
        int target = plan.targetHeight(x, z);
        BlockState surface = surfaceOf(level.getBlockState(pos.set(wx, orig, wz)));
        BlockState subsoil = subsoilFor(surface);
        if (target != orig || kind != TerrainPlan.Kind.BLEND) {              // canes and cacti, top down so that nothing drops
            int cane = orig;
            while (isCane(level.getBlockState(pos.set(wx, cane + 1, wz)))) cane++;
            for (; cane > orig; cane--) level.setBlock(pos.set(wx, cane, wz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        if (target > orig) {
            for (int y = orig; y <= target; y++) {
                int depthBelowTop = target - y;
                BlockState state;
                if (kind == TerrainPlan.Kind.PODIUM) state = foundation;
                else if (depthBelowTop == 0) state = surface;
                else if (depthBelowTop <= SUBSOIL_DEPTH) state = subsoil;
                else state = Blocks.STONE.defaultBlockState();
                level.setBlock(pos.set(wx, y, wz), state, Block.UPDATE_CLIENTS);
            }
        } else if (target < orig) {
            for (int y = target + 1; y <= orig; y++) {
                level.setBlock(pos.set(wx, y, wz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(pos.set(wx, target, wz), surface, Block.UPDATE_CLIENTS);
        }
        // Inside the footprint: clear plants/leaves above the new floor so the building has free space.
        if (kind != TerrainPlan.Kind.BLEND) {
            for (int y = target + 1; y <= Math.max(orig, target) + CLEAR_ABOVE; y++) {
                BlockState above = level.getBlockState(pos.set(wx, y, wz));
                if (!above.isAir() && isClearable(above)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        } else if (target < orig) {
            // Blend cut: remove plants that would now float above the lowered ground.
            BlockState above = level.getBlockState(pos.set(wx, orig + 1, wz));
            if (!above.isAir() && !above.blocksMotion()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** True for ground the mod may reshape (never player-made blocks like roads or walls). */
    public static boolean isNaturalSurface(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.CLAY) || s.is(BlockTags.TERRACOTTA)
                || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)
                || s.blocksMotion() && s.is(io.github.iixtapout.rebuildrome.road.RoadBuilder.NATURAL_GROUND);
    }

    private static boolean isCane(BlockState s) {
        return s.is(Blocks.BAMBOO) || s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE);
    }

    private static boolean isClearable(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE) || state.is(BlockTags.FLOWERS)
                || io.github.iixtapout.rebuildrome.city.TreeFeller.trunk(state) || !state.blocksMotion();
    }

    private static BlockState surfaceOf(BlockState top) {
        if (top.is(Blocks.SAND) || top.is(Blocks.RED_SAND) || top.is(Blocks.GRAVEL)
                || top.is(Blocks.PODZOL) || top.is(Blocks.MYCELIUM) || top.is(Blocks.SNOW_BLOCK)) {
            return top;
        }
        // biome mods: sandy soil, kaolin, chalk … stay what they are
        if (top.blocksMotion() && top.is(io.github.iixtapout.rebuildrome.road.RoadBuilder.NATURAL_GROUND)
                && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(top.getBlock()).getNamespace().equals("minecraft")) return top;
        if (top.is(BlockTags.DIRT)) return Blocks.GRASS_BLOCK.defaultBlockState();
        if (top.is(BlockTags.BASE_STONE_OVERWORLD)) return top;
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    private static BlockState subsoilFor(BlockState surface) {
        if (surface.is(Blocks.SAND)) return Blocks.SANDSTONE.defaultBlockState();
        if (surface.is(Blocks.RED_SAND)) return Blocks.RED_SANDSTONE.defaultBlockState();
        if (surface.is(BlockTags.BASE_STONE_OVERWORLD)) return surface;
        return Blocks.DIRT.defaultBlockState();
    }
}
