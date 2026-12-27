package io.github.iixtapout.rebuildrome.military;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.people.People;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The soldiers of a realm serve their king: a click does not open the hiring screen every unowned recruit would show. Men of one's own
 * are raised in the barracks, auxiliaries come from friendly towns (docs/systeme/militaer.md).
 */
public final class NotForHire {
    private NotForHire() {}

    /** Somebody else's soldier, armed by this mod and without a master who could be a player. */
    public static boolean is(Entity e) {
        return e instanceof Mob m && m.getPersistentData().contains(UnitOutfitter.UNIT_KEY) && !Integrations.units().owned(m);
    }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Entity e = event.getTarget();
        if (event.isCanceled() || event.getLevel().isClientSide || !is(e)) return;
        if (event.getHand() == InteractionHand.MAIN_HAND)
            event.getEntity().displayClientMessage(Component.translatable(People.of(e).equals("roman") ? "rebuildrome.unit.serves.rome" : "rebuildrome.unit.serves").withStyle(ChatFormatting.GRAY), true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
