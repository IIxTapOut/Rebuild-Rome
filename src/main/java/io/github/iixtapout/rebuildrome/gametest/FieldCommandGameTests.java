package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsAI;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** The general of an army without a player: line, reserve and archers; the lines meet and the battle comes to an end. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FieldCommandGameTests {
    private FieldCommandGameTests() {}

    private static List<Mob> men(GameTestHelper h, String culture, String faction, BlockPos at, int dir, Object... units) {
        List<Mob> out = new ArrayList<>();
        for (int i = 0; i < units.length; i += 2) {
            String id = (String) units[i];
            var role = TacticsGameTests.culture(culture).unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
            for (int k = 0; k < (Integer) units[i + 1]; k++) {
                int n = out.size();
                Mob m = Garrison.spawnUnit(h.getLevel(), role, at.offset((n % 10 - 5) * 2, 0, dir * (n / 10) * 2), faction);
                h.assertTrue(m != null, "no " + id);
                Integrations.units().setAggressive(m);
                out.add(m);
            }
        }
        return out;
    }

    @GameTest(template = "empty_small", timeoutTicks = 3000, batch = "field_command")
    public static void a_general_draws_up_his_army(GameTestHelper h) {
        BlockPos mid = CityGameTests.middle(h, 64500);
        CityGameTests.force(h.getLevel(), mid, 70, 0, true);
        FactionAccess fa = Integrations.factions();
        String rome = fa.createAiFaction("Feld Rom", "roman").orElseThrow(), germans = fa.createAiFaction("Feld Germanen", "germanic").orElseThrow();
        List<List<Mob>> all = new ArrayList<>();
        int[] t = {0};
        int[][] seen = new int[2][];
        TacticsGameTests.loop(() -> {
            int now = t[0]++;
            if (now == 40) {
                all.add(men(h, "roman", rome, mid.offset(0, 0, -20), -1, "hastati", 25, "sagittarii", 5));
                all.add(men(h, "germanic", germans, mid.offset(0, 0, 20), 1, "spearman", 30));
                fa.setRelation(rome, germans, FactionAccess.Relation.ENEMY);
            }
            if (now > 40 && !all.isEmpty()) for (int i = 0; i < 2; i++) {
                int[] a = TacticsAI.army(h.getLevel(), all.get(i).get(0).getTeam() == null ? "" : all.get(i).get(0).getTeam().getName());
                if (a != null && seen[i] == null) seen[i] = a;
            }
            return t[0] > 2900 || all.size() == 2 && all.stream().anyMatch(l -> l.stream().filter(Mob::isAlive).count() < 8);
        });
        h.succeedWhen(() -> {
            h.assertTrue(all.size() == 2, "not yet there");
            h.assertTrue(seen[0] != null && seen[1] != null, "no general draws up his army");
            h.assertTrue(seen[0][0] >= 2 && seen[0][1] >= 5 && seen[0][2] == 5, "Rome: line, reserve, archers expected, got " + java.util.Arrays.toString(seen[0]));
            h.assertTrue(seen[1][0] >= 2, "the Germans have no line");
            h.assertTrue(all.stream().anyMatch(l -> l.stream().filter(Mob::isAlive).count() < 8), "nobody has won yet");
            all.forEach(l -> l.forEach(Mob::discard));
            CityGameTests.force(h.getLevel(), mid, 70, 0, false);
        });
    }
}
