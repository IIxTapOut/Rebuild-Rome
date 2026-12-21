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
            case "testudo" -> item("antiquelegacy:bronze_imperial_scutum");
            case "shieldwall" -> item("antiquelegacy:bronze_republic_scutum");
            case "phalanx" -> item("antiquelegacy:iron_doru");
            case "advance" -> item("rebuildrome:aquila");
            case "follow" -> item("minecraft:lead");
            case "hold" -> item("antiquelegacy:gallea");
            case "charge" -> item("antiquelegacy:iron_gladius");
            default -> item("minecraft:goat_horn");
        };
    }

    private static ItemStack item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(ItemStack::new).orElse(new ItemStack(Items.SHIELD));
    }
}
