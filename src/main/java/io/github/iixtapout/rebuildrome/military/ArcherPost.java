package io.github.iixtapout.rebuildrome.military;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The player's archers and skirmishers on "hold" may step back from a man at their throat, but only a few paces: then they stand
 * and shoot. Left to themselves they run across half the field and do not shoot while they run.
 */
public final class ArcherPost {
    /** Blocks from the post they may give way. */
    public static final double LEASH = 5;

    private ArcherPost() {}

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob m) || m.level().isClientSide || m.getTarget() == null) return;
        String type = UnitOutfitter.type(m);
        if (!"archer".equals(type) && !"skirmisher".equals(type) || m.isPassenger()) return;
        var units = Integrations.units();
        if (!units.owned(m) || units.following(m) || FormationService.of(m) != null) return;
        Vec3 post = units.post(m);
        if (post == null) return;
        double was = Math.hypot(m.xo - post.x, m.zo - post.z), is = Math.hypot(m.getX() - post.x, m.getZ() - post.z);
        if (is <= LEASH || is <= was) return;                          // near enough, or on his way back
        units.stand(m);
        m.setPos(m.xo, m.getY(), m.zo);
    }
}
