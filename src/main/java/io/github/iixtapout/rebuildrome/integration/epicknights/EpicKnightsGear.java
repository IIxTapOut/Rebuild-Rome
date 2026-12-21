package io.github.iixtapout.rebuildrome.integration.epicknights;

import com.magistuarmory.item.ArmorDecoration;
import io.github.iixtapout.rebuildrome.api.GearAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** Applies Epic Knights / Antique Legacy armour decorations through the mod's own API. */
public final class EpicKnightsGear implements GearAccess {
    public static GearAccess create() { return new EpicKnightsGear(); }

    @Override
    public boolean decorate(ItemStack armor, ItemStack decoration) {
        if (!(decoration.getItem() instanceof ArmorDecoration deco)) return false;
        // horse armour is no ArmorItem, but Epic Knights renders caparisons on it all the same
        boolean horse = armor.getItem() instanceof net.minecraft.world.item.AnimalArmorItem;
        if (!horse && !deco.isApplicableForDecoration(armor)) return false;
        boolean named = armor.has(DataComponents.CUSTOM_NAME);
        deco.decorate(armor, decoration);
        if (!named) armor.remove(DataComponents.CUSTOM_NAME);   // keep the item's own name ("Galea", not "Decorated Galea")
        return true;
    }
}
