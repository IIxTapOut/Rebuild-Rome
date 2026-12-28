package io.github.iixtapout.rebuildrome.client.stage;

import io.github.iixtapout.rebuildrome.sea.Seaways;
import io.github.iixtapout.rebuildrome.sea.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Whoever stands on the deck sails along with the ship and can walk about on it. */
public final class ShipDeck {
    private ShipDeck() {}

    /** @param was where the ship was before this tick, {@code yaw} how she lay */
    public static void carry(ShipEntity ship, Vec3 was, float yaw) {
        LocalPlayer p = Minecraft.getInstance().player;
        Seaways.Hull h = ship.hull();
        if (p == null || h == null || p.isPassenger() || p.isSpectator() || p.getAbilities().flying || p.isInWater()) return;
        double a = Math.toRadians(yaw), c = Math.cos(a), s = Math.sin(a), dx = p.getX() - was.x, dz = p.getZ() - was.z, x = dx * c + dz * s, z = -dx * s + dz * c;
        if (Math.abs(z) > h.length() * 0.48 || Math.abs(x) > h.half(z) + 0.1) return;
        double over = p.getY() - (ShipEntity.WATER + h.deck(z));
        if (over < -0.6 || over > 1.7) return;
        Vec3 to = ship.place(x, 0, z, ship.getYRot());
        p.setPos(to.x, Math.max(p.getY(), ShipEntity.WATER + h.deck(z)), to.z);
        p.setYRot(p.getYRot() + Mth.wrapDegrees(ship.getYRot() - yaw));
    }
}
