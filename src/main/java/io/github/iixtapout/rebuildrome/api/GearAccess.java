package io.github.iixtapout.rebuildrome.api;

import net.minecraft.world.item.ItemStack;

/** Armour decorations (crests, plumes, cloaks, caparisons) of Epic Knights; without it nothing happens. */
public interface GearAccess {
    /** Puts the decoration onto the armour piece; false if it does not fit or no decoration mod is present. */
    boolean decorate(ItemStack armor, ItemStack decoration);

    GearAccess NONE = (armor, decoration) -> false;
}
