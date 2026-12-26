package io.github.iixtapout.rebuildrome.life;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.life.Townsman.Pose;
import io.github.iixtapout.rebuildrome.life.Townsman.Step;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Those of a town one knows by name: always the same, at the same places at the same hour. They walk from one to the next like everybody else. */
final class Regulars {
    private final Crowd town;
    private final Map<String, Townsman> here = new HashMap<>();
    private final Map<String, Spot> places = new HashMap<>();
    private WalkMap map;

    Regulars(Crowd town) { this.town = town; }

    int count() { return here.size(); }

    Townsman of(String id) { return here.get(id); }

    /** Every now and then: is everybody where he belongs at this hour? */
    void tick() {
        if (map != town.map) { map = town.map; places.clear(); }
        here.values().removeIf(net.minecraft.world.entity.Entity::isRemoved);
        for (Place.Regular r : town.place.regulars(town.level)) {
            Townsman t = here.get(r.id());
            if (t != null && t.hurry) continue;
            if (t != null && r.name() != null && !r.name().equals(t.getCustomName())) t.setCustomName(r.name());
            if (r.where().equals(t == null ? "" : t.haunt)) continue;
            if (r.where().isEmpty()) {                                   // the day is over
                t.haunt = "";
                town.home(t, false);
                continue;
            }
            Spot s = places.computeIfAbsent(r.where() + "|" + r.id(), k -> find(r.where(), r.id()));
            if (s == null) continue;
            if (t == null) {
                if (!town.within(s.access)) continue;
                t = appear(r, s);
                if (t == null) continue;
            } else {
                if (map.length(town.way(s.access), town.column(t.getX(), t.getZ())) < 0) { if (!town.seen(t.getX(), t.getY(), t.getZ(), 24)) t.discard(); continue; }
                town.release(t);
                t.plan.clear();
                t.pose(Pose.STAND);
                t.ticks = 0;
                t.there = false;
                t.route = -1;
            }
            t.haunt = r.where();
            s.people.add(t);
            t.plan.add(Step.go(s));
            t.plan.add(Step.stay(s, 1 << 28, Pose.STAND));
        }
    }

    /** He stands there already, if nobody sees him come; otherwise he comes round a corner. */
    private Townsman appear(Place.Regular r, Spot s) {
        Townsman t = RRRegistries.TOWNSMAN.get().create(town.level);
        if (t == null) return null;
        int at = s.access;
        if (town.seen(s.x, s.y, s.z, 16)) {
            Door from = town.goal();
            if (from == null || from.access() == at || map.length(town.way(at), from.access()) < 0) return null;
            at = from.access();
            if (town.seen(town.place.x0() + at % map.w + 0.5, map.feet[at], town.place.z0() + at / map.w + 0.5, 20)) return null;
        }
        t.crowd = town;
        t.role = LifeRules.Role.STROLLER;
        t.regular = r.id();
        t.look(r.wardrobe(), r.face(), 0);
        t.setCustomName(r.name());
        t.pace = 0.075;
        t.moveTo(at == s.access ? s.x : town.place.x0() + at % map.w + 0.5, map.feet[at], at == s.access ? s.z : town.place.z0() + at / map.w + 0.5, s.yaw, 0);
        here.put(r.id(), t);
        town.enlist(t);
        return t;
    }

    /** A place to stand near the door of a building, a few steps aside of it. */
    private Spot find(String building, String who) {
        List<Door> doors = town.doors().stream().filter(d -> d.id().equals(building)).toList();
        int[] at = null;
        if (!doors.isEmpty()) {
            String host = who.equals("scaeva") ? "syrus" : who;                    // one looks for him where the landlord is
            int c = doors.get(Math.floorMod(host.hashCode(), doors.size())).access();
            at = new int[]{c % map.w, c / map.w};
        } else for (Place.Building b : town.place.buildings()) if (b.id().equals(building)) {      // a square, or a house without a way in
            at = new int[]{b.x() + WalkMap.DX[b.side()] * 2 - town.place.x0(), b.z() + WalkMap.DZ[b.side()] * 2 - town.place.z0()};
            break;
        }
        if (at == null) at = town.place.square(building);
        if (at == null) return null;
        int best = -1;
        double least = Double.MAX_VALUE, a = Math.floorMod(who.hashCode() * 31, 628) / 100.0;
        for (int z = at[1] - 8; z <= at[1] + 8; z++) for (int x = at[0] - 8; x <= at[0] + 8; x++) {
            boolean room = true;
            for (int k = 0; k < 8 && room; k++) room = map.open(x + WalkMap.DX[k], z + WalkMap.DZ[k]);
            if (!room || !map.open(x, z)) continue;
            double far = Math.hypot(x - at[0], z - at[1]);
            if (far < 2) continue;
            double v = Math.abs(far - 3.5) + 0.6 * Math.hypot(Math.cos(a) * 3.5 - (x - at[0]), Math.sin(a) * 3.5 - (z - at[1]));
            int c = z * map.w + x;
            if (places.values().stream().anyMatch(s -> s != null && Math.hypot(s.access % map.w - c % map.w, s.access / map.w - c / map.w) < 2)) v += 5;
            if (v < least) { least = v; best = c; }
        }
        if (best < 0) return null;
        int x = best % map.w, z = best / map.w;
        return new Spot(Spot.Kind.VIEW, town.place.x0() + x + 0.5, map.feet[best], town.place.z0() + z + 0.5, (float) Math.toDegrees(Math.atan2(-(x - at[0]), z - at[1])), best);
    }
}
