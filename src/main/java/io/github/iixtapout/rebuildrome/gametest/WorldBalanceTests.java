package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.WarSimulation;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignService;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementGrowth;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Not a test but a measurement: ten realms grow, make war and send armies for many in-game days, without a player.
 * Only runs with {@code ./gradlew runGameTestServer -PworldBalance=<days>}; results in the log ({@code [World]}).
 */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorldBalanceTests {
    private static final int DAYS = Integer.getInteger("rebuildrome.worldBalance", 0), WORLDS = 6;
    private static final List<Integer> MARKS = List.of(10, 25, 50, 100, 150, 200, 300);

    @GameTest(template = "empty", timeoutTicks = 100000, batch = "world_balance")
    public static void world(GameTestHelper h) {
        if (DAYS <= 0) { h.succeed(); return; }
        ServerLevel level = h.getLevel();
        var others = new ArrayList<>(SettlementManager.get(level).all());
        long time = level.getDayTime();
        Map<Integer, double[]> sum = new HashMap<>();
        for (int w = 0; w < WORLDS; w++) run(level, new Random(100 + w), w, sum);
        for (int d : MARKS) if (sum.containsKey(d)) {
            double[] s = sum.get(d);
            RebuildRome.LOGGER.info(String.format(Locale.ROOT, "[World] day %3d: tier %.1f, realms left %.1f of 10, largest holds %.1f, at war %.1f pairs, wars begun %.1f, armies %.1f, battles %.1f, towns taken %.1f",
                    d, s[0] / WORLDS, s[1] / WORLDS, s[2] / WORLDS, s[3] / WORLDS, s[4] / WORLDS, s[5] / WORLDS, s[6] / WORLDS, s[7] / WORLDS));
        }
        SettlementManager.get(level).all().clear();
        others.forEach(SettlementManager.get(level)::add);
        level.setDayTime(time);
        h.succeed();
    }

    private static void run(ServerLevel level, Random rnd, int world, Map<Integer, double[]> sum) {
        String[] cultures = {"greek", "gallic", "germanic", "thracian", "scythian", "illyrian", "carthaginian", "egyptian", "germanic", "greek"};
        SettlementManager.get(level).all().clear();
        CampaignState st = CampaignState.get(level);
        List.copyOf(st.campaigns()).forEach(st::remove);
        List<SettlementState> all = new ArrayList<>();
        for (int i = 0; i < cultures.length; i++) {                    // about one settlement per 1000 × 1000 blocks
            BlockPos at = new BlockPos(100000 + world * 20000 + (i % 4) * 1000 + rnd.nextInt(500), 70, 100000 + (i / 4) * 1000 + rnd.nextInt(500));
            all.add(DiplomacyGameTests.settlement(level, cultures[i], "W" + world + "x" + i + "x" + System.nanoTime() % 10000, at, 1));
        }
        DiplomacyState ds = DiplomacyState.get(level);
        int wars = 0, armies = 0, battles = 0, taken = 0;
        Object seen = ds.chronicle().isEmpty() ? null : ds.chronicle().get(ds.chronicle().size() - 1);
        long now = level.getGameTime();
        for (int day = 1; day <= DAYS; day++) {
            for (var s : all) {
                var r = SettlementGrowth.advance(s.tier(), s.prosperity(), 1, 1);
                s.setTier(r.tier());
                s.setProsperity(r.prosperity());
            }
            for (var a : all) for (var b : all) {
                if (a.factionId().compareTo(b.factionId()) >= 0) continue;
                var before = ds.relation(a.factionId(), b.factionId());
                ds.setRelation(a.factionId(), b.factionId(), DiplomacyRules.drift(before));
            }
            int had = pairsAtWar(ds, all), campaigns = st.campaigns().size();
            WarSimulation.simulate(level, 5000 + day, rnd);
            wars += Math.max(0, pairsAtWar(ds, all) - had);
            armies += Math.max(0, st.campaigns().size() - campaigns);
            for (int t = 0; t < 24000; t += 20) {
                level.setDayTime(24000L * day + t);
                now += 20;
                for (var c : List.copyOf(st.campaigns())) CampaignService.step(level, st, c, now);
            }
            for (int i = ds.chronicle().size() - 1; i >= 0 && ds.chronicle().get(i) != seen; i--) {
                if (ds.chronicle().get(i).key().equals("rebuildrome.chronicle.ai_battle")) battles++;
                if (ds.chronicle().get(i).key().equals("rebuildrome.chronicle.ai_conquest")) taken++;
            }
            if (!ds.chronicle().isEmpty()) seen = ds.chronicle().get(ds.chronicle().size() - 1);
            if (!MARKS.contains(day)) continue;
            Map<String, Integer> held = new HashMap<>();
            all.forEach(s -> held.merge(s.factionId(), 1, Integer::sum));
            double[] v = {all.stream().mapToInt(SettlementState::tier).average().orElse(0), held.size(), held.values().stream().max(Integer::compare).orElse(0),
                    pairsAtWar(ds, all), wars, armies, battles, taken};
            double[] s = sum.computeIfAbsent(day, k -> new double[v.length]);
            for (int i = 0; i < v.length; i++) s[i] += v[i];
        }
        List.copyOf(st.campaigns()).forEach(st::remove);
        for (var a : all) for (var b : all) if (a.factionId().compareTo(b.factionId()) < 0)
            DiplomacyService.set(level, a.factionId(), b.factionId(), io.github.iixtapout.rebuildrome.diplomacy.Relation.NEUTRAL);
    }

    private static int pairsAtWar(DiplomacyState ds, List<SettlementState> all) {
        java.util.Set<String> pairs = new java.util.HashSet<>();
        for (var a : all) for (var b : all)
            if (a.factionId().compareTo(b.factionId()) < 0 && ds.relation(a.factionId(), b.factionId()).war()) pairs.add(a.factionId() + "|" + b.factionId());
        return pairs.size();
    }
}
