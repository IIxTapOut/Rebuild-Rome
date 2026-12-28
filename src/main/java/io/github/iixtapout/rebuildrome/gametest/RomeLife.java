package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.life.CityPlace;
import io.github.iixtapout.rebuildrome.life.Crowd;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.military.field.TriumphState;
import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.RomeDaysState;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.life.Venue;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.HashMap;
import java.util.Map;

/** Lets the days of Rome go by in a city that has just been built: a meeting of the senate, a morning on the Forum, market day, a triumph, games and races, and people in the streets all the while. */
final class RomeLife {
    private final ServerLevel level;
    private final CityState.City city;
    private final ServerPlayer p;
    private final Crowd crowd;
    private int act, since;
    private final Map<Integer, Vec3> last = new HashMap<>();
    private final Map<Integer, Integer> still = new HashMap<>();
    private int most, seated, gone, stuck;

    RomeLife(ServerLevel level, CityState.City city) {
        this.level = level;
        this.city = city;
        p = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("civis".getBytes()), "Civis"));
        RomeDays.observer = p;
        Crowd.observer = p;
        RomeDaysState.get(level).clear();
        crowd = new Crowd(level, new CityPlace(level, city));
    }

    private static void require(boolean ok, String what) { if (!ok) throw new net.minecraft.gametest.framework.GameTestAssertException(what); }

    private void at(String building, double x, double y, double z) {
        Venue v = Venue.of(level, building);
        require(v != null, "no " + building);
        Vec3 q = v.at(x, y, z);
        p.moveTo(q.x, q.y, q.z, 0, 0);
    }

    private void time(Event e, int more) {
        long day = 8;
        while (Calendar.of(day) != e) day++;
        level.setDayTime(day * Calendar.DAY + e.from + more);
        require(RomeDays.start(level, e), "no " + e);
    }

    private void next() { act++; since = 0; RomeDays.stop(); }

    /** One tick; true when everything has been seen. */
    boolean step() {
        since++;
        crowd.tick();
        crowd.people().forEach(this::watch);
        most = Math.max(most, crowd.people().size());
        switch (act) {
            case 0 -> {                                                  // the way of the triumph
                String bad = RomeDays.triumphWay(level);
                require(bad.isEmpty(), "triumph:" + bad);
                at(Venue.CURIA, 14.5, 1, 22);
                time(Event.SENATE, 0);
                next2();
            }
            case 1 -> {
                String r = RomeDays.report(Event.SENATE);
                seated = Math.max(seated, number(r, "seated "));
                gone = Math.max(gone, number(r, "gone "));
                if (r.contains("=-1")) require(RomeNetwork.act(p, "advise 1"), "he may not speak");
                if (!r.contains("closing") && since < 6000) return false;
                RebuildRome.LOGGER.info("[GameTest] senate after {} ticks: {}, at most {} seated and {} walking over", since, r, seated, gone);
                require(r.contains("closing") && seated >= 34 && gone >= 30 && r.contains("=1") && !r.contains("carried null"), "the senate: " + r + ", seated " + seated + ", gone " + gone);
                require(SenateService.member(p).standing > 0, "advice brings no standing");
                next();
                at(Venue.FORUM, 28, 1, 14);
                time(Event.FORUM, 0);
            }
            case 2 -> {
                String r = RomeDays.report(Event.FORUM);
                if (!r.contains("over") && since < 4000) return false;
                RebuildRome.LOGGER.info("[GameTest] forum after {} ticks: {}", since, r);
                require(r.contains("over") && r.contains("beasts 3") && r.contains("speaker true"), "the forum: " + r);
                next();
                at(Venue.CATTLE_MARKET, 23.5, 1, 39);
                time(Event.MARKET, 400);
            }
            case 3 -> {
                if (since < 300) return false;
                String r = RomeDays.report(Event.MARKET);
                RebuildRome.LOGGER.info("[GameTest] market: {}", r);
                require(r.contains("merchants 4") && number(r, "goods ") >= 40 && number(r, "beasts ") >= 6, "the market: " + r);
                next();
                RebuildRome.LOGGER.info("[GameTest] streets: at most {} people, {} stood still for long, {} µs per tick, {}", most, stuck, (int) crowd.cost(), crowd.ways());
                require(most >= 40, "only " + most + " people in the streets");
                require(stuck <= most / 12, stuck + " people do not get on");
                RebuildRome.LOGGER.info("[GameTest] patrols: {}", crowd.patrols.report());
                require(crowd.patrols.count() >= 5 && crowd.patrols.walked() > 1500, "the patrols: " + crowd.patrols.report());
                for (var m : crowd.patrols.marching()) {
                    int c = crowd.column(m.getX(), m.getZ());
                    if (c >= 0 && crowd.map().open(c % crowd.map().w, c / crowd.map().w)) continue;
                    off++;
                    RebuildRome.LOGGER.info("[GameTest] patrols: {} is off the streets at {}", m.getName().getString(), m.position());
                }
                require(off <= 1, off + " soldiers are off the streets");
                wolf();
                since = 0;                                               // that was act 3, this is act 4
            }
            case 4 -> {                                                  // a monster in the streets does not live long, and the patrol goes on
                if (foe.isAlive() && since < 1200) return false;
                RebuildRome.LOGGER.info("[GameTest] patrols: the monster was gone after {} ticks, {}", since, crowd.patrols.report());
                require(!foe.isAlive(), "nobody fights the monster: " + crowd.patrols.report());
                next();
                at(Venue.CIRCUS, 84, 9.6, 46);
                time(Event.RACES, 0);
            }
            case 5 -> {
                String r = RomeDays.report(Event.RACES);
                if (!r.contains("race 2") && since < 9000) return false;
                RebuildRome.LOGGER.info("[GameTest] races after {} ticks: {}", since, r);
                require(r.contains("race 2"), "the races: " + r);
                next();
                at(Venue.COLOSSEUM, 52.5, 9.65, 58.4);
                time(Event.GAMES, 0);
            }
            case 6 -> {
                String r = RomeDays.report(Event.GAMES);
                if (!r.contains("closing") && since < 16000) return false;
                RebuildRome.LOGGER.info("[GameTest] games after {} ticks: {}", since, r);
                require(r.contains("closing"), "the games: " + r);
                require(RomeDays.loud(p), "music goes on during the games");
                int wet = 0;
                var plan = city.plan;
                for (int i = 0; i < plan.streetKind.length; i++) if (plan.streetKind[i] >= 0 && plan.inside[i]) {
                    var at = new net.minecraft.core.BlockPos(city.x0 + i % plan.w, plan.level[i] + 1, city.z0 + i / plan.w);
                    if (!level.getFluidState(at).isEmpty() && !level.getFluidState(at).isSource() && wet++ < 5) RebuildRome.LOGGER.info("[GameTest] streets: water at {}", at.toShortString());
                }
                int beasts = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, new net.minecraft.world.phys.AABB(city.x0, -64, city.z0, city.x0 + plan.w, 200, city.z0 + plan.d), b -> !b.isVehicle() && !b.isPersistenceRequired()).size();
                RebuildRome.LOGGER.info("[GameTest] streets: {} columns under water, {} stray animals", wet, beasts);
                require(wet == 0, wet + " columns of the streets are under water");
                next();
                return true;
            }
            default -> { return true; }
        }
        return false;
    }

    private net.minecraft.world.entity.Mob foe;
    private int off;

    /** A husk appears before a patrol near the player. */
    /** A monster on the street, where a patrol near by can see it: five steps ahead of a man there may be a wall. */
    private void wolf() {
        foe = new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK, level);
        var men = crowd.patrols.marching().stream().sorted(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(p))).toList();
        for (var man : men) for (int away = 5; away <= 8; away++) for (int k = 0; k < 8; k++) {
            double turn = Math.toRadians(man.getYRot() + 45 * (k % 2 == 0 ? k / 2 : -(k + 1) / 2));      // ahead first, then to both sides
            Vec3 at = man.position().add(-Math.sin(turn) * away, 0, Math.cos(turn) * away);
            int c = crowd.column(at.x, at.z);
            if (c < 0 || !crowd.map().open(c % crowd.map().w, c / crowd.map().w)) continue;
            foe.moveTo(Vec3.atBottomCenterOf(net.minecraft.core.BlockPos.containing(at)));
            if (!level.noCollision(foe) || !man.hasLineOfSight(foe)) continue;
            RebuildRome.LOGGER.info("[GameTest] patrols: a monster at {}, {} blocks from a man", foe.blockPosition().toShortString(), away);
            require(level.addFreshEntity(foe), "no monster");
            return;
        }
        require(false, "no patrol on an open street among " + men.size() + " men");
    }

    private void next2() { act++; since = 0; }

    private static int number(String r, String key) {
        int i = r.indexOf(key);
        if (i < 0) return 0;
        String s = r.substring(i + key.length());
        int n = 0;
        while (n < s.length() && Character.isDigit(s.charAt(n))) n++;
        return n == 0 ? 0 : Integer.parseInt(s.substring(0, n));
    }

    /** Whoever wants to walk and does not move for twenty seconds is stuck. */
    private void watch(Townsman t) {
        if (t.regular() != null || t.at() != null || t.isInside() || t.pose() != Townsman.Pose.STAND) { still.remove(t.getId()); return; }
        Vec3 q = last.put(t.getId(), t.position());
        int n = q != null && q.distanceToSqr(t.position()) < 1e-6 ? still.merge(t.getId(), 1, Integer::sum) : 0;
        if (n == 0) still.remove(t.getId());
        if (n == 400) { stuck++; RebuildRome.LOGGER.info("[GameTest] streets: stands still: {}", t.describe()); }
    }

    void end() {
        RomeDays.stop();
        RomeDays.observer = null;
        Crowd.observer = null;
        crowd.people().forEach(net.minecraft.world.entity.Entity::discard);
        crowd.patrols.sleep();
        if (foe != null) foe.discard();
        TriumphState.get(level).celebrate(p.getUUID());
    }
}
