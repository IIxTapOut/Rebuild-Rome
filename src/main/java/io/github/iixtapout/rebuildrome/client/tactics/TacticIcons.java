package io.github.iixtapout.rebuildrome.client.tactics;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Items that stand for tactics and orders in menus. */
final class TacticIcons {
    private TacticIcons() {}

    static ItemStack of(String id) {
        return switch (id) {
            case "testudo" -> painted("antiquelegacy:bronze_imperial_scutum", "straight_cross", "border", "rhombus");
            case "shieldwall" -> painted("antiquelegacy:bronze_republic_scutum", "stripe_center", "border");
            case "wedge" -> item("antiquelegacy:iron_spatha");
            case "phalanx" -> item("antiquelegacy:iron_doru");
            case "advance" -> item("rebuildrome:aquila");
            case "follow" -> item("minecraft:lead");
            case "hold" -> item("antiquelegacy:gallea");
            case "patrol" -> item("minecraft:lantern");
            case "charge" -> item("antiquelegacy:iron_gladius");
            default -> item("minecraft:goat_horn");
        };
    }

    /** Red shield with yellow emblems, as the legion carries it. */
    private static ItemStack painted(String id, String... emblems) {
        ItemStack s = item(id);
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return s;
        s.set(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.RED);
        var layers = new net.minecraft.world.level.block.entity.BannerPatternLayers.Builder();
        var patterns = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN);
        for (String e : emblems)
            patterns.getHolder(ResourceLocation.withDefaultNamespace(e)).ifPresent(p -> layers.add(p, net.minecraft.world.item.DyeColor.YELLOW));
        s.set(net.minecraft.core.component.DataComponents.BANNER_PATTERNS, layers.build());
        return s;
    }

    private static ItemStack item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(ItemStack::new).orElse(new ItemStack(Items.SHIELD));
    }
}
