package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsAI;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Not a test but a measurement: the same battles with and without tactics, several times each, results in the log.
 * Only runs with {@code ./gradlew runGameTestServer -PtacticsBalance[=phalanx]}; otherwise succeeds at once. Several words
 * joined by + must all be in the name of the match: {@code army3+greek} = the Greeks against everybody at tier 3;
 * a comma separates alternatives: {@code army5+roman,army3+greek}.
 */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TacticsBalanceTests {
    private record Side(String culture, Object... units) {}
    private record Match(String name, Side a, Side b) {}

    private static final List<Match> MATCHES = new java.util.ArrayList<>(List.of(
            new Match("phalanx vs gauls", new Side("greek", "hoplite", 5, "phalangite", 7), new Side("gallic", "warrior", 12)),
            new Match("phalanx vs legion", new Side("greek", "hoplite", 5, "phalangite", 7), new Side("roman", "hastati", 6, "principes", 6)),
            new Match("phalanx vs riders", new Side("greek", "hoplite", 5, "phalangite", 7), new Side("gallic", "noble_rider", 8)),
            new Match("legion vs archers", new Side("roman", "hastati", 6, "principes", 6), new Side("scythian", "archer", 12)),
            new Match("legion vs gauls+slingers", new Side("roman", "hastati", 6, "principes", 6), new Side("gallic", "warrior", 9, "slinger", 5)),
            new Match("germans vs legion", new Side("germanic", "spearman", 12), new Side("roman", "hastati", 6, "principes", 6)),
            // "riders: …" compares the rider behaviour with that of the Recruits mod instead (tactics stay on)
            new Match("riders: horse archers vs legion", new Side("scythian", "horse_archer", 8), new Side("roman", "hastati", 8)),
            new Match("riders: horse archers vs gallic riders", new Side("scythian", "horse_archer", 8), new Side("gallic", "noble_rider", 8)),
            new Match("riders: equites vs gauls", new Side("roman", "equites", 8), new Side("gallic", "warrior", 8)),
            new Match("riders: equites vs archers", new Side("roman", "equites", 8), new Side("scythian", "archer", 10)),
            new Match("riders: equites vs hoplites", new Side("roman", "equites", 8), new Side("greek", "hoplite", 8)),
            new Match("[wedge] gallic warriors vs hastati", new Side("gallic", "warrior", 12), new Side("roman", "hastati", 12)),
            new Match("[wedge] germanic spears vs warriors", new Side("germanic", "spearman", 12), new Side("thracian", "warrior", 12)),
            new Match("[wedge] noble riders vs hastati", new Side("scythian", "noble_rider", 8), new Side("roman", "hastati", 12)),
            new Match("[wedge] equites vs hoplites", new Side("roman", "equites", 8), new Side("greek", "hoplite", 8)),
            new Match("[wedge] equites vs warriors", new Side("roman", "equites", 8), new Side("gallic", "warrior", 10)),
            new Match("[elephant][why] hastati vs warriors", new Side("roman", "hastati", 12), new Side("gallic", "warrior", 12)),
            new Match("[elephant][why] principes vs warriors", new Side("roman", "principes", 12), new Side("gallic", "warrior", 12)),
            new Match("[elephant][why] auxiliaries vs warriors", new Side("roman", "auxiliarii", 12), new Side("gallic", "warrior", 12)),
            new Match("[elephant][why] hastati vs germans", new Side("roman", "hastati", 12), new Side("germanic", "spearman", 12)),
            new Match("[elephant] 1 vs 4 hastati", new Side("carthaginian", "war_elephant", 1), new Side("roman", "hastati", 4)),
            new Match("[elephant] 1 vs 6 hastati", new Side("carthaginian", "war_elephant", 1), new Side("roman", "hastati", 6)),
            new Match("[elephant] 1 vs 4 triarii", new Side("carthaginian", "war_elephant", 1), new Side("roman", "triarii", 4)),
            new Match("[elephant] 1 vs 4 velites", new Side("carthaginian", "war_elephant", 1), new Side("roman", "velites", 4)),
            new Match("[elephant] 1 vs 4 equites", new Side("carthaginian", "war_elephant", 1), new Side("roman", "equites", 4)),
            new Match("[elephant] 1 vs 4 praetorians", new Side("carthaginian", "war_elephant", 1), new Side("roman", "praetoriani", 4)),
            new Match("[elephant] army of Hannibal vs legion", new Side("carthaginian", "libyan_spearman", 8, "war_elephant", 2), new Side("roman", "hastati", 6, "principes", 8)),
            new Match("riders: [new] singulares vs praetorians", new Side("roman", "equites_singulares", 8), new Side("roman", "praetoriani", 8)),
            new Match("riders: [new] singulares vs equites", new Side("roman", "equites_singulares", 8), new Side("roman", "equites", 8)),
            new Match("riders: [new] equites vs praetorians", new Side("roman", "equites", 8), new Side("roman", "praetoriani", 8)),
            new Match("riders: [new] singulares vs triarii", new Side("roman", "equites_singulares", 8), new Side("roman", "triarii", 8)),
            new Match("riders: [new] singulares vs auxiliaries", new Side("roman", "equites_singulares", 8), new Side("roman", "auxiliarii", 8)),
            new Match("riders: cataphracts vs legion", new Side("scythian", "cataphract", 5), new Side("roman", "hastati", 8))));
    private static final List<String> PEOPLES = List.of("roman", "greek", "gallic", "germanic", "thracian", "scythian", "illyrian", "carthaginian", "egyptian");
    private static final int ARMY = 12;
    /** "true" = all battles, any other text = only battles whose name contains it. */
    private static final String FILTER = System.getProperty("rebuildrome.tacticsBalance", "false");
    private static final int RUNS = Integer.getInteger("rebuildrome.balanceRuns", 4), LIMIT = 1500;

    private static int match, run, started;
    private static final double[][] sum = new double[2][3];
    private static List<Mob> a = List.of(), b = List.of();

    @GameTest(template = "empty", timeoutTicks = 200000, batch = "tactics_balance")
    public static void balance(GameTestHelper h) {
        if (FILTER.equals("false")) { h.succeed(); return; }
        TacticsGameTests.floor(h);
        FactionAccess fa = Integrations.factions();
        // "army3", "army5": every people against every other, twelve men as a village of that tier would send them
        for (int tier : new int[]{3, 5}) for (int i = 0; i < PEOPLES.size(); i++) for (int j = i + 1; j < PEOPLES.size(); j++)
            MATCHES.add(new Match("army" + tier + ": " + PEOPLES.get(i) + " vs " + PEOPLES.get(j), army(PEOPLES.get(i), tier), army(PEOPLES.get(j), tier)));
        java.util.Map<String, double[]> table = new java.util.TreeMap<>();
        TacticsGameTests.loop(() -> {
            if (match >= MATCHES.size()) { table.forEach((k, v) -> RebuildRome.LOGGER.info(String.format(java.util.Locale.ROOT, "[Table] %-16s won %.0f of %.0f, men left %.1f", k, v[0], v[1], v[2] / v[1]))); TacticsAI.onlyTeam = null; TacticsAI.enabled = io.github.iixtapout.rebuildrome.military.cavalry.RiderService.enabled = true; h.succeed(); return true; }
            Match m = MATCHES.get(match);
            if (!FILTER.equals("true") && java.util.Arrays.stream(FILTER.split(",")).noneMatch(f -> java.util.Arrays.stream(f.split("\\+")).allMatch(m.name::contains))) { match++; return false; }
            if (a.isEmpty()) {
                boolean first = run % 2 == 0 || m.name.startsWith("army"), riders = m.name.startsWith("riders:");
                TacticsAI.enabled = first || riders;
                io.github.iixtapout.rebuildrome.military.cavalry.RiderService.enabled = first || !riders;
                String fa1 = fa.createAiFaction("Balance A", m.a.culture).orElseThrow(), fb1 = fa.createAiFaction("Balance B", m.b.culture).orElseThrow();
                fa.setRelation(fa1, fb1, FactionAccess.Relation.ENEMY);
                TacticsAI.onlyTeam = m.name.startsWith("[wedge]") ? fa1 : null;      // the wedge of the first side against men without a commander
                a = TacticsGameTests.troop(h, m.a.culture, fa1, 16, 6, m.a.units);
                b = TacticsGameTests.troop(h, m.b.culture, fb1, 16, 34, m.b.units);
                for (var side : List.of(a, b)) for (Mob x : side) if (TacticsGameTests.rider(x)) TacticsGameTests.horse(h, x);
                started = (int) h.getTick();
                if (run == 0) for (var side : List.of(a, b)) { Mob x = side.get(0); RebuildRome.LOGGER.info("[Balance] {} {}: a blow every {} ticks, shield {}", m.name, x.getName().getString(), Integrations.units().attackInterval(x), x.getOffhandItem()); }
                return false;
            }
            long la = a.stream().filter(Mob::isAlive).count(), lb = b.stream().filter(Mob::isAlive).count();
            int took = (int) h.getTick() - started;
            if (la > 0 && lb > 0 && took < LIMIT) return false;
            boolean army = m.name.startsWith("army");
            double[] s = sum[army ? 0 : run % 2];
            if (army) for (int k = 0; k < 2; k++) {
                double[] row = table.computeIfAbsent(m.name.substring(0, 5) + " " + (k == 0 ? m.a : m.b).culture, x -> new double[3]);
                row[0] += (k == 0 ? la > lb : lb > la) ? 1 : 0;
                row[1]++;
                row[2] += k == 0 ? la : lb;
            }
            s[0] += la; s[1] += lb; s[2] += took;
            a.forEach(Mob::discard);
            b.forEach(Mob::discard);
            h.getLevel().getEntitiesOfClass(Mob.class, h.getBounds().inflate(60), io.github.iixtapout.rebuildrome.military.elephant.WarElephants::is).forEach(net.minecraft.world.entity.Entity::discard);
            h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.horse.Horse.class, h.getBounds().inflate(20)).forEach(net.minecraft.world.entity.Entity::discard);
            a = List.of();
            if (++run < (army ? RUNS : RUNS * 2)) return false;
            for (int k = 0; k < (army ? 1 : 2); k++) RebuildRome.LOGGER.info(String.format(java.util.Locale.ROOT, "[Balance] %-38s %-8s left %.1f : %.1f after %.0f ticks",
                    m.name, k == 0 ? "ours" : m.name.startsWith("riders:") ? "recruits" : "loose", sum[k][0] / RUNS, sum[k][1] / RUNS, sum[k][2] / RUNS));
            for (double[] x : sum) java.util.Arrays.fill(x, 0);
            run = 0;
            match++;
            return false;
        });
    }

    private static Side army(String culture, int tier) {
        var roles = TacticsGameTests.culture(culture).unitRoles().stream().filter(r -> r.minTier() <= tier).toList();
        Object[] units = new Object[ARMY * 2];
        for (int i = 0; i < ARMY; i++) { units[2 * i] = io.github.iixtapout.rebuildrome.military.Garrison.pick(roles, i).id(); units[2 * i + 1] = 1; }
        return new Side(culture, units);
    }
}
