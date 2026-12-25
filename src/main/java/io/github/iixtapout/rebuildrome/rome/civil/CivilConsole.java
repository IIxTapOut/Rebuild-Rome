package io.github.iixtapout.rebuildrome.rome.civil;

import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Random;

/** Doors for tests and the test console: time and fate are in their hands. */
public final class CivilConsole {
    private CivilConsole() {}

    public static double lean(ServerPlayer p, General g) { return CivilService.leans(p, CivilService.war(p)).get(g); }
    public static void won(ServerPlayer p) { CivilService.won(p, CivilService.war(p)); }
    public static void lost(ServerPlayer p) { CivilService.lost(p, CivilService.war(p)); }
    public static void day(ServerLevel level, ServerPlayer p, long day, Random rnd) { CivilService.day(level, p, day, rnd); }
    public static void tick(ServerLevel level, ServerPlayer p) { CivilBattle.tick(level, CivilService.war(p), p); }
    public static void crown(ServerLevel level, ServerPlayer p, SettlementState rome) { CivilService.romeFalls(level, CivilService.war(p), p, rome); }
    public static void rise(ServerLevel level, ServerPlayer p, General g, long day) { CivilService.rises(level, p, CivilService.war(p), g, day, new Random(3)); }
    public static void stop(ServerLevel level, ServerPlayer p) { CivilBattle.withdraw(level, CivilService.war(p)); }

    /** Where the men of the section stand that is fought for now; null = nobody there. */
    public static java.util.Set<java.util.UUID> guards(ServerPlayer p) { var w = CivilService.war(p); return w.guards.get(w.section); }

    /** The army waits here (console). */
    public static void place(ServerPlayer p, BlockPos at) { var w = CivilService.war(p); if (w.army != null) { w.army.at = at; w.army.settled = false; } }

    /**
     * {@code war}: a consul crosses the Rubicon; {@code own <general|all> <n>}; {@code here}: the army stands forty blocks before the player;
     * {@code beaten}: there is no army any more; {@code section <n>}; {@code kill}: whoever is fought now falls; {@code crown}; {@code rise <general>};
     * {@code days <n>}; {@code daggers}. @return false if it is none of these
     */
    public static boolean run(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        var w = CivilService.war(p);
        var m = io.github.iixtapout.rebuildrome.senate.SenateService.member(p);
        switch (a[0]) {
            case "war" -> { m.met = true; m.office = 4; m.emperor = false; io.github.iixtapout.rebuildrome.senate.SenateService.act(p, "rubicon"); }
            case "own" -> { for (General g : General.values()) if (a[1].equals("all") || a[1].equals(g.id())) w.tie(g).own = Double.parseDouble(a[2]); }
            case "here" -> { withdraw(level, w); var v = p.getLookAngle(); double l = Math.max(0.01, Math.hypot(v.x, v.z)); place(p, p.blockPosition().offset((int) (v.x / l * 60), 0, (int) (v.z / l * 60))); }
            case "beaten" -> { withdraw(level, w); w.army = null; }
            case "section" -> { withdraw(level, w); w.section = Integer.parseInt(a[1]); w.city = new int[0]; }
            case "kill" -> CivilService.men(w).stream().filter(u -> !w.allies.contains(u)).map(level::getEntity).filter(java.util.Objects::nonNull).toList().forEach(net.minecraft.world.entity.Entity::kill);
            case "crown" -> { m.met = true; crown(level, p, io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all().stream().filter(io.github.iixtapout.rebuildrome.senate.SenateService::isRome).findFirst().orElseThrow()); }
            case "rise" -> rise(level, p, General.of(a[1]), io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level));
            case "days" -> { long day = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level); for (int k = 1; k <= Integer.parseInt(a[1]); k++) day(level, p, day + k, new Random(k)); }
            case "daggers" -> { CivilService.daggers(p, 4); w.night = 0; }
            case "report" -> io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.info("[Console] civil: daggers {} from day {} (today {}, time {}, creative {}), murderers {}, on {}, section {}, city {}, army {}, allies {}, guards {}", w.daggers, w.night, io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level), level.getDayTime(), p.isCreative(), w.murderers.size(), w.on, w.section, java.util.Arrays.toString(w.city), w.army == null ? "none" : w.army.at.toShortString() + " " + w.army.soldiers.size() + "/" + w.army.full, w.allies.size(), w.guards);
            default -> { return false; }
        }
        CivilState.get(level).setDirty();
        return true;
    }

    private static void withdraw(ServerLevel level, CivilState.War w) { CivilBattle.withdraw(level, w); }
}
