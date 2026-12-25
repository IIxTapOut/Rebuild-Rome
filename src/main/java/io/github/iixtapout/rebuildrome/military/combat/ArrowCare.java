package io.github.iixtapout.rebuildrome.military.combat;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.lang.reflect.Method;

/** Arrows of soldiers carry no item one could pick up, and the game cannot save such arrows: it writes an error for every one of them. They get an ordinary arrow. */
public final class ArrowCare {
    private ArrowCare() {}

    private static final Method SET = ObfuscationReflectionHelper.findMethod(AbstractArrow.class, "setPickupItemStack", ItemStack.class);

    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractArrow a) || !a.getPickupItemStackOrigin().isEmpty()) return;
        try {
            SET.invoke(a, new ItemStack(Items.ARROW));
        } catch (ReflectiveOperationException e) {
            io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.debug("An arrow keeps nothing: {}", e.toString());
        }
    }
}
