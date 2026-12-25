package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.rome.civil.CivilService;
import io.github.iixtapout.rebuildrome.rome.civil.CivilState;
import io.github.iixtapout.rebuildrome.rome.civil.CivilConsole;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/** The fight for a city that has just been built: the men stand on streets one can walk, gate, street and forum fall one after the other, and Rome changes hands. */
final class RomeWar {
    private final ServerLevel level;
    private final CityState.City city;
    private final SettlementState rome;
    private final ServerPlayer p;
    private final double[] feet;
    private int act, since, friends;

    RomeWar(ServerLevel level, CityState.City city, SettlementState rome) {
        this.level = level;
        this.city = city;
        this.rome = rome;
        feet = CityGameTests.walk(level, city);
        p = CivilGameTests.player(level, "Bellator");
        CivilState.get(level).forget(p.getUUID());
    }

    private static void require(boolean ok, String what) { if (!ok) throw new net.minecraft.gametest.framework.GameTestAssertException(what); }

    /** @return true when it is over */
    boolean step() {
        since++;
        var w = CivilService.war(p);
        if (act == 0) {
            var m = SenateService.member(p);
            m.met = true;
            m.office = Office.CONSUL.ordinal();
            io.github.iixtapout.rebuildrome.rome.ludus.LudusConsole.run(p, "stage 1".split(" "));              // men of his own school stand by him
            io.github.iixtapout.rebuildrome.rome.ludus.LudusConsole.run(p, "men 3".split(" "));
            SenateService.act(p, "rubicon");
            require(w.on && w.army != null, "no war");
            CivilService.observer = p;
            w.army = null;                                                                     // the battle in the field has its own test
            var g = city.plan.wall.gates().getFirst();
            int[] dx = {0, 1, 0, -1}, dz = {-1, 0, 1, 0};
            p.moveTo(city.x0 + g.x() + dx[g.side()] * 40, g.level() + 2, city.z0 + g.z() + dz[g.side()] * 40);
            act = 1;
            since = 0;
            return false;
        }
        if (since % 20 != 0) return false;
        CivilConsole.tick(level, p);
        if (act == 5) return true;
        var men = CivilConsole.guards(p);
        require(men != null || since < 200, "nobody defends section " + w.section);
        if (men == null) return false;
        if (since < 60) return false;                                                          // they settle down
        int bad = 0, n = 0;
        double x = 0, z = 0;
        for (UUID u : men) {
            if (!(level.getEntity(u) instanceof Mob q)) continue;
            n++;
            x += q.getX();
            z += q.getZ();
            int gx = q.getBlockX() - city.x0, gz = q.getBlockZ() - city.z0;
            boolean ok = false;
            for (int a = -1; a <= 1 && !ok; a++) for (int b = -1; b <= 1; b++) {
                int i = (gz + b) * city.plan.w + gx + a;
                if (i >= 0 && i < feet.length && !Double.isNaN(feet[i]) && Math.abs(feet[i] - q.getY()) < 2) ok = true;
            }
            if (!ok) {                                                                         // on the forum itself, which is a building of its own
                var lot = city.plan.lots.stream().filter(l -> l.rect().expand(1).contains(gx, gz)).findFirst().orElse(null);
                ok = lot != null && CapitalGameTests.near(level, city, feet, lot.rect(), q.blockPosition());
            }
            if (!ok) bad++;
        }
        RebuildRome.LOGGER.info("[Civil] section {}: {} men, {} of them where nobody can walk, around {} {}", w.section, n, bad, (int) (x / Math.max(1, n)), (int) (z / Math.max(1, n)));
        require(n >= 8 && bad <= n / 5, "section " + w.section + ": " + bad + " of " + n + " men stand where nobody can walk");
        require(Garrison.men(level, rome.center(), rome.id()).isEmpty(), "the old guards are still there");
        require(CivilService.fighting(level), "people walk about between the fighting men");
        int now = w.section;
        friends = Math.max(friends, w.allies.size());
        for (UUID u : java.util.List.copyOf(men)) if (level.getEntity(u) instanceof Mob q) q.kill();
        CivilConsole.tick(level, p);
        since = 0;
        act++;
        if (now < 2) {
            require(w.section == now + 1, "section " + now + " does not fall");
            p.moveTo(rome.center().getX() + (x / n - rome.center().getX()) * (now == 0 ? 0.6 : 0.3), rome.center().getY() + 1, rome.center().getZ() + (z / n - rome.center().getZ()) * (now == 0 ? 0.6 : 0.3));
            return false;
        }
        require(friends >= 3, "only " + friends + " gladiators came to help");
        String own = DiplomacyService.playerFaction(p).orElse("");
        require(own.equals(rome.factionId()) && SenateService.member(p).emperor && !w.on, "Rome has not fallen");
        act = 5;
        return false;
    }

    void end() {
        CivilService.observer = null;
        CivilConsole.stop(level, p);
        CivilState.get(level).forget(p.getUUID());
        var m = SenateService.member(p);
        m.emperor = m.crossed = false;
        m.office = 0;
        io.github.iixtapout.rebuildrome.rome.ludus.LudusConsole.school(p).men.clear();
        io.github.iixtapout.rebuildrome.rome.ludus.LudusConsole.school(p).stage = 0;
        p.getInventory().clearContent();
    }
}
