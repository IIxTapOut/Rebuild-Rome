package io.github.iixtapout.rebuildrome.city.plan;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The rules of a good city, checked on made-up ground and on real places from the world generator. */
class CityPlannerTest {
    private static final CityPlanner.Params SIZE = CityPlanner.Params.size(150);

    private static Map<String, CityMap> lands() throws IOException {
        Map<String, CityMap> m = new LinkedHashMap<>(Lands.madeUp());
        try (var files = Files.list(Path.of("src/test/resources/terrains"))) {
            for (Path f : files.sorted().toList()) m.put(f.getFileName().toString(), f.toString().endsWith(".survey") ? Lands.survey(Files.newInputStream(f)) : Lands.read(Files.newInputStream(f)));
        }
        return m;
    }

    /** Everything reachable on foot, entrances at street level, wall closed, nothing in the water, at least one gate. */
    @TestFactory
    List<DynamicTest> citiesAreSoundEverywhere() throws IOException {
        List<DynamicTest> out = new ArrayList<>();
        lands().forEach((name, land) -> out.add(DynamicTest.dynamicTest(name, () -> {
            CityPlan p = CityPlanner.plan(land, land.w / 2, land.d / 2, Program.full(), land.w == Lands.SIZE ? SIZE : CityPlanner.Params.size(land.w / 2 - 62));
            assertNotNull(p, "no plan");
            PlanCheck c = new PlanCheck(land, p);
            assertEquals(List.of(), c.faults);
            assertTrue(c.siteEarth < 2.6, "sites are cut too deep: " + c);
            assertTrue(c.perLot < 2300, "too much earth moved: " + c);
            assertTrue(c.used > 0.25, "too much empty ground inside the wall: " + c);
        })));
        return out;
    }

    @Test
    void flatGroundTakesTheWholeProgram() {
        CityMap land = Lands.madeUp().get("flat");
        CityPlan p = CityPlanner.plan(land, Lands.MID, Lands.MID, Program.full(), SIZE);
        long houses = p.lots.stream().filter(l -> l.wish().site() != CityWish.Site.FILLER).count(), wished = Program.full().stream().filter(w -> w.site() != CityWish.Site.FILLER).count();
        assertTrue(houses > 0.95 * wished, houses + " of " + wished + " lots");
        assertTrue(p.lots.size() - houses >= 3, "hardly any gardens in the gaps: " + (p.lots.size() - houses));
        assertEquals(4, p.wall.gates().size());
        assertTrue(p.lots.stream().anyMatch(l -> l.wish().id().equals("palatium") && !l.wish().site().outside()), "the palace has no place inside the walls");
        for (Lot l : p.lots)                                          // the town hall looks onto the forum or stands right by it
            if (l.wish().id().equals("townhall")) assertTrue(Math.hypot(l.rect().centerX() - p.forum().rect().centerX(), l.rect().centerZ() - p.forum().rect().centerZ()) < 75);
    }

    /** The palace and the great temple of a foreign capital have an insula each, right beside the forum, wherever the land is not too steep. */
    @TestFactory
    List<DynamicTest> palacesStandBesideTheForum() throws IOException {
        List<DynamicTest> out = new ArrayList<>();
        int[] found = new int[2];
        Map<String, CityMap> lands = lands();
        lands.remove("swamp.survey");                                    // no king builds there (CapitalRules.score)
        lands.forEach((name, land) -> out.add(DynamicTest.dynamicTest(name, () -> {
            CityPlan p = CityPlanner.plan(land, land.w / 2, land.d / 2, Program.memphis(), CityPlanner.Params.size(Math.min(110, land.w / 2 - 62)));
            assertNotNull(p, "no plan");
            assertEquals(List.of(), new PlanCheck(land, p).faults);
            for (String id : List.of("palace", "temple")) {
                Lot l = p.lots.stream().filter(q -> q.wish().id().equals(id) && !q.wish().site().outside()).findFirst().orElse(null);
                found[0]++;
                if (l == null) continue;
                found[1]++;
                var f = p.forum().rect();
                assertTrue(Math.hypot(l.rect().centerX() - f.centerX(), l.rect().centerZ() - f.centerZ()) < 95, id + " far from the forum: " + l.rect() + " and " + f);
            }
            if (name.equals("flat")) assertEquals(2, found(p), "flat land must have both");
        })));
        out.add(DynamicTest.dynamicTest("nearly everywhere", () -> assertTrue(found[1] > 0.7 * found[0], found[1] + " of " + found[0])));
        return out;
    }

    private static int found(CityPlan p) { return (int) p.lots.stream().filter(q -> !q.wish().site().outside()).filter(q -> q.wish().id().equals("palace") || q.wish().id().equals("temple")).count(); }

    /** What stands already is never built over, and the town still works around it. */
    @Test
    void existingHousesAreLeftAlone() {
        CityMap rolling = Lands.madeUp().get("rolling");
        boolean[] fixed = new boolean[Lands.SIZE * Lands.SIZE];
        int[][] houses = {{-60, -40, 20, 16}, {30, 25, 25, 28}, {-30, 60, 14, 15}, {70, -70, 21, 22}};
        for (int[] h : houses) for (int z = 0; z < h[3]; z++) for (int x = 0; x < h[2]; x++) fixed[(Lands.MID + h[1] + z) * Lands.SIZE + Lands.MID + h[0] + x] = true;
        CityMap land = new CityMap(rolling.ground, null, fixed);
        CityPlan p = CityPlanner.plan(land, Lands.MID, Lands.MID, Program.full(), SIZE);
        assertEquals(List.of(), new PlanCheck(land, p).faults);
        for (int i = 0; i < fixed.length; i++) if (fixed[i]) assertTrue(p.use[i] == CityPlan.NATURAL && p.target[i] == land.ground.get(i % land.w, i / land.w), "touched an existing house");
    }

    /** A swamp is drained when there is nothing else, a dry place beside the water is preferred. */
    @Test
    void swampsAreDrainedOnlyIfNeeded() throws IOException {
        CityMap swamp = lands().get("swamp.survey");
        CityPlan p = CityPlanner.plan(swamp, swamp.w / 2, swamp.d / 2, Program.full(), CityPlanner.Params.size(120));
        assertTrue(p.drained && p.lots.size() > 40, p.lots.size() + " lots, drained " + p.drained);
        for (String dry : List.of("flat", "coast_south", "river", "lake")) assertFalse(CityPlanner.plan(lands().get(dry), Lands.MID, Lands.MID, Program.full(), SIZE).drained, dry);
    }

    @Test
    void aPlanSurvivesSaving() throws IOException {
        CityMap land = Lands.madeUp().get("hills");
        CityPlan p = CityPlanner.plan(land, Lands.MID, Lands.MID, Program.full(), SIZE);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        p.write(new DataOutputStream(b));
        CityPlan q = CityPlan.read(new DataInputStream(new ByteArrayInputStream(b.toByteArray())));
        assertEquals(p.lots, q.lots);
        assertEquals(p.wall, q.wall);
        assertEquals(p.insulae, q.insulae);
        assertArrayEquals(p.level, q.level);
        assertArrayEquals(p.stage, q.stage);
        byte[] a = new byte[p.w * p.d], c = new byte[p.w * p.d];
        assertArrayEquals(p.ground(land, 5, true, a), q.ground(land, 5, true, c));
        assertArrayEquals(p.target, q.ground(land, 5, true, c));
    }

    /** With every tier the buildings meant for it can be reached on foot over streets that are there by then: the builder first of all. */
    @TestFactory
    List<DynamicTest> everyRingCanBeUsed() throws IOException {
        List<DynamicTest> out = new ArrayList<>();
        lands().forEach((name, land) -> out.add(DynamicTest.dynamicTest(name, () -> {
            CityPlan p = CityPlanner.plan(land, land.w / 2, land.d / 2, Program.full(), land.w == Lands.SIZE ? SIZE : CityPlanner.Params.size(land.w / 2 - 62));
            for (Lot l : p.lots) if (l.wish().site() != CityWish.Site.FILLER) assertEquals(l.wish().tier(), l.opens(), l.wish().id() + " opens late");
            int before = 0;
            for (int tier = 0; tier <= 5; tier++) {
                byte[] use = new byte[p.w * p.d];
                p.ground(p.land(land), tier, tier == 5, use);
                boolean[] seen = new boolean[p.w * p.d];
                java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>(List.of(p.cz * p.w + p.cx));
                seen[q.peek()] = true;
                int streets = 0;
                while (!q.isEmpty()) {
                    int i = q.poll();
                    streets++;
                    for (int j : new int[]{i - 1, i + 1, i - p.w, i + p.w}) if (j >= 0 && j < use.length && !seen[j] && use[j] == CityPlan.STREET) { seen[j] = true; q.add(j); }
                }
                assertTrue(streets >= before, "tier " + tier + " loses streets");
                before = streets;
                for (Lot l : p.lots) {
                    if (l == p.forum() || l.tier() > tier) continue;
                    boolean street = false;
                    for (int k = 1; k <= 3; k++) street |= seen[(l.doorZ() + Lot.DZ[l.side()] * k) * p.w + l.doorX() + Lot.DX[l.side()] * k];
                    assertTrue(street, "tier " + tier + ": no way to " + l.wish().id());
                }
            }
        })));
        return out;
    }
}
