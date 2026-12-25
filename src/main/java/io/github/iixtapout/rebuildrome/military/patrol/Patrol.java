package io.github.iixtapout.rebuildrome.military.patrol;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.life.Crowd;
import io.github.iixtapout.rebuildrome.life.WalkMap;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A few soldiers on their round through the streets of a town, two abreast and in step (docs/systeme/stadtleben.md). They walk
 * from one corner to the next, halt and look about, and fight whoever threatens the town; afterwards they fall in again.
 */
public final class Patrol {
    /** Blocks per tick; how far one may lag behind before he hurries. */
    private static final double PACE = 0.098, RIDE = 0.15, HURRY = 0.23;
    private static final double WATCH = 17;
    private static final int REST = 70;

    enum State { JOIN, MARCH, HALT, FIGHT }

    private final Crowd town;
    private final ServerLevel level;
    final List<Mob> men;
    final boolean mounted;
    private final Random rnd = new Random();
    private State state = State.JOIN;
    /** Where they come together. */
    private BlockPos rally;
    private int since, blocked;
    private List<double[]> way = List.of();
    private double head;
    private final List<Integer> been = new ArrayList<>();
    private WalkMap map;
    private double yaw;
    /** Blocks walked so far, for tests. */
    double walked;

    Patrol(Crowd town, List<Mob> men, boolean mounted) {
        this.town = town;
        this.level = town.level();
        this.men = new ArrayList<>(men);
        this.mounted = mounted;
        yaw = men.getFirst().getYRot();
    }

    State state() { return state; }

    private Mob leader() { return men.getFirst(); }

    /** Once per tick; false when it is no patrol any more. */
    boolean tick() {
        for (Mob m : men) if (!m.isAlive() || m.isRemoved()) gone.add(m);
        if (!gone.isEmpty()) { men.removeAll(gone); gone.clear(); }
        if (men.isEmpty()) return false;
        if (town.map() == null) return true;
        since++;
        if (map != town.map()) { map = town.map(); way = List.of(); if (state == State.MARCH) set(State.HALT); }
        if (state != State.FIGHT && state != State.JOIN && (level.getGameTime() + leader().getId()) % 10 == 0) {
            LivingEntity foe = foe();
            if (foe != null) fight(foe);
        }
        switch (state) {
            case JOIN -> { return join(); }
            case FIGHT -> { if (since % 20 == 0 && !fighting()) set(State.JOIN); }
            case HALT -> { stand(); if (since > REST && !setOut()) since = REST - 40; }
            case MARCH -> march();
        }
        return true;
    }

    private final List<Mob> gone = new ArrayList<>();

    private void set(State s) { state = s; since = 0; }

    // ------------------------------------------------------------------ the way

    /** The next corner to look at: in the streets, not too near, not where they come from, and where somebody can meet them. */
    private boolean setOut() {
        Entity body = March.body(leader());
        int from = town.column(body.getX(), body.getZ());
        if (from < 0) return false;
        if (!map.open(from % map.w, from / map.w)) from = nearest(from);
        if (from < 0) return false;
        int best = -1;
        double value = 0;
        for (int k = 0; k < 60; k++) {
            int c = rnd.nextInt(map.feet.length);
            int x = c % map.w, z = c / map.w;
            if (!map.open(x, z) || !map.open(x - 1, z) || !map.open(x + 1, z) || !map.open(x, z - 1) || !map.open(x, z + 1)) continue;
            double far = Math.hypot(x - from % map.w, z - from / map.w);
            if (far < 24 || far > 150) continue;
            double v = 1 + rnd.nextDouble() * 0.6 - Math.abs(far - 70) / 120;
            for (int i = 0; i < been.size(); i++) v -= Math.max(0, 1 - Math.hypot(x - been.get(i) % map.w, z - been.get(i) / map.w) / 45) * (i + 1) / been.size();
            double seen = Double.MAX_VALUE;
            for (ServerPlayer p : town.players()) seen = Math.min(seen, Math.hypot(p.getX() - town.place().x0() - x, p.getZ() - town.place().z0() - z));
            v -= Math.max(0, seen - 70) / 60;
            if (best < 0 || v > value) { best = c; value = v; }
        }
        if (best < 0) return false;
        byte[] field = town.way(best);
        if (map.length(field, from) < 8) return false;
        way = trace(map, field, from, mounted ? 1.4 : 0.95);
        if (way.size() < 12) return false;
        been.add(best);
        if (been.size() > 4) been.removeFirst();
        head = 0;
        blocked = 0;
        men.forEach(March::take);
        set(State.MARCH);
        return true;
    }

    private int nearest(int from) {
        int x = from % map.w, z = from / map.w;
        for (int r = 1; r < 8; r++) for (int b = -r; b <= r; b++) for (int a = -r; a <= r; a++)
            if (Math.max(Math.abs(a), Math.abs(b)) == r && map.open(x + a, z + b)) return (z + b) * map.w + x + a;
        return -1;
    }

    /** The way along a field as points half a block apart: straight across squares, round at the corners. */
    static List<double[]> trace(WalkMap map, byte[] field, int from, double half) {
        List<double[]> corners = new ArrayList<>();
        List<Integer> path = new ArrayList<>();
        for (int at = from; ; at = map.towards(field, at)) {
            path.add(at);
            if (field[at] == WalkMap.GOAL || path.size() > 700) break;
        }
        int i = 0;
        corners.add(mid(map, path.getFirst()));
        while (i < path.size() - 1) {                                    // as far as one sees with room on both sides
            int far = i + 1;
            for (int k = i + 2; k < path.size() && k - i < 64; k++) if (map.wide(mid(map, path.get(i)), mid(map, path.get(k)), half)) far = k; else if (k - far > 6) break;
            corners.add(mid(map, path.get(far)));
            i = far;
        }
        List<double[]> out = new ArrayList<>();
        for (int k = 1; k < corners.size(); k++) {
            double[] a = corners.get(k - 1), b = corners.get(k);
            int n = Math.max(1, (int) Math.round(Math.hypot(b[0] - a[0], b[1] - a[1]) * 2));
            for (int s = 0; s < n; s++) out.add(new double[]{a[0] + (b[0] - a[0]) * s / n, a[1] + (b[1] - a[1]) * s / n});
        }
        out.add(corners.getLast());
        for (int pass = 0; pass < 3; pass++) for (int k = 2; k < out.size() - 2; k++) {
            double x = (out.get(k - 2)[0] + out.get(k - 1)[0] + out.get(k + 1)[0] + out.get(k + 2)[0]) / 4, z = (out.get(k - 2)[1] + out.get(k - 1)[1] + out.get(k + 1)[1] + out.get(k + 2)[1]) / 4;
            if (map.open(Mth.floor(x), Mth.floor(z))) out.set(k, new double[]{x, z});
        }
        return out;
    }

    private static double[] mid(WalkMap map, int c) { return new double[]{c % map.w + 0.5, c / map.w + 0.5}; }

    /** {x, z, dx, dz} on the map at a distance along the way; before its start in a straight line back. */
    private double[] at(double s) {
        double k = Math.clamp(s * 2, 0, way.size() - 1.001);
        int i = (int) k;
        double[] a = way.get(i), b = way.get(i + 1);
        double f = k - i, dx = b[0] - a[0], dz = b[1] - a[1], l = Math.max(1e-6, Math.hypot(dx, dz));
        double back = Math.min(0, s);
        return new double[]{a[0] + dx * f + dx / l * back, a[1] + dz * f + dz / l * back, dx / l, dz / l};
    }

    // ------------------------------------------------------------------ on the march

    /** Place in the column: the first one leads alone if they are an odd number. */
    private double[] file(int i) {
        double gap = mounted ? 3.1 : 1.55, half = mounted ? 0.95 : 0.55;
        if (men.size() % 2 == 1) { if (i == 0) return new double[]{0, 0}; i--; return new double[]{-gap * (i / 2 + 1), i % 2 == 0 ? half : -half}; }
        return new double[]{-gap * (i / 2), i % 2 == 0 ? half : -half};
    }

    private void march() {
        double end = (way.size() - 1) * 0.5, pace = mounted ? RIDE : PACE;
        if (inTheWay() && blocked < 80) blocked++;
        else {
            double step = Math.min(pace, Math.max(0.02, (end - head) * 0.12));
            double lag = 0;
            for (int i = 0; i < men.size(); i++) { double[] t = slot(i); Entity b = March.body(men.get(i)); lag = Math.max(lag, Math.hypot(t[0] - b.getX(), t[1] - b.getZ())); }
            if (lag > 2.5) step *= lag > 5 ? 0 : 0.5;                    // he who is behind may catch up
            head += step;
            walked += step;
            if (blocked > 0) blocked--;
        }
        for (int i = 0; i < men.size(); i++) follow(men.get(i), slot(i), HURRY);
        if (head >= end - 0.05 || since > 2400) set(State.HALT);
    }

    /** Where somebody belongs now: {x, z, yaw}, world coordinates. */
    private double[] slot(int i) {
        double[] f = file(i), q = at(head + f[0]);
        double side = f[1];
        for (int k = 0; k < 3 && !map.open(Mth.floor(q[0] - q[3] * side), Mth.floor(q[1] + q[2] * side)); k++) side = k == 1 ? 0 : side * 0.5;       // narrow: they close up
        return new double[]{town.place().x0() + q[0] - q[3] * side, town.place().z0() + q[1] + q[2] * side, Math.toDegrees(Math.atan2(-q[2], q[3]))};
    }

    private void follow(Mob m, double[] to, double most) {
        Entity b = March.body(m);
        double dx = to[0] - b.getX(), dz = to[1] - b.getZ(), far = Math.hypot(dx, dz), step = Math.min(far, most);
        if (far < 1e-3) { turn(m, b, (float) to[2]); return; }
        double x = b.getX() + dx / far * step, z = b.getZ() + dz / far * step, y = b.getY();
        int c = town.column(x, z);
        if (c >= 0 && !Float.isNaN(map.feet[c])) y += Mth.clamp(map.feet[c] - y, -0.25, 0.25);
        b.setPos(x, y, z);
        turn(m, b, far > 0.6 ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : (float) to[2]);
    }

    private static void turn(Mob m, Entity b, float to) {
        float now = b.getYRot(), yaw = now + Mth.clamp(Mth.wrapDegrees(to - now), -14, 14);
        for (Entity e : b == m ? new Entity[]{m} : new Entity[]{b, m}) {
            e.setYRot(yaw);
            ((Mob) e).setYBodyRot(yaw);
            e.setYHeadRot(yaw);
        }
    }

    /** They look about: each to his side. */
    private void stand() {
        if (since == 1) yaw = way.size() > 2 ? Math.toDegrees(Math.atan2(-at(1e9)[2], at(1e9)[3])) : March.body(leader()).getYRot();
        for (int i = 0; i < men.size(); i++) {
            Mob m = men.get(i);
            if (!March.is(m)) continue;
            double side = file(i)[1];
            float look = (float) yaw + (side > 0 ? 55 : side < 0 ? -55 : 0) + Mth.sin((since + i * 40) * 0.05f) * 18;
            m.setYHeadRot(m.getYHeadRot() + Mth.clamp(Mth.wrapDegrees(look - m.getYHeadRot()), -5, 5));
        }
    }

    /** Somebody stands right before them. */
    private boolean inTheWay() {
        double[] q = at(head + 1.3);
        double x = town.place().x0() + q[0], z = town.place().z0() + q[1];
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && Math.hypot(p.getX() - x, p.getZ() - z) < 1.1 && Math.abs(p.getY() - leader().getY()) < 2) return true;
        return false;
    }

    // ------------------------------------------------------------------ danger

    private LivingEntity foe() {
        Mob l = leader();
        LivingEntity best = null;
        double near = WATCH * WATCH;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(l.blockPosition()).inflate(WATCH, 6, WATCH), e -> e.isAlive() && !men.contains(e) && FormationService.hostile(l, e))) {
            double d = e.distanceToSqr(l);
            if (d < near && l.hasLineOfSight(e)) { near = d; best = e; }
        }
        return best;
    }

    /** They break step and fight; their post is where they stand now. */
    void fight(LivingEntity foe) {
        BlockPos here = leader().blockPosition();
        io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.debug("[Patrol] {} men at {} against {}", men.size(), here.toShortString(), foe == null ? "somebody" : foe.getType().toShortString() + " " + foe.getName().getString() + " at " + foe.blockPosition().toShortString());
        for (Mob m : men) {
            March.free(m);
            Integrations.units().holdPosition(m, here);
            if (foe != null) m.setTarget(foe);
        }
        set(State.FIGHT);
    }

    private boolean fighting() {
        if (since < 60) return true;
        for (Mob m : men) if (Integrations.units().inCombat(m)) { since = 40; return true; }
        LivingEntity foe = foe();
        if (foe == null) return false;
        men.forEach(m -> { if (m.getTarget() == null) m.setTarget(foe); });
        since = 40;
        return true;
    }

    /** At the beginning and after a fight they come together, each on his own feet, in a street near their leader. Who does not get there is taken up by another patrol. */
    private boolean join() {
        if (since == 1) {
            Entity l = March.body(leader());
            int c = town.column(l.getX(), l.getZ());
            if (c < 0) return false;
            if (!map.open(c % map.w, c / map.w)) c = nearest(c);
            if (c < 0) return false;
            rally = new BlockPos(town.place().x0() + c % map.w, Mth.floor(map.feet[c] + 0.01), town.place().z0() + c / map.w);
        }
        if (since % 100 == 1) for (Mob m : men) { March.free(m); Integrations.units().holdPosition(m, rally); }
        if (since % 20 != 0) return true;
        if (since < 700 && !men.stream().allMatch(this::here)) return true;
        List<Mob> lost = men.stream().filter(m -> !here(m)).toList();
        men.removeAll(lost);
        lost.forEach(Patrols::forget);
        if (men.isEmpty()) return false;
        way = List.of();
        men.forEach(March::take);
        set(State.HALT);
        return true;
    }

    /** At the meeting place, with nothing between him and it. */
    private boolean here(Mob m) {
        Entity b = March.body(m);
        double x = b.getX() - town.place().x0(), z = b.getZ() - town.place().z0(), rx = rally.getX() - town.place().x0() + 0.5, rz = rally.getZ() - town.place().z0() + 0.5;
        return Math.hypot(x - rx, z - rz) < 6 && Math.abs(b.getY() - rally.getY()) < 2 && (Math.hypot(x - rx, z - rz) < 1 || map.straight(x, z, rx, rz));
    }

    /** Everybody is his own master again. */
    void dismiss() {
        for (Mob m : men) {
            if (!m.isAlive()) continue;
            March.free(m);
            Integrations.units().holdPosition(m, Duty.kind(m).equals(Duty.STREETS) ? m.blockPosition() : Duty.post(m));
        }
        men.clear();
    }
}
