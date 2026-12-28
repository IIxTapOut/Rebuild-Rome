package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalDefinition;
import io.github.iixtapout.rebuildrome.capital.CapitalLoot;
import io.github.iixtapout.rebuildrome.capital.CapitalRules;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.capital.RulerService;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.iixtapout.rebuildrome.gametest.CityGameTests.require;

/** Capitals of the foreign peoples: their data, and one built from the first survey to the king on his throne. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CapitalGameTests {
    private CapitalGameTests() {}

    /** Every capital has all its pieces, a palace in its city plan with the seat of the ruler in it, and a ruler with a face. */
    @GameTest(template = "empty_small", timeoutTicks = 1200)
    public static void capitals_are_complete(GameTestHelper helper) {
        var all = CityCatalog.INSTANCE.buildings();
        helper.succeedWhen(() -> {
            helper.assertTrue(all.isDone(), "still measuring");
            var capitals = CapitalDefinition.Registry.INSTANCE.all();
            helper.assertTrue(!capitals.isEmpty(), "no capitals");
            for (CapitalDefinition d : capitals) {
                var palace = all.join().get(d.palace());
                helper.assertTrue(palace != null && palace.people().equals(d.people()), d.name() + ": no palace " + d.palace());
                helper.assertTrue(d.home() || RulerService.kings().contains(d.culture()), d.name() + ": no face for the ruler");
                var bp = BlueprintLocator.load(palace.pack().path() + "/" + palace.entry().path() + ".blueprint").orElseThrow();
                BlockPos seat = new BlockPos(bp.anchor()[0], bp.anchor()[1], bp.anchor()[2]).offset(d.throne()[0], d.throne()[1], d.throne()[2]);
                String s = bp.blockId(seat.getX(), seat.getY(), seat.getZ());
                helper.assertTrue(s.endsWith("_stairs"), d.name() + ": no throne at " + seat.toShortString() + " but " + s);
                for (var p : d.wonder().pieces()) {
                    helper.assertTrue(BlueprintLocator.exists(p.path() + ".blueprint"), "missing " + p.path());
                    helper.assertTrue(Math.max(Math.abs(p.dx()), Math.abs(p.dz())) <= d.wonder().reach(), p.path() + " lies outside the land of the wonder");
                }
                helper.assertTrue(all.join().values().stream().filter(b -> b.people().equals(d.people())).count() >= 12, d.name() + ": too few kinds of buildings");
            }
        });
    }

    /** Before anybody has been anywhere every realm is on the map by name and rough region, and no capital is. */
    /** Every building a drawn city names is on its list often enough, small cities included. */
    @GameTest(template = "empty_small", timeoutTicks = 1200)
    public static void drawn_cities_get_everything_drawn(GameTestHelper helper) {
        var all = CityCatalog.INSTANCE.buildings();
        helper.succeedWhen(() -> {
            helper.assertTrue(all.isDone(), "buildings are being read");
            int cities = 0;
            for (String people : CityCatalog.INSTANCE.drawn()) {
                var core = CityCatalog.INSTANCE.core(people);
                var missing = core.missing(CityCatalog.wishes(all.join(), 5, java.util.Map.of(), core.radius(), people).stream().map(w -> w.id()).toList());
                if (!missing.isEmpty()) throw new IllegalStateException(people + " does not get " + missing);
                cities++;
            }
            helper.assertTrue(cities >= 29, "only " + cities + " drawn cities");
        });
    }

    @GameTest(template = "empty_small", timeoutTicks = 200)
    public static void the_realms_are_on_the_map_from_the_beginning(GameTestHelper helper) {
        var level = helper.getLevel();
        CapitalState st = CapitalState.get(level);
        java.util.List<String> added = new java.util.ArrayList<>();
        var all = CapitalDefinition.Registry.INSTANCE.all();
        for (int i = 0; i < all.size(); i++) {                                  // as after the search in a new world; all within one tick
            if (st.of(all.get(i).culture()) != null) continue;
            var c = new CapitalState.Capital(all.get(i).culture());
            c.site = new BlockPos(200000 + i % 3 * 2600, 70, 200000 + i / 3 * 2600);
            st.put(c);
            added.add(c.culture);
        }
        try {
            var realms = io.github.iixtapout.rebuildrome.map.MapService.realms(level);
            require(realms.size() == st.all().stream().filter(c -> c.phase != CapitalState.Phase.NOWHERE).count(), "realms on the map: " + realms.size());
            java.util.Set<Integer> colours = new java.util.HashSet<>();
            for (int i = 0; i < realms.size(); i++) {
                var t = realms.getCompound(i);
                BlockPos site = st.of(t.getString("culture")).site;
                require(colours.add(t.getInt("color")), "two realms in one colour");
                double off = Math.hypot(t.getInt("x") - site.getX(), t.getInt("z") - site.getZ());
                require(off > 250 && off < 700, t.getString("culture") + ": the name stands " + (int) off + " blocks from the capital");
                require(t.getIntArray("xs").length > 20 && t.getIntArray("xs").length == t.getIntArray("zs").length, "no outline");
            }
        } finally {
            added.forEach(st::remove);
        }
        helper.succeed();
    }

    /** A capital on dunes: planned, built and settled; one can walk through it, the king sits on his throne and can be talked to. */
    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital")
    public static void capital_rises_with_its_king(GameTestHelper helper) { rises(helper, "egyptian", 27000); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital_greek")
    public static void rhodes_rises_with_its_king(GameTestHelper helper) { rises(helper, "greek", 30000); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital_carthaginian")
    public static void carthage_rises_with_its_suffet(GameTestHelper helper) { rises(helper, "carthaginian", 33000); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital_gallic")
    public static void bibracte_rises_with_its_rix(GameTestHelper helper) { rises(helper, "gallic", 36000); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital_germanic")
    public static void marobudum_rises_with_its_king(GameTestHelper helper) { rises(helper, "germanic", 39000); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital_scythian")
    public static void gelonos_rises_with_its_king(GameTestHelper helper) { rises(helper, "scythian", 42000); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital_thracian")
    public static void sarmizegetusa_rises_with_its_king(GameTestHelper helper) { rises(helper, "thracian", 45000); }

    @GameTest(template = "empty_small", timeoutTicks = 60000, batch = "capital_illyrian")
    public static void skodra_rises_with_its_king(GameTestHelper helper) { rises(helper, "illyrian", 48000); }

    /** The war harbour of Carthage on a coast, turned to the east: it lies on the level of the sea, and a ship gets from its basin to the open water. */
    @GameTest(template = "empty_small", timeoutTicks = 30000, batch = "capital_harbour")
    public static void the_harbour_opens_to_the_sea(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = CityGameTests.middle(helper, 52000);
        CapitalDefinition d = CapitalDefinition.Registry.INSTANCE.of("carthaginian");
        int half = 205;
        CapitalState.Capital c = new CapitalState.Capital("carthaginian");
        CityGameTests.land(helper, mid, half, (x, z) -> x < 90 ? 4 + 2 * Math.sin(z / 23.0) + Math.cos(x / 17.0) : Math.max(-11, 4 - (x - 90) / 2.5 + Math.sin(z / 9.0)), 0, 0, () -> {
            c.phase = CapitalState.Phase.STANDING;
            c.site = mid.offset(-2000, 0, 0);
            c.settlement = java.util.UUID.randomUUID();
            c.wonder = mid.above(1);
            c.wonderTurns = 3;
            CapitalState.get(level).put(c);
        });
        helper.onEachTick(() -> { if (c.wonder != null && !c.wonderBuilt && helper.getTick() % 2 == 0) CapitalService.push(level, c); });
        helper.succeedWhen(() -> {
            helper.assertTrue(c.wonderBuilt, "still under construction");
            SceneExporter.export(level, mid.offset(-110, -14, -110), mid.offset(200, 45, 110), "capital_harbour");
            CapitalState.get(level).remove("carthaginian");
            require(c.wonder.getY() == mid.getY() + 1, "the harbour does not lie on the level of the sea: " + (c.wonder.getY() - mid.getY() - 1));
            var seen = new java.util.HashSet<Long>();
            var q = new java.util.ArrayDeque<BlockPos>();
            BlockPos from = mid.offset(d.wonder().mouth() - 6, 0, 0);
            q.add(from);
            int farthest = 0;
            while (!q.isEmpty()) {                                       // a boat on the water
                BlockPos p = q.poll();
                if (!seen.add(p.asLong()) || Math.abs(p.getX() - mid.getX()) > half - 4 || Math.abs(p.getZ() - mid.getZ()) > half - 4) continue;
                if (!level.getFluidState(p).is(net.minecraft.world.level.material.Fluids.WATER) || !level.getBlockState(p.above()).isAir()) continue;
                farthest = Math.max(farthest, p.getX() - mid.getX());
                for (var way : net.minecraft.core.Direction.Plane.HORIZONTAL) q.add(p.relative(way));
            }
            RebuildRome.LOGGER.info("[GameTest] capital: a boat gets {} blocks out of the harbour", farthest - d.wonder().mouth());
            require(farthest > half - 12, "a boat gets only " + (farthest - d.wonder().mouth()) + " blocks out of the harbour");
        });
    }

    static void rises(GameTestHelper helper, String people, int away) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = CityGameTests.middle(helper, away);
        CapitalDefinition d = CapitalDefinition.Registry.INSTANCE.of(people);
        int half = d.radius() + 62;
        CapitalState.Capital[] c = new CapitalState.Capital[1];
        CityGameTests.land(helper, mid, half, (x, z) -> 12 + 4 * Math.sin(x / 31.0) + 3 * Math.cos(z / 24.0), -99, 0, () -> c[0] = CapitalService.found(level, people, mid.above(13)));
        helper.onEachTick(() -> {
            if (c[0] != null && c[0].phase == CapitalState.Phase.BUILDING && helper.getTick() % 40 == 0) CapitalService.push(level, c[0]);
        });
        RomeLife[] days = new RomeLife[1];
        RomeSchool[] school = new RomeSchool[1];
        RomeWar[] war = new RomeWar[1];
        String[] broken = {null};
        helper.succeedWhen(() -> {
            helper.assertTrue(broken[0] == null, broken[0]);
            if (c[0] != null && c[0].phase != CapitalState.Phase.BUILDING && c[0].phase != CapitalState.Phase.STANDING) throw new IllegalStateException("does not fit here");
            helper.assertTrue(c[0] != null && c[0].phase == CapitalState.Phase.STANDING, "still under construction");
            SettlementState s = SettlementManager.get(level).get(c[0].settlement).orElseThrow();
            CityState.City city = CityState.get(level).of(s.id());
            if (days[0] != null) {                                       // Rome stands: now she shall live, and then be fought for
                boolean over = true;
                try {
                    if (war[0] == null) {
                        if (school[0] == null) { if (days[0].step()) { days[0].end(); school[0] = new RomeSchool(level, city); } }
                        else if (school[0].step()) { school[0].end(); war[0] = new RomeWar(level, city, s); }
                        over = false;
                    } else over = war[0].step();
                } catch (RuntimeException e) {
                    RebuildRome.LOGGER.error("[GameTest] Rome: {}", e.getMessage(), e);
                    broken[0] = String.valueOf(e.getMessage());
                    throw e;
                } finally {
                    if (over) {
                        if (war[0] != null) war[0].end(); else if (school[0] != null) school[0].end(); else days[0].end();
                        clear(level, city, people, s, mid, half);
                    }
                }
                helper.assertTrue(over, "the days go by");
                return;
            }
            boolean lives = false;
            try {
                CityGameTests.check(level, city, "capital", false);
                double[] feet = CityGameTests.walk(level, city);
                // the way from the street through the gate and the court to the steps of the throne
                var palace = city.plan.lots.stream().filter(l -> l.wish().id().equals(d.palace())).findFirst().orElseThrow();
                var king = RulerService.enthrone(level, c[0]).orElseThrow(() -> new IllegalStateException("no king"));
                require(king.isPassenger(), "the king does not sit");
                require(near(level, city, feet, palace.rect(), king.blockPosition()), "nobody can walk up to the throne at " + king.blockPosition().toShortString());
                if (d.home()) {
                    var core = CityCatalog.INSTANCE.core(d.people());
                    long great = city.plan.lots.stream().filter(l -> core.holds(l.wish().id())).count();
                    require(great == core.size(), "only " + great + " of " + core.size() + " great buildings");
                    require(city.plan.arches.size() == 3, "arches: " + city.plan.arches.size());
                    for (var a : city.plan.arches) require(!level.getBlockState(new BlockPos(city.x0 + a.x(), a.level() + 9, city.z0 + a.z())).isAir(), "no arch at " + a.x() + " " + a.z());
                    long fathers = level.getEntitiesOfClass(net.minecraft.world.entity.npc.WanderingTrader.class, new AABB(king.blockPosition()).inflate(40), e -> e.getPersistentData().contains(RulerService.COURT)).size();
                    require(fathers >= 12, "only " + fathers + " senators");
                }
                int[] men = Garrison.count(level, s.center(), s.id()), full = Garrison.strength(level, s);
                RebuildRome.LOGGER.info("[GameTest] capital: {} foot and {} riders of {} and {}, {} lots", men[0], men[1], full[0], full[1], city.plan.lots.size());
                require(full[0] == (d.home() ? CapitalRules.ROME_FOOT : CapitalRules.FOOT) && men[0] >= full[0] - 2 && men[1] >= full[1] - 2, "garrison " + men[0] + "+" + men[1]);
                require(s.capital() && s.rank() == CapitalRules.RANK, "not a capital");
                var merchants = level.getEntitiesOfClass(net.minecraft.world.entity.npc.WanderingTrader.class, new AABB(s.center()).inflate(90, 40, 90), e -> e != king);
                require(merchants.size() >= 2, "merchants are missing: " + merchants.size());
                if (d.home()) {
                    DomusGameTests.inRome(level);
                    days[0] = new RomeLife(level, city);
                    lives = true;
                    helper.assertTrue(false, "the days go by");
                }
                BlockPos chest = BlockPos.betweenClosedStream(new AABB(king.blockPosition()).inflate(26, 8, 26)).map(BlockPos::immutable)
                        .filter(b -> level.getBlockEntity(b) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity e && e.getLootTable() != null).findFirst().orElse(null);
                require(chest != null, "the treasury is empty");
                require(CapitalLoot.owner(level, chest, new boolean[1]) == c[0], "nobody misses the treasure at " + chest.toShortString());
                // two loyal towns follow their king into the war
                SettlementState town = DiplomacyGameTests.settlement(level, people, "Treu" + System.nanoTime() % 10000, mid.offset(900, 0, 0), 2);
                String player = "rr_test_capital_" + System.nanoTime() % 100000;
                require(CapitalService.loyal(level, s).contains(town), "the town does not follow the king");
                CapitalService.follow(level, player, s, DiplomacyRules.Action.DECLARE_WAR);
                require(DiplomacyState.get(level).relation(player, town.factionId()).war(), "the towns stay at peace while their king is at war");
                CapitalService.follow(level, player, s, DiplomacyRules.Action.OFFER_PEACE);
                require(!DiplomacyState.get(level).relation(player, town.factionId()).war(), "the towns go on fighting after the peace");
                SettlementManager.get(level).remove(town.id());
            } catch (IllegalStateException e) {
                RebuildRome.LOGGER.error("[GameTest] capital: {}", e.getMessage());
                throw e;
            } finally {
                SceneExporter.export(level, mid.offset(-half + 20, -2, -half + 20), mid.offset(half - 20, 75, half - 20), "capital_" + people);
                if (!lives) clear(level, city, people, s, mid, half);
            }
        });
    }

    private static void clear(ServerLevel level, CityState.City city, String people, SettlementState s, BlockPos mid, int half) {
        CityState.get(level).remove(city);
        CapitalState.get(level).remove(people);
        SettlementManager.get(level).remove(s.id());
        CityGameTests.force(level, mid, half, 0, false);
    }

    /** On foot over floors and steps from the street in front of the building to within three blocks of a place inside. */
    static boolean near(ServerLevel level, CityState.City c, double[] street, io.github.iixtapout.rebuildrome.settlement.plan.Rect r, BlockPos goal) {
        int w = c.plan.w;
        double[] feet = street.clone();
        var q = new java.util.ArrayDeque<Integer>();
        for (int z = r.minZ() - 2; z <= r.maxZ() + 2; z++) for (int x = r.minX() - 2; x <= r.maxX() + 2; x++) if (!Double.isNaN(feet[z * w + x])) q.add(z * w + x);
        double closest = 99;
        String where = "";
        while (!q.isEmpty()) {
            int i = q.poll();
            double far = Math.hypot(c.x0 + i % w - goal.getX(), c.z0 + i / w - goal.getZ());
            if (far < closest) { closest = far; where = (c.x0 + i % w) + " " + feet[i] + " " + (c.z0 + i / w); }
            if (Math.hypot(c.x0 + i % w - goal.getX(), c.z0 + i / w - goal.getZ()) < 3 && Math.abs(feet[i] - goal.getY()) < 2.5) return true;
            for (int k = 0; k < 4; k++) {
                int x = i % w + (k == 0 ? 1 : k == 1 ? -1 : 0), z = i / w + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (!r.expand(2).contains(x, z) || !Double.isNaN(feet[z * w + x])) continue;
                double g = FormationService.ground(level, c.x0 + x + 0.5, c.z0 + z + 0.5, feet[i]);
                for (int up = 0; up < 2; up++) {                                // a door one opens by hand is no obstacle
                    var door = level.getBlockState(BlockPos.containing(c.x0 + x, feet[i] + 0.01 + up, c.z0 + z));
                    if (door.is(net.minecraft.tags.BlockTags.WOODEN_DOORS) && door.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
                        g = Math.floor(feet[i] + 0.01) + up;
                        break;
                    }
                }
                if (Double.isNaN(g) || Math.abs(g - feet[i]) > 1.08) continue;
                feet[z * w + x] = g;
                q.add(z * w + x);
            }
        }
        RebuildRome.LOGGER.info("[GameTest] capital: closest to {} one gets at {}", goal.toShortString(), where);
        for (int z = r.minZ() - 1; z <= r.maxZ() + 1; z++) {                    // heights above the street, . = not reached
            StringBuilder row = new StringBuilder();
            for (int x = r.minX() - 1; x <= r.maxX() + 1; x++) {
                double f = feet[z * w + x];
                row.append(c.x0 + x == goal.getX() && c.z0 + z == goal.getZ() ? 'K' : Double.isNaN(f) ? '.' : (char) ('0' + Math.max(0, Math.min(30, (int) Math.round(f - goal.getY() + 5)))));
            }
            RebuildRome.LOGGER.info("[GameTest] capital: {}", row);
        }
        return false;
    }
}
