package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The last hand on a rich city: what takes its colour from the land around – grass, oak leaves, ferns – gives way to plants that are green everywhere. In a
 * golden steppe the gardens of Rome would otherwise look dried up, and wild grass would grow between the temples.
 */
final class Evergreen implements PlacementQueue.Job {
    private static final int HIGH = 40, FLAGS = Block.UPDATE_CLIENTS;

    private final CityState.City city;
    private final Map<Block, BlockState> into = new IdentityHashMap<>();
    private int next;

    Evergreen(CityState.City city) {
        this.city = city;
        BlockState air = Blocks.AIR.defaultBlockState();
        into.put(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK.defaultBlockState());
        into.put(Blocks.OAK_LEAVES, leaf(own("wisteria_leaves", Blocks.AZALEA_LEAVES)));
        for (Block b : new Block[]{Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN, Blocks.DEAD_BUSH}) into.put(b, air);
        for (Block b : BuiltInRegistries.BLOCK) {                          // the wild plants of Nature's Spirit
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
            if (id.getNamespace().equals("natures_spirit") && b.defaultBlockState().canBeReplaced() && (id.getPath().contains("grass") || id.getPath().contains("fern") || id.getPath().contains("bush") || id.getPath().contains("frigid") || id.getPath().contains("beach"))) into.put(b, air);
        }
    }

    private static Block own(String id, Block otherwise) { return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("natures_spirit", id)).orElse(otherwise); }

    private static BlockState leaf(Block b) { return b.defaultBlockState().hasProperty(LeavesBlock.PERSISTENT) ? b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true) : b.defaultBlockState(); }

    @Override public String describe() { return "evergreen"; }

    @Override
    public boolean step(ServerLevel level, int budget) {
        var plan = city.plan;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int n = plan.w * plan.d;
        for (int left = Math.max(8, budget / 12); left > 0 && next < n; next++) {
            if (!plan.inside[next] || city.laid == null) continue;
            left--;
            int x = city.x0 + next % plan.w, z = city.z0 + next / plan.w, y0 = city.laid[next] == CityState.City.NONE ? plan.level[next] : city.laid[next];
            if (y0 < level.getMinBuildHeight()) continue;
            for (int y = y0 - 1; y <= y0 + HIGH; y++) {
                BlockState to = into.get(level.getBlockState(p.set(x, y, z)).getBlock());
                if (to != null) level.setBlock(p, to, FLAGS);
            }
        }
        return next >= n;
    }
}
