package io.github.iixtapout.rebuildrome.arena;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What tests and measurements may see of the games. */
public final class ArenaProbe {
    private ArenaProbe() {}

    static String last = "";

    public static boolean run(ServerPlayer p, int colony, String command) { return ArenaService.run(p, colony, command); }

    public static boolean busy(int colony) { return ArenaService.running(colony) != null; }

    public static int stageOf(ServerLevel level, int colony) { return ArenaState.get(level).of(colony).stage; }

    /** The opponents once the bout has begun. */
    public static List<net.minecraft.world.entity.Mob> foes(int colony) {
        ArenaMatch m = ArenaService.running(colony);
        return m == null || m.age < 90 || m.winner >= 0 ? List.of() : m.sides.get(1).stream().filter(m::standing).toList();
    }

    public static String last() { return last; }

    public static void forget(ServerLevel level, int colony) { ArenaState.get(level).forget(colony); }

    /** Tests and pictures: so many bouts of the career are won already. */
    public static void stage(ServerLevel level, int colony, int stage, double favour) {
        var r = ArenaState.get(level).of(colony);
        r.stage = stage;
        r.wins = stage + 3;
        r.favour = favour;
        r.day = ArenaService.today(level);
    }

    public static boolean ofTheGames(Entity e) { return e.getTags().contains(ArenaMatch.TAG) || e.getTags().contains(ArenaMatch.CROWD); }

    /** Lets every pair of kinds fight again and again and counts. */
    public static final class Measure {
        /** @param late the first of the two comes in last */
        private record Bout(Gladiator a, Gladiator b, boolean swapped, double blows, double body, boolean late) {
            Bout(Gladiator a, Gladiator b, boolean swapped) { this(a, b, swapped, 1, 1, false); }
        }

        private final ServerLevel level;
        private final BlockPos at;
        private final ServerPlayer judge;
        private final List<Bout> plan = new ArrayList<>();
        private final ArenaMatch[] places = new ArenaMatch[10];
        private final Bout[] what = new Bout[10];
        private final Map<String, int[]> wins = new TreeMap<>();
        private int next;

        public Measure(ServerLevel level, BlockPos at, ServerPlayer judge, int fights) {
            this.level = level;
            this.at = at;
            this.judge = judge;
            var all = List.copyOf(new TreeMap<>(Gladiator.Registry.INSTANCE.all()).values());
            // fewer than none: what is it worth to hit harder and to take more than others of one's kind (see LudusRules)
            if (fights < 0) for (int n = 0; n < -fights; n++) for (Gladiator g : all) if (List.of("thraex", "murmillo", "secutor", "retiarius").contains(g.id()))
                for (double[] f : new double[][]{{1.15, 1.15}, {1.3, 1.3}, {1.6, 1.6}, {1.4, 1}, {1, 1.4}, {1, 1}}) plan.add(new Bout(g, g, n % 2 == 1, f[0], f[1], f[0] * f[1] > 1 && n % 4 > 1));
            for (int n = 0; n < fights; n++)
                for (int i = 0; i < all.size(); i++) for (int k = i + 1; k < all.size(); k++) plan.add(new Bout(all.get(i), all.get(k), n % 2 == 1));
        }

        public boolean tick() {
            boolean idle = true;
            for (int k = 0; k < places.length; k++) {
                if (places[k] == null && next < plan.size()) {
                    Bout b = what[k] = plan.get(next++);
                    Arena arena = new Arena(at.offset((k % 5) * 34, 0, (k / 5) * 34), Direction.SOUTH, at);
                    ArenaMatch m = places[k] = new ArenaMatch(level, arena, -10 - k, judge, ArenaMatch.Kind.BET, 0);
                    if (!b.late) m.enter(b.swapped ? 1 : 0, b.a, "", b.blows, b.body);
                    m.enter(b.swapped ? 0 : 1, b.b, "");
                    if (b.late) m.enter(b.swapped ? 1 : 0, b.a, "", b.blows, b.body);
                    ArenaService.add(m);
                }
                if (places[k] == null) continue;
                idle = false;
                if (places[k].winner < 0) continue;
                Bout b = what[k];
                boolean first = places[k].winner == (b.swapped ? 1 : 0);
                int[] w = wins.computeIfAbsent(b.a.id() + (b.late ? " (late)" : "") + (b.blows * b.body == 1 ? "" : " × " + b.blows + " × " + b.body) + " / " + b.b.id(), q -> new int[3]);
                w[first ? 0 : 1]++;
                w[2] += places[k].ended - 90;
                places[k].clear();
                ArenaService.remove(places[k]);
                places[k] = null;
            }
            if (!idle) return false;
            wins.forEach((pair, w) -> RebuildRome.LOGGER.info("[Arena] {};{};{};{} s", pair, w[0], w[1], w[2] / Math.max(1, w[0] + w[1]) / 20));
            return true;
        }
    }
}
