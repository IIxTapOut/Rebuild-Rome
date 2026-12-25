package io.github.iixtapout.rebuildrome.rome.race;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * One race of quadrigas, seven laps, as arithmetic: no world, no entities. The show moves its chariots by it, and the bookmaker lets it run
 * through beforehand to know the chances. Inside the way is shorter but the turn sharper; the whip makes fast and tired.
 */
public final class Race {
    public static final int STABLES = 4, CARS = 8;
    /** Side by side they need so much room, one behind the other so much. */
    static final double WIDE = 2.45, LONG = 5.2;

    /** What a player does with the reins, −1 to 1. */
    public static final class Reins { public double steer, whip; }

    public static final class Car {
        public final int stable, number;
        /** Blocks per tick on the straight, grip in the turns, how he drives. */
        final double top, grip, nerve;
        public int lap, leg;
        public double share, r, v, breath = 1;
        /** Ticks since the crash, 0 = he drives. */
        public int down;
        public int place = -1, time = -1;
        public Reins reins;
        double lane;
        int whip, plan;
        /** Which way the wheels point beside the track. */
        public double drift;
        boolean brushed;

        Car(int stable, int number, double top, double grip, double nerve) { this.stable = stable; this.number = number; this.top = top; this.grip = grip; this.nerve = nerve; }

        /** Blocks since the start, on the middle lane. */
        public double way() { return lap * Track.LAP + Track.way(leg, share); }
        public boolean driving() { return down == 0 && place < 0; }
        /** Fastest he gets round this turn without sliding. */
        double hold() { return grip * Math.sqrt(r); }
        public double speed() { return v; }
    }

    /** What has happened since it was last asked: a crash, a new leader, a lap, somebody home. */
    public enum News { CRASH, LEAD, LAP, HOME }

    public final List<Car> cars = new ArrayList<>();
    public final List<Car> home = new ArrayList<>();
    public final List<News> news = new ArrayList<>();
    private final Random rnd;
    public int age;
    private Car leader;
    private int laps;

    /** @param form how good the eight are today, about 0.9 to 1.1 */
    public Race(double[] form, long seed) {
        rnd = new Random(seed);
        for (int i = 0; i < CARS; i++) {
            double f = form[i] * (1 + rnd.nextGaussian() * 0.006);
            Car c = new Car(i % STABLES, i, 0.80 * f, 0.262 * (1 + (f - 1) * 0.6), 0.3 + rnd.nextDouble() * 0.7);
            // three abreast on the south side, a length behind each other
            c.leg = 0;
            int slot = (i * 3 + (int) Math.floorMod(seed, 8L)) % CARS;
            c.share = (62 - slot / 3 * 6.5 - Track.WEST) / Track.STRAIGHT;
            c.r = c.lane = 6.1 + slot % 3 * 2.75;
            cars.add(c);
        }
    }

    /** Form of the day of all eight. */
    public static double[] form(long day) {
        Random r = new Random(day * 0x5DEECE66DL + 11);
        double[] f = new double[CARS], house = new double[STABLES];
        for (int s = 0; s < STABLES; s++) house[s] = r.nextGaussian() * 0.009;
        for (int i = 0; i < CARS; i++) f[i] = 1 + Math.clamp(house[i % STABLES] + r.nextGaussian() * 0.012, -0.04, 0.04);
        return f;
    }

    /** Share of races each stable wins, out of {@code n} runs. */
    public static double[] chances(double[] form, long seed, int n) {
        double[] w = new double[STABLES];
        for (int k = 0; k < n; k++) {
            Race r = new Race(form, seed + 7919L * k + 1);
            while (r.home.isEmpty() && r.age < 9000 && r.cars.stream().anyMatch(Car::driving)) r.tick();
            if (!r.home.isEmpty()) w[r.home.getFirst().stable]++;
        }
        for (int s = 0; s < STABLES; s++) w[s] = (w[s] + 0.5) / (n + 2);
        return w;
    }

    public boolean over() { return cars.stream().noneMatch(Car::driving); }

    public void tick() {
        age++;
        for (Car c : cars) {
            if (c.down > 0) { c.down++; c.v = Math.max(0, c.v - 0.035); if (c.v > 0) move(c, c.v); continue; }
            if (c.place >= 0) { c.v = Math.max(0.3, c.v - 0.006); c.r += Math.clamp(c.lane - c.r, -0.03, 0.03); move(c, c.v); continue; }
            drive(c);
        }
        touch();
        List<Car> order = order();
        if (!order.isEmpty()) {
            Car first = order.getFirst();
            if (first != leader) { if (leader != null && age > 200) news.add(News.LEAD); leader = first; }
            if (first.lap > laps) { laps = first.lap; news.add(News.LAP); }
        }
    }

    /** Those who still drive, the first in front. */
    public List<Car> order() { return cars.stream().filter(Car::driving).sorted(Comparator.comparingDouble(Car::way).reversed()).toList(); }

    private void drive(Car c) {
        double left = (1 - c.share) * Track.length(c.leg, c.r);           // to the end of this leg
        boolean turn = c.leg % 2 == 1;
        double want;
        if (c.reins != null) {
            c.r -= c.reins.steer * 0.085;
            boolean whip = c.reins.whip > 0.1 && c.breath > 0.02;
            want = c.top * 1.025 * (whip ? 1.15 : c.reins.whip < -0.1 ? 0.62 : c.breath < 0.05 ? 0.9 : 1);
            c.breath = Math.clamp(c.breath + (whip ? -0.0042 : 0.0024), 0, 1);
            if (turn && c.v > c.hold() * 1.04) {                          // it carries him outwards
                double over = c.v / c.hold() - 1.04;
                c.r += over * 0.55;
                c.drift = Math.min(1, over * 5);
                c.v -= 0.004 + over * 0.02;
                if (over > 0.24 && rnd.nextDouble() < (over - 0.24) * 0.12) { crash(c); return; }
            } else c.drift *= 0.85;
            if (c.r > Track.OUTER) { c.r = Track.OUTER; if (c.v > 0.7 && c.drift > 0.45 && rnd.nextDouble() < 0.05) { crash(c); return; } c.v *= 0.985; }
            if (c.r < Track.INNER) { c.r = Track.INNER; c.v *= 0.99; }
        } else {
            steer(c, turn, left);
            want = c.top * (c.whip > 0 ? 1.09 : 1);
            if (c.whip > 0) { c.whip--; c.breath -= 0.0045; } else c.breath = Math.min(1, c.breath + 0.0024);
            double hold = c.hold() * (1.0 + 0.05 * c.nerve);
            if (turn) want = Math.min(want, hold);
            else if (left < (c.v * c.v - hold * hold) / (2 * 0.0115)) want = Math.min(want, hold);                   // brakes in time for the post
            Car front = ahead(c, 9);
            if (front != null) want = Math.min(want, Math.max(front.v * 0.995, gap(c, front) > 6.5 ? want : 0));
            if (!order().isEmpty()) want *= 1 + Math.clamp((order().getFirst().way() - c.way()) / Track.LAP * 0.12, 0, 0.045);           // who is behind takes more risks
            if (turn && c.v > c.hold() && rnd.nextDouble() < 0.00022 * (0.6 + c.nerve)) { crash(c); return; }
            c.drift = turn ? Math.min(0.5, Math.max(0, c.v / c.hold() - 0.95) * 4) : c.drift * 0.85;
        }
        c.v += Math.clamp(want - c.v, -0.0115, 0.0052);
        c.v = Math.max(0, c.v);
        move(c, c.v);
    }

    /** The others choose a lane: inside when it is free, outside to pass somebody. */
    private void steer(Car c, boolean turn, double left) {
        if (--c.plan <= 0) {
            c.plan = 12 + rnd.nextInt(14);
            Car front = ahead(c, 16);
            double best = c.r, most = -99;
            for (double lane = 6.1; lane <= Track.OUTER; lane += 1.3) {
                double worth = -(lane - 6) * (turn || left < 26 ? 0.16 : 0.09) * (1.2 - 0.3 * c.nerve) - Math.abs(lane - c.r) * 0.12;
                for (Car o : cars) {
                    if (o == c || o.place >= 0 || o.down > 160) continue;
                    double g = gap(c, o), side = Math.abs(o.r - lane);
                    if (side > WIDE) continue;
                    if (Math.abs(g) < LONG) worth -= 5;                   // somebody is there
                    else if (g > 0 && g < 18 && (o.v < c.top * 1.01 || o.down > 0)) worth -= (18 - g) * (o.down > 0 ? 0.5 : 0.07);
                }
                if (worth > most) { most = worth; best = lane; }
            }
            c.lane = best;
            boolean straight = !turn && left > 45;
            if (c.whip == 0 && c.breath > 0.55 && straight && (front != null || rnd.nextDouble() < 0.12 + 0.25 * c.nerve || c.lap == Track.LAPS - 1 && c.breath > 0.2)) c.whip = 45 + rnd.nextInt(50);
        }
        c.r += Math.clamp(c.lane - c.r, -0.05, 0.05);
    }

    /** Blocks another is in front of him, negative behind; round the track. */
    static double gap(Car c, Car o) {
        double d = Track.way(o.leg, o.share) - Track.way(c.leg, c.share);
        return d > Track.LAP / 2 ? d - Track.LAP : d < -Track.LAP / 2 ? d + Track.LAP : d;
    }

    private Car ahead(Car c, double far) {
        Car best = null;
        for (Car o : cars) {
            if (o == c || o.place >= 0 || o.down > 160 || Math.abs(o.r - c.r) > WIDE * 0.92) continue;
            double g = gap(c, o);
            if (g > 0 && g < far && (best == null || g < gap(c, best))) best = o;
        }
        return best;
    }

    /** Wheel against wheel: they push each other aside, and now and then one breaks. */
    private void touch() {
        for (int i = 0; i < cars.size(); i++) for (int k = i + 1; k < cars.size(); k++) {
            Car a = cars.get(i), b = cars.get(k);
            if (a.place >= 0 || b.place >= 0 || a.down > 160 || b.down > 160) continue;
            double g = Math.abs(gap(a, b)), s = Math.abs(a.r - b.r);
            if (g > LONG * 0.85 || s > WIDE * 0.94) continue;
            double push = (WIDE * 0.94 - s) * 0.12;
            Car in = a.r < b.r ? a : b, out = in == a ? b : a;
            in.r = Math.max(Track.INNER, in.r - push);
            out.r = Math.min(Track.OUTER, out.r + push);
            boolean wreck = a.down > 0 || b.down > 0;
            double hard = Math.abs(a.v - b.v);
            if (s < WIDE * 0.7 && rnd.nextDouble() < (wreck ? 0.05 : 0.0008 + hard * 0.012)) {
                Car c = a.down > 0 ? b : b.down > 0 ? a : rnd.nextBoolean() ? a : b;
                if (c.reins == null || wreck || hard > 0.12) crash(c);
            } else if (wreck) (a.down > 0 ? b : a).v *= 0.9;
        }
    }

    private void crash(Car c) {
        if (c.down > 0 || cars.stream().filter(Car::driving).count() <= 3) return;          // some must come home
        c.down = 1;
        news.add(News.CRASH);
    }

    private void move(Car c, double by) {
        double before = c.leg == 0 ? c.share : -1;
        c.share += by / Track.length(c.leg, c.r);
        if (before >= 0 && before < Track.LINE_SHARE && c.share >= Track.LINE_SHARE && c.lap >= Track.LAPS && c.place < 0 && c.down == 0) {
            c.place = home.size();
            c.time = age;
            c.lane = 8.6;
            home.add(c);
            news.add(News.HOME);
        }
        while (c.share >= 1) {
            double rest = (c.share - 1) * Track.length(c.leg, c.r);
            c.leg = (c.leg + 1) % 4;
            if (c.leg == 0) c.lap++;
            c.share = rest / Track.length(c.leg, c.r);
        }
    }
}
