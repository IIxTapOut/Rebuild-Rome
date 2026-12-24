package io.github.iixtapout.rebuildrome.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Random;

/**
 * Grass and flowers come up in the yards of finished buildings of a player's city: in drifts, dense along the walls, thin in the
 * open, nothing beside the ways. Costs nothing and is not part of the blueprint, so no builder ever waits for a poppy. (The same
 * pattern as tools/roma/yards.py, which plants the yards of the other peoples into their blueprints.)
 */
public final class YardPlants {
    private YardPlants() {}

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.DANDELION};

    /** @param hut height of the hut block's floor; the yard lies there or, for a house on a podium, some steps below */
    public static int plant(ServerLevel level, BlockPos min, BlockPos max, int hut) {
        int w = max.getX() - min.getX() + 1, d = max.getZ() - min.getZ() + 1, n = 0;
        if (w * d > 6400) return 0;                                      // not a building
        int ground = yard(level, min, max, hut);
        Random rnd = new Random(BlockPos.asLong(min.getX(), ground, min.getZ()));
        double a = rnd.nextDouble() * 6.3, b = rnd.nextDouble() * 6.3, c = rnd.nextDouble() * 6.3;
        Block lavender = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("natures_spirit", "lavender")).orElse(Blocks.ROSE_BUSH);
        var p = new BlockPos.MutableBlockPos();
        for (int x = min.getX(); x <= max.getX(); x++)
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (!green(level, p.set(x, ground, z)) || !level.getBlockState(p.setY(ground + 1)).isAir()) continue;
                int walls = 0;
                boolean way = false;
                for (int i = -1; i <= 1; i++)
                    for (int k = -1; k <= 1; k++) {
                        if (i == 0 && k == 0) continue;
                        boolean solid = level.getBlockState(p.set(x + i, ground + 1, z + k)).blocksMotion();
                        if (solid) walls++;
                        else if ((i == 0 || k == 0) && !green(level, p.setY(ground))) way = true;
                    }
                double drift = Math.sin(x * 0.62 + a) + Math.sin(z * 0.55 + b) + Math.sin((x + z) * 0.41 + c);
                double chance = 0.22 + 0.14 * drift + (walls > 0 ? 0.2 : 0) - (way ? 0.24 : 0), q = rnd.nextDouble();
                if (rnd.nextDouble() >= chance) continue;
                p.set(x, ground + 1, z);
                if (q < 0.12 && walls >= 2 && !way && level.getBlockState(p.above()).isAir()) {
                    BlockState tall = (rnd.nextBoolean() ? lavender : Blocks.ROSE_BUSH).defaultBlockState();
                    if (!tall.hasProperty(DoublePlantBlock.HALF)) continue;
                    level.setBlock(p, tall.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), FLAGS);
                    level.setBlock(p.above(), tall.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), FLAGS);
                } else if (q < 0.42) {                                    // one kind to a drift
                    int k = (int) ((Math.sin(x * 0.31 + c) + Math.sin(z * 0.37 + b) + 2) / 4 * FLOWERS.length);
                    level.setBlock(p, FLOWERS[Math.min(FLOWERS.length - 1, k)].defaultBlockState(), FLAGS);
                } else level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), FLAGS);
                n++;
            }
        return n;
    }

    /** Height with most open grass. */
    private static int yard(ServerLevel level, BlockPos min, BlockPos max, int hut) {
        int best = hut, most = 0;
        var p = new BlockPos.MutableBlockPos();
        for (int y = hut; y > hut - 12; y--) {
            int n = 0;
            for (int x = min.getX(); x <= max.getX(); x++)
                for (int z = min.getZ(); z <= max.getZ(); z++)
                    if (green(level, p.set(x, y, z)) && level.getBlockState(p.setY(y + 1)).isAir()) n++;
            if (n > most) { most = n; best = y; }
        }
        return best;
    }

    private static boolean green(ServerLevel level, BlockPos p) { return level.getBlockState(p).is(Blocks.GRASS_BLOCK); }
}
