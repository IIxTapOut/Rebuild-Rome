package io.github.iixtapout.rebuildrome.settlement.gen;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;

/**
 * What everybody knows of the realms from the beginning: a name and a rough region on the map. The region lies around a point some way
 * off the capital, a different way in every world, so the map does not give away where the king sits; that is told in the first village
 * of his people. Pure geometry: nothing here looks at the world.
 */
public final class RealmMap {
    private RealmMap() {}

    /** How far the middle of a region lies from the capital. */
    static final int LEAST_OFF = 300, MOST_OFF = 650;
    /** Reach of a region where no other realm is in the way: about as far as a people's villages stand close together. */
    static final int RADIUS = 1550;
    /** Rome is a city and its fields; what lies around belongs to others. */
    static final int ROME = 900;
    /** Half the no man's land between two realms. */
    static final int GAP = 40;
    private static final int RAYS = 72;

    /** A region: its middle and its outline, counter-clockwise as seen on the map. */
    public record Region(String culture, int x, int z, int[] xs, int[] zs) {
        public boolean contains(double px, double pz) {
            boolean in = false;
            for (int i = 0, j = xs.length - 1; i < xs.length; j = i++)
                if (zs[i] > pz != zs[j] > pz && px < (double) (xs[j] - xs[i]) * (pz - zs[i]) / (zs[j] - zs[i]) + xs[i]) in = !in;
            return in;
        }
    }

    public static List<Region> of(Collection<Realms.Seat> seats, long seed) {
        List<double[]> middles = new ArrayList<>();
        for (Realms.Seat s : seats) {
            Random r = random(s, seed);
            double a = r.nextDouble() * Math.PI * 2, off = LEAST_OFF + r.nextDouble() * (MOST_OFF - LEAST_OFF);
            middles.add(new double[]{s.x() + Math.cos(a) * off, s.z() + Math.sin(a) * off});
        }
        List<Region> out = new ArrayList<>();
        int n = 0;
        for (Realms.Seat s : seats) {
            double[] m = middles.get(n++);
            Random r = random(s, ~seed);
            double p2 = r.nextDouble() * 7, p3 = r.nextDouble() * 7, p5 = r.nextDouble() * 7;
            int[] xs = new int[RAYS], zs = new int[RAYS];
            for (int i = 0; i < RAYS; i++) {
                double a = -Math.PI * 2 * i / RAYS, dx = Math.cos(a), dz = Math.sin(a);
                double reach = (s.culture().equals("roman") ? ROME : RADIUS) * (1 + 0.10 * Math.sin(2 * a + p2) + 0.07 * Math.sin(3 * a + p3) + 0.04 * Math.sin(5 * a + p5));
                for (double[] o : middles) {                                  // half way to the neighbour is the border
                    double ox = o[0] - m[0], oz = o[1] - m[1], towards = ox * dx + oz * dz;
                    if (o != m && towards > 0) reach = Math.min(reach, (ox * ox + oz * oz) / (2 * towards) - GAP);
                }
                xs[i] = (int) Math.round(m[0] + dx * reach);
                zs[i] = (int) Math.round(m[1] + dz * reach);
            }
            out.add(new Region(s.culture(), (int) Math.round(m[0]), (int) Math.round(m[1]), xs, zs));
        }
        return out;
    }

    /** Same world, same people, same region. */
    private static Random random(Realms.Seat s, long seed) {
        Random r = new Random(seed * 31 + s.culture().hashCode() * 0x9E3779B97F4A7C15L);
        r.nextInt();
        return r;
    }
}
