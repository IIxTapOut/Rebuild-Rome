package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.tactics.BattleMind.Act;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The leader inside a formation: carries out {@link BattleMind} while the formation is in mode ATTACK, turns an advance into
 * an attack when the enemy is there, and closes the roof under arrows. A formation that was told to hold never leaves its place.
 */
final class FormationMind {
    private FormationMind() {}

    private static final double SIGHT = 32, LEASH = 44, WAKE = 11;

    /** An enemy as seen from the block. */
    private record Foe(LivingEntity e, double distance, boolean shoots, boolean spear, Formation in) {}

    static void tick(ServerLevel level, Formation f, List<Mob> men, long now) {
        if (now % 5 != 0) return;
        roof(level, f, men, now);
        if (f.mode == Formation.Mode.MARCH && f.owner != null && now % 10 == 0) {
            Foe near = nearest(scan(level, f, men, 20));
            if (near != null && near.distance < (f.mounted ? 18 : WAKE)) engage(f, now, f.targetX, f.targetY, f.targetZ, true);
        }
        if (f.mode != Formation.Mode.ATTACK) return;

        List<Foe> foes = scan(level, f, men, SIGHT);
        if (f.owner != null) foes.removeIf(x -> Math.hypot(x.e.getX() - f.homeX, x.e.getZ() - f.homeZ) > LEASH);
        // a wall, a river bank or a cliff in the way: never stand in front of it until everybody has caught up
        boolean stuck = f.act == Act.RETREAT && now - f.actSince > 60 && now - f.movedAt > 15;
        if (f.act == Act.RETREAT && !f.homeward && (stuck || Math.hypot(f.targetX - f.x, f.targetZ - f.z) < 1.5)) {       // out of the ring: now to the commander
            f.homeward = true;
            if (Math.hypot(f.rallyX - f.x, f.rallyZ - f.z) > 9) { go(level, f, f.rallyX, f.rallyZ); f.pathAt = 0; f.straight = false; }
            else if (stuck) { f.targetX = f.x; f.targetZ = f.z; }      // nowhere to go to: turn round and stand
        } else if (stuck && f.straight) {
            f.straight = false;                                        // straight home does not work: look for a way round
            f.pathAt = 0;
        }
        BattleMind.View v = view(f, men, foes, now);
        boolean cutOff = f.act == Act.RETREAT;
        Act next = BattleMind.next(f.act, v, (int) (now - f.actSince), now < f.steadyUntil || f.owner == null && (f.retreats > 0 || FieldCommand.leads(level, f)));
        if (next != f.act) begin(level, f, men, foes, next, now);
        switch (f.act) {
            case CLOSE -> { if (now % 10 == 0) aim(level, f, foes); }
            case SEEK -> {
                if (foes.isEmpty()) {
                    f.path = List.of();
                    if (f.calmSince == 0) f.calmSince = now;
                    // nobody left: go on to where they were sent, or stand there; a wedge stays on the watch
                    if (now - f.calmSince > 60) {
                        if (f.resume) f.march(f.resumeX, f.resumeY, f.resumeZ);
                        else if (f.tactic != Tactic.WEDGE || f.owner == null) f.hold();
                        f.resume = false;
                    }
                }
            }
            case REST, REFORM, CLASH -> { f.targetX = f.x; f.targetZ = f.z; }
            default -> { }
        }
        if (!foes.isEmpty()) f.calmSince = 0;
        if (cutOff && f.act == Act.REST) tell(level, f, "rallied");
    }

    /** At the point of an advance: into the enemy if there is one, otherwise the men stand there. */
    static void arrived(ServerLevel level, Formation f, List<Mob> men, long now) {
        double x = f.targetX, y = f.targetY, z = f.targetZ;
        if (f.owner != null && (f.tactic == Tactic.WEDGE || !scan(level, f, men, 26).isEmpty())) engage(f, now, x, y, z, false);
        else f.hold();
    }

    /** Lets the block loose on the enemy around ({@code x}, {@code z}). */
    static void engage(Formation f, long now, double x, double y, double z, boolean resume) {
        f.mode = Formation.Mode.ATTACK;
        f.act = Act.SEEK;
        f.actSince = now;
        f.calmSince = 0;
        f.started = f.men.size();
        f.homeX = x;
        f.homeY = y;
        f.homeZ = z;
        f.loosed = false;
        f.resume = resume;
        f.resumeX = x;
        f.resumeY = y;
        f.resumeZ = z;
        f.path = List.of();
        f.targetX = f.x;
        f.targetY = f.y;
        f.targetZ = f.z;
    }

    // ------------------------------------------------------------------ steps

    private static void begin(ServerLevel level, Formation f, List<Mob> men, List<Foe> foes, Act next, long now) {
        f.act = next;
        f.actSince = now;
        f.pathAt = 0;
        switch (next) {
            case CLOSE -> {
                aim(level, f, foes);
                level.playSound(null, f.x, f.y, f.z, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.2f, f.mounted ? 1.25f : 1.05f);
            }
            case THROUGH -> {                                          // on past the man in front, along the way they are going
                double r = Math.toRadians(f.yaw), far = f.mounted ? 18 : 9;
                go(level, f, f.x - Math.sin(r) * far, f.z + Math.cos(r) * far);
                f.straight = true;
            }
            case RETREAT -> retreat(level, f, foes, now);
            case REST -> {
                if (f.tactic == Tactic.WEDGE && !f.mounted && FormationService.suited(Tactic.SHIELDWALL, men) >= Tactic.SHIELDWALL.minMen) turn(f, Tactic.SHIELDWALL, true);
            }
            default -> { }
        }
        if (f.braced && next != Act.REST && next != Act.CLASH) turn(f, Tactic.WEDGE, false);
        boolean free = next == Act.CLASH && f.tactic == Tactic.WEDGE;
        if (free != f.loosed) { if (free) loose(level, f, men, foes); else gather(f, men); }
        if (next != Act.THROUGH) f.straight = next == Act.RETREAT;
    }

    /** Every man for himself, at the nearest enemy; the leader keeps an eye on them. */
    private static void loose(ServerLevel level, Formation f, List<Mob> men, List<Foe> foes) {
        f.loosed = true;
        for (Mob m : men) {
            FormationService.release(m);
            Integrations.units().holdPosition(m, m.blockPosition());
            Integrations.units().setAggressive(m);
            LivingEntity best = null;
            double bd = Double.MAX_VALUE;
            for (Foe x : foes) { double d = x.e.distanceToSqr(m); if (d < bd) { bd = d; best = x.e; } }
            if (best != null) m.setTarget(best);
        }
    }

    private static void gather(Formation f, List<Mob> men) {
        f.loosed = false;
        f.dirtyLayout = true;
        for (Mob m : men) { m.setTarget(null); io.github.iixtapout.rebuildrome.military.cavalry.RiderService.off(m); }
    }

    private static void turn(Formation f, Tactic t, boolean braced) {
        f.tactic = t;
        f.braced = braced;
        f.dirtyLayout = true;
    }

    private static void go(ServerLevel level, Formation f, double x, double z) {
        double y = FormationService.ground(level, x, z, f.y);
        f.targetX = x;
        f.targetY = Double.isNaN(y) ? f.y : y;
        f.targetZ = z;
    }

    /** Points the attack at the enemy that is worth most, round the front of his formation if there is one. */
    private static void aim(ServerLevel level, Formation f, List<Foe> foes) {
        Foe best = null;
        double bw = -Double.MAX_VALUE;
        boolean led = f.mounted && FieldCommand.leads(level, f);
        for (Foe x : foes) {
            int company = 0;
            for (Foe o : foes) if (o != x && o.e.distanceToSqr(x.e) < 25) company++;
            double w = BattleMind.worth(x.distance, company, x.shoots, x.spear, front(f, x), f.mounted) + (x.e.getUUID().equals(f.quarry) ? 1 : 0)
                    + (led && x.e.isPassenger() ? FieldPlan.INTERCEPT : 0);
            if (w > bw) { bw = w; best = x; }
        }
        if (best == null) return;
        f.quarry = best.e.getUUID();
        double tx = best.e.getX(), tz = best.e.getZ();
        Formation on = best.in;
        if (on != null && on.tactic != Tactic.TESTUDO && on.cohesion() > 0.6) {
            double bearing = Math.toDegrees(Math.atan2(-(f.x - on.x), f.z - on.z));
            if (BattleMind.goRound(bearing, on.yaw, best.distance)) {
                double off = TacticRules.wrap(bearing - on.yaw) >= 0 ? 95 : -95, r = Math.toRadians(on.yaw + off), away = f.mounted ? 20 : 11;
                double wx = on.x - Math.sin(r) * away, wz = on.z + Math.cos(r) * away;
                if (!Double.isNaN(FormationService.ground(level, wx, wz, f.y))) { tx = wx; tz = wz; }
            }
        }
        if (Math.hypot(tx - f.targetX, tz - f.targetZ) > 2) f.pathAt = Math.min(f.pathAt, level.getGameTime() + 5);
        go(level, f, tx, tz);
    }

    private static boolean front(Formation f, Foe x) {
        if (x.in == null || x.in.tactic == Tactic.WEDGE) return false;
        double bearing = Math.toDegrees(Math.atan2(-(f.x - x.in.x), f.z - x.in.z));
        return Math.abs(TacticRules.wrap(bearing - x.in.yaw)) < 70;
    }

    /** Out through the gap in the ring, then back to the commander (AI: to where they came from). */
    static void retreat(ServerLevel level, Formation f, List<?> seen, long now) {
        double hx = f.homeX, hz = f.homeZ;
        ServerPlayer p = f.owner != null && level.getPlayerByUUID(f.owner) instanceof ServerPlayer sp ? sp : null;
        if (p != null && p.distanceToSqr(f.x, f.y, f.z) < 80 * 80) { hx = p.getX(); hz = p.getZ(); }
        double[] weight = new double[8];
        double ex = 0, ez = 0;
        int n = 0;
        for (Object o : seen) {
            Foe x = (Foe) o;
            if (x.distance > 14) continue;
            weight[BattleMind.sector(Math.toDegrees(Math.atan2(-(x.e.getX() - f.x), x.e.getZ() - f.z)))] += x.distance < 7 ? 1 : 0.5;
            ex += x.e.getX();
            ez += x.e.getZ();
            n++;
        }
        double home = Math.toDegrees(Math.atan2(-(hx - f.x), hz - f.z));
        // home lies behind the enemy or right here: any way that leads off
        if (Math.hypot(hx - f.x, hz - f.z) < 10 && n > 0) home = Math.toDegrees(Math.atan2(-(f.x - ex / n), f.z - ez / n));
        double far = f.mounted ? 26 : 15;
        for (int i = 0; i < 8; i++) weight[i] += BattleMind.obstacle(free(level, f, i * 45, far), far);
        double out = BattleMind.wayOut(weight, BattleMind.sector(home)) * 45, r = Math.toRadians(out);
        double tx = f.x - Math.sin(r) * far, tz = f.z + Math.cos(r) * far;
        if (Math.abs(TacticRules.wrap(out - home)) < 50 && Math.hypot(hx - f.x, hz - f.z) > 10) { tx = hx; tz = hz; }
        go(level, f, tx, tz);
        f.homeward = tx == hx && tz == hz;
        f.rallyX = p == null ? tx : hx;
        f.rallyZ = p == null ? tz : hz;
        f.wantYaw = out;
        f.steadyUntil = now + BattleMind.STEADY + 260;
        f.retreats++;
        level.playSound(null, f.x, f.y, f.z, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.6f, 0.65f);
        tell(level, f, "retreat");
        RebuildRome.LOGGER.info("[Tactics] a {} of {} men cuts its way out ({} enemies near)", f.tactic.id(), f.men.size(), n);
    }

    /** How many blocks (up to {@code far}) a man can walk from the middle of the formation in this direction (Minecraft yaw). */
    private static double free(ServerLevel level, Formation f, double yaw, double far) {
        double r = Math.toRadians(yaw), y = f.y;
        for (int d = 1; d <= far; d++) {
            double g = FormationService.ground(level, f.x - Math.sin(r) * d, f.z + Math.cos(r) * d, y);
            if (Double.isNaN(g)) return d - 1;
            y = g;
        }
        return far;
    }

    private static void tell(ServerLevel level, Formation f, String what) {
        if (f.owner != null && level.getPlayerByUUID(f.owner) instanceof ServerPlayer p) TacticsOrders.report(p, f, what);
    }

    // ------------------------------------------------------------------ under fire

    /** A shield wall that is shot at with nobody in front of it closes the roof, and opens it again when somebody comes. */
    private static void roof(ServerLevel level, Formation f, List<Mob> men, long now) {
        if (f.owner == null || f.braced || f.tactic != Tactic.SHIELDWALL && !(f.tactic == Tactic.TESTUDO && f.roofed) || now % 10 != 0) return;
        if (now - f.shotAt > 60 && f.tactic == Tactic.SHIELDWALL) f.shots = 0;
        boolean fire = f.shots >= 5;
        if (f.tactic == Tactic.SHIELDWALL && !fire) return;
        double melee = Double.MAX_VALUE;
        for (Foe x : scan(level, f, men, 14)) if (!x.shoots) melee = Math.min(melee, x.distance);
        if (f.tactic == Tactic.SHIELDWALL) {
            if (melee < 10 || !TacticsOrders.known().contains(Tactic.TESTUDO) || FormationService.suited(Tactic.TESTUDO, men) < Tactic.TESTUDO.minMen) return;
            f.roofed = true;
            f.tactic = Tactic.TESTUDO;
            tell(level, f, "roof");
        } else {
            if (melee > 7 && now - f.shotAt < 120) return;
            f.roofed = false;
            f.tactic = Tactic.SHIELDWALL;
        }
        f.shots = 0;
        f.dirtyLayout = true;
    }

    // ------------------------------------------------------------------ seeing

    private static Foe nearest(List<Foe> foes) {
        Foe best = null;
        for (Foe x : foes) if (best == null || x.distance < best.distance) best = x;
        return best;
    }

    private static List<Foe> scan(ServerLevel level, Formation f, List<Mob> men, double range) {
        Mob eye = men.get(0);
        List<Foe> out = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(f.x, f.y, f.z, f.x, f.y, f.z).inflate(range, 10, range), LivingEntity::isAlive)) {
            if (e == eye || !FormationService.hostile(eye, e)) continue;
            double d = Math.hypot(e.getX() - f.x, e.getZ() - f.z);
            if (d > range) continue;
            String type = UnitOutfitter.type(e), weapon = BuiltInRegistries.ITEM.getKey(e.getMainHandItem().getItem()).getPath();
            boolean shoots = "archer".equals(type) || "horse_archer".equals(type) || e.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem;
            out.add(new Foe(e, d, shoots, weapon.contains("spear") || weapon.contains("doru") || weapon.contains("sarissa"), FormationService.protecting(e)));
        }
        return out;
    }

    private static BattleMind.View view(Formation f, List<Mob> men, List<Foe> foes, long now) {
        double health = 0;
        for (Mob m : men) health += m.getHealth() / m.getMaxHealth();
        int enemies = 0, near = 0, sectors = 0;
        double nearest = Double.MAX_VALUE;
        double reach = 4.5 + f.half();
        for (Foe x : foes) {
            nearest = Math.min(nearest, x.distance);
            if (x.distance < 14) enemies++;
            if (x.distance < reach + 1) near++;
            if (x.distance < reach + 3) sectors |= 1 << BattleMind.sector(Math.toDegrees(Math.atan2(-(x.e.getX() - f.x), x.e.getZ() - f.z)));
        }
        f.ringed = Integer.bitCount(sectors) >= BattleMind.RING ? f.ringed + 5 : 0;
        boolean arrived = Math.hypot(f.targetX - f.x, f.targetZ - f.z) < 1.2;
        boolean stopped = now - f.movedAt > 20;
        return new BattleMind.View(men.size(), Math.max(men.size(), f.started), health / men.size(), enemies, near, Integer.bitCount(sectors), nearest, f.cohesion(), f.contact, arrived,
                f.tactic == Tactic.WEDGE || f.braced, stopped, f.loosed, f.ringed);
    }

    /** Middle of the enemies a formation sees, for its commander. */
    static Vec3 middle(ServerLevel level, Formation f, List<Mob> men) {
        List<Foe> foes = scan(level, f, men, SIGHT);
        if (foes.isEmpty()) return null;
        double x = 0, z = 0;
        for (Foe o : foes) { x += o.e.getX(); z += o.e.getZ(); }
        return new Vec3(x / foes.size(), f.y, z / foes.size());
    }

    static void cutOut(ServerLevel level, Formation f, List<Mob> men, long now) {
        if (f.mode != Formation.Mode.ATTACK) engage(f, now, f.bornX, f.y, f.bornZ, false);
        begin(level, f, men, scan(level, f, men, SIGHT), Act.RETREAT, now);
    }
}
