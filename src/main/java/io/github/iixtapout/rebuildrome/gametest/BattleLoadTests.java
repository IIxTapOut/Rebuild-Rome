package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a great battle costs: {@code -PbigBattle=60} lets sixty men a side fight each other and logs the time of a server tick and
 * the methods it is spent in ({@code [Load]}). Otherwise succeeds at once.
 */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BattleLoadTests {
    private static final int MEN = Integer.getInteger("rebuildrome.bigBattle", 0);

    private BattleLoadTests() {}

    /** Looks at the server thread every other millisecond and counts what it is doing. */
    private static final class Sampler extends Thread {
        final Thread server;
        final Map<String, Integer> top = new ConcurrentHashMap<>(), inside = new ConcurrentHashMap<>();
        volatile boolean on, over;
        int n;

        Sampler(Thread server) { super("load sampler"); this.server = server; setDaemon(true); }

        @Override public void run() {
            while (!over) {
                try { sleep(2); } catch (InterruptedException e) { return; }
                if (!on) continue;
                StackTraceElement[] s = server.getStackTrace();
                if (s.length < 4) continue;
                n++;
                boolean first = true;
                HashSet<String> seen = new HashSet<>();
                for (StackTraceElement e : s) {
                    String c = e.getClassName(), m = c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName();
                    if (first && !c.startsWith("java.") && !c.startsWith("jdk.") && !c.startsWith("it.unimi")) { top.merge(m, 1, Integer::sum); first = false; }
                    if (seen.add(m)) inside.merge((c.startsWith("io.github.iixtapout") ? "* " : c.startsWith("net.minecraft") || c.startsWith("java") || c.startsWith("jdk") || c.startsWith("it.unimi") || c.startsWith("net.neoforged") ? "" : "+ ") + m, 1, Integer::sum);
                }
            }
        }

        void report(String name) {
            RebuildRome.LOGGER.info("[Load] {}: {} samples", name, n);
            for (String kind : List.of("top", "ours", "mods", "all")) {
                var list = new ArrayList<>((kind.equals("top") ? top : inside).entrySet());
                if (kind.equals("ours")) list.removeIf(e -> !e.getKey().startsWith("* "));
                if (kind.equals("mods")) list.removeIf(e -> !e.getKey().startsWith("+ "));
                list.sort(java.util.Comparator.comparingInt(e -> -e.getValue()));
                StringBuilder b = new StringBuilder();
                for (var e : list.subList(0, Math.min(kind.equals("all") ? 60 : 32, list.size()))) b.append(String.format(Locale.ROOT, "%n    %5.1f %%  %s", 100.0 * e.getValue() / Math.max(1, n), e.getKey()));
                RebuildRome.LOGGER.info("[Load] {} {}:{}", name, kind, b);
            }
        }
    }

    private static List<Mob> side(GameTestHelper h, String culture, String faction, BlockPos at, int dir, Object... share) {
        List<Mob> out = new ArrayList<>();
        for (int i = 0; i < share.length; i += 2) {
            String id = (String) share[i];
            var role = TacticsGameTests.culture(culture).unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
            for (int k = 0; k < Math.round((Double) share[i + 1] * MEN); k++) {
                int n = out.size(), wide = 20;
                Mob m = Garrison.spawnUnit(h.getLevel(), role, at.offset((n % wide - wide / 2) * 2, 0, dir * (n / wide) * 2), faction);
                h.assertTrue(m != null, "no " + id);
                Integrations.units().setAggressive(m);
                if (role.mounted()) TacticsGameTests.horse(h, m);
                out.add(m);
            }
        }
        return out;
    }

    @GameTest(template = "empty_small", timeoutTicks = 20000, batch = "battle_load")
    public static void a_great_battle(GameTestHelper h) {
        if (MEN <= 0) { h.succeed(); return; }
        BlockPos mid = CityGameTests.middle(h, 62000);
        CityGameTests.force(h.getLevel(), mid, 90, 0, true);
        FactionAccess fa = Integrations.factions();
        String rome = fa.createAiFaction("Last Rom", "roman").orElseThrow(), gauls = fa.createAiFaction("Last Gallier", "gallic").orElseThrow();
        List<List<Mob>> men = new ArrayList<>();
        Sampler s = new Sampler(Thread.currentThread());
        s.start();
        long[] began = {0};
        double[] sum = new double[3];                                   // time, ticks, worst
        int[] t = {0};
        boolean[] done = {false};
        var pre = new java.util.function.Consumer<ServerTickEvent.Pre>() { @Override public void accept(ServerTickEvent.Pre e) { began[0] = System.nanoTime(); } };
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, pre);
        TacticsGameTests.loop(() -> {
            int now = t[0]++;
            double ms = (System.nanoTime() - began[0]) / 1e6;
            if (now == 40) {
                men.add(side(h, "roman", rome, mid.offset(0, 0, -26), -1, "hastati", 0.33, "principes", 0.33, "triarii", 0.1, "sagittarii", 0.14, "equites", 0.1));
                men.add(side(h, "gallic", gauls, mid.offset(0, 0, 26), 1, "warrior", 0.66, "slinger", 0.17, "noble_rider", 0.17));
                RebuildRome.LOGGER.info("[Load] {} against {}", men.get(0).size(), men.get(1).size());
            }
            if (now == 100) s.on = true;                                 // the lines stand, nobody is an enemy yet
            if (now > 100 && now <= 240) { sum[0] += ms; sum[1]++; sum[2] = Math.max(sum[2], ms); }
            if (now == 240) {
                s.on = false;
                RebuildRome.LOGGER.info(String.format(Locale.ROOT, "[Load] standing: %.1f ms a tick, worst %.0f", sum[0] / sum[1], sum[2]));
                s.report("standing");
                s.top.clear(); s.inside.clear(); s.n = 0;
                java.util.Arrays.fill(sum, 0);
                fa.setRelation(rome, gauls, FactionAccess.Relation.ENEMY);
            }
            if (now == 260) s.on = true;
            if (now > 260) { sum[0] += ms; sum[1]++; sum[2] = Math.max(sum[2], ms); }
            if (now > 260 && now % 100 == 0) {
                long a = men.get(0).stream().filter(Mob::isAlive).count(), b = men.get(1).stream().filter(Mob::isAlive).count();
                RebuildRome.LOGGER.info(String.format(Locale.ROOT, "[Load] tick %d: %.1f ms a tick, worst %.0f, %d : %d left", now, sum[0] / sum[1], sum[2], a, b));
                if (now >= 3600 || a < 10 || b < 10) {
                    s.on = false;
                    s.over = true;
                    s.report("fighting");
                    NeoForge.EVENT_BUS.unregister(pre);
                    men.forEach(l -> l.forEach(m -> { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); }));
                    CityGameTests.force(h.getLevel(), mid, 90, 0, false);
                    done[0] = true;
                    return true;
                }
                java.util.Arrays.fill(sum, 0);
            }
            return false;
        });
        h.succeedWhen(() -> h.assertTrue(done[0], "they still fight"));
    }
}
