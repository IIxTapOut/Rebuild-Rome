package io.github.iixtapout.rebuildrome.life;

import java.util.ArrayList;
import java.util.List;

/** A place where something is done: a seat on a bench, the rim of a fountain, the front of a stall. Drawn into the blueprints (tools/roma/squares.py). */
public final class Spot {
    public enum Kind {
        SIT(1), WATER(1), VIEW(1), SELL(1), BUY(1), PRAY(1), PLAY(5), TALK(4);
        final int room;
        Kind(int room) { this.room = room; }
    }

    public final Kind kind;
    /** Where the feet are (a seat: the block one sits on), world coordinates. */
    public final double x, y, z;
    public final float yaw;
    /** Column of the map one walks to first. */
    public final int access;
    final List<Townsman> people = new ArrayList<>();
    /** Citizens of the colony who are here; whoever is not heard of any more has left. */
    static final class Guest { final Spot spot; final int slot; long until; Guest(Spot spot, int slot, long until) { this.spot = spot; this.slot = slot; this.until = until; } }
    final List<Guest> guests = new ArrayList<>();

    Spot(Kind kind, double x, double y, double z, float yaw, int access) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.access = access;
    }

    public boolean free(long now) { return people.size() < kind.room && !visited(now); }

    /** A citizen of the colony is here or on his way. */
    public boolean visited() { return !guests.isEmpty(); }

    boolean visited(long now) {
        if (!guests.isEmpty()) guests.removeIf(g -> g.until < now);
        return !guests.isEmpty();
    }

    /** A place for one more citizen, null if there is none: he shares only a chat, and not with our own people. */
    Guest welcome(long now) {
        if (!people.isEmpty() || visited(now) && (kind != Kind.TALK || guests.size() >= 3)) return null;
        int slot = 0;
        while (taken(slot)) slot++;
        Guest g = new Guest(this, slot, now + 100);
        guests.add(g);
        return g;
    }

    private boolean taken(int slot) { for (Guest g : guests) if (g.slot == slot) return true; return false; }

    /** Place of the {@code k}-th of {@code n} people who stand here together: {x, z, yaw}. */
    double[] circle(int k, int n) {
        if (kind != Kind.TALK) return new double[]{x, z, yaw};
        double r = n < 2 ? 0 : n == 2 ? 0.62 : 0.85, a = Math.toRadians(yaw + 90 + 360.0 * k / Math.max(1, n));
        return new double[]{x - Math.sin(a) * r, z + Math.cos(a) * r, Math.toDegrees(a) + 180};
    }
}
