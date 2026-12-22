package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarbleGameTests {
    /** Marble comes from diorite and calcite, never from quartz; every kind can be made, drops itself and is mined with a pickaxe. */
    @GameTest(template = "empty")
    public static void marble_without_quartz(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getRecipeManager();
        ItemStack marble = new ItemStack(BuiltInRegistries.ITEM.get(id("marble")));
        for (var from : new net.minecraft.world.item.Item[]{Items.DIORITE, Items.CALCITE})
            h.assertTrue(recipes.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(from)), level)
                    .filter(r -> r.value().getResultItem(level.registryAccess()).is(marble.getItem())).isPresent(), "no marble from " + from);
        h.assertTrue(RRRegistries.MARBLE.size() == 12, "kinds of marble: " + RRRegistries.MARBLE.size());
        for (var item : RRRegistries.MARBLE) {
            BlockItem b = item.get();
            Block block = b.getBlock();
            var state = block.defaultBlockState();
            h.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), "not mineable: " + block);
            var drops = Block.getDrops(state, level, h.absolutePos(BlockPos.ZERO), null, null, new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(b), "drops of " + block + ": " + drops);
            h.assertTrue(b == marble.getItem() || recipes.getRecipes().stream().anyMatch(r -> r.value().getResultItem(level.registryAccess()).is(b)), "no recipe for " + block);
            h.assertTrue(recipes.getRecipes().stream().filter(r -> r.value().getResultItem(level.registryAccess()).is(b))
                    .noneMatch(r -> r.value().getIngredients().stream().anyMatch(i -> i.test(new ItemStack(Items.QUARTZ)) || i.test(new ItemStack(Items.QUARTZ_BLOCK)))), "quartz in " + block);
        }
        h.assertTrue(level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).containsKey(id("marble")), "no marble in the mountains");
        h.assertTrue(BuiltInRegistries.ITEM.get(id("marble_pillar")).getDefaultInstance().is(net.minecraft.tags.TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("minecolonies", "stonemason_product"))),
                "the stonemason does not know marble");
        h.succeed();
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, path); }
}
