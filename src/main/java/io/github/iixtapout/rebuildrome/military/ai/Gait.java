package io.github.iixtapout.rebuildrome.military.ai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Makes a creature move at a wanted speed in blocks per tick. Speed modifiers alone do not: ground speed grows with their
 * square, and breeds, effects and other mods add their share – so the gain follows what it really did in the last ticks.
 */
public final class Gait {
    private double gain, speed;
    private Vec3 last;

    public Gait(double gain) {
        this.gain = gain;
    }

    /** Call once per tick with the creature that walks (the horse, not the rider). */
    public double track(Mob mover) {
        speed = last == null ? 0 : Math.hypot(mover.getX() - last.x, mover.getZ() - last.z);
        last = mover.position();
        return speed;
    }

    public double speed() { return speed; }

    /** Speed modifier for navigation or move control. */
    public double modifier(Mob mover, double pace) {
        double at = Math.max(0.05, mover.getAttributeValue(Attributes.MOVEMENT_SPEED));
        if (speed > 0.25 * pace && speed > 0.03 && mover.onGround())
            gain = Math.max(0.2, Math.min(1.6, gain * Math.max(0.92, Math.min(1.04, Math.sqrt(pace / speed)))));
        return Math.sqrt(pace * 0.454) / at * gain;
    }
}
