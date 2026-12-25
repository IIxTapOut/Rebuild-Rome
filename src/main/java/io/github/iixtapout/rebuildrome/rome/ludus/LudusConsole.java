package io.github.iixtapout.rebuildrome.rome.ludus;

import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState.Man;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState.School;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Doors for tests and the test console. */
public final class LudusConsole {
    private LudusConsole() {}

    public static School school(ServerPlayer p) { return LudusService.school(p); }

    public static void day(ServerLevel level, ServerPlayer p, long day, boolean games) { LudusService.day(level, p, day, games); }

    public static boolean busy(ServerPlayer p) { return LudusService.busy(p); }

    public static int yard() { return LudusYard.people(); }

    public static double rate(Man m) { return LudusService.rate(m); }

    /**
     * {@code stage <n>}; {@code men <n>} fills the cells; {@code grow <n>}: all men have so much of everything; {@code fame <man> <n>}; {@code wins <man> <n>};
     * {@code days <n>}; {@code go [<x> <y> <z> <yaw> <pitch>]}: into the yard; {@code match <offer> <man> [<man>|me]} by their places in the lists; {@code rested}: nobody is hurt or tired; anything else goes to {@link LudusService#act}.
     */
    public static boolean run(ServerPlayer p, String[] a) {
        School s = LudusService.school(p);
        ServerLevel level = p.server.overworld();
        long day = DiplomacyService.day(level);
        switch (a.length == 0 ? "" : a[0]) {
            case "stage" -> { s.stage = Integer.parseInt(a[1]); s.marketed = s.offered = -99; LudusService.market(p, s, day); LudusService.offers(p, s, day); }
            case "men" -> { for (int n = 0; s.men.size() < Integer.parseInt(a[1]); n++) { if (s.market.isEmpty()) LudusService.market(p, s, day + 100 + n); s.men.add(s.market.removeFirst()); } LudusService.market(p, s, day); LudusService.offers(p, s, day); }
            case "grow" -> { int k = 0; for (Man m : s.men) for (int i = 0; i < 3; i++) m.skill[i] = Math.clamp(Integer.parseInt(a[1]) + (k++ * 7 % 23) - 11, 5, LudusRules.most(m.talent)); }
            case "fame" -> s.men.get(Integer.parseInt(a[1])).fame = Integer.parseInt(a[2]);
            case "wins" -> s.men.get(Integer.parseInt(a[1])).wins = Integer.parseInt(a[2]);
            case "days" -> { for (int k = 1; k <= Integer.parseInt(a[1]); k++) LudusService.day(level, p, day + k, false); }
            case "go" -> {
                var v = io.github.iixtapout.rebuildrome.rome.life.Venue.of(level, LudusYard.LUDUS);
                if (v == null) return false;
                var at = v.at(a.length > 1 ? Double.parseDouble(a[1]) : 22.5, a.length > 1 ? Double.parseDouble(a[2]) : 1, a.length > 1 ? Double.parseDouble(a[3]) : 30);
                p.stopRiding();
                p.teleportTo(level, at.x, at.y, at.z, v.yaw(a.length > 4 ? Float.parseFloat(a[4]) : 180), a.length > 5 ? Float.parseFloat(a[5]) : 10);
            }
            case "match" -> {
                String two = a.length > 3 ? " " + (a[3].equals("me") ? "me" : s.men.get(Integer.parseInt(a[3])).id) : "";
                return LudusService.act(p, ("ludus fight " + s.offers.get(Integer.parseInt(a[1])).id + " " + s.men.get(Integer.parseInt(a[2])).id + two).split(" "));
            }
            case "offer" -> { for (int n = 0; n < 40 && s.offers.stream().noneMatch(o -> o.terms.id().equals(a[1])); n++) LudusService.offers(p, s, day + 200 + n); s.offered = day; s.offers.sort(java.util.Comparator.comparing(o -> !o.terms.id().equals(a[1]))); }
            case "rudis" -> { Man m = s.men.get(Integer.parseInt(a[1])); m.wins = Math.max(m.wins, 5); return LudusService.act(p, new String[]{"ludus", "free", "" + m.id, a[2]}); }
            case "rested" -> { for (Man m : List.copyOf(s.men)) { m.hurt = 0; m.fought = -99; } }
            default -> {
                String[] b = new String[a.length + 1];
                b[0] = "ludus";
                System.arraycopy(a, 0, b, 1, a.length);
                return LudusService.act(p, b);
            }
        }
        LudusState.get(level).setDirty();
        return true;
    }
}
