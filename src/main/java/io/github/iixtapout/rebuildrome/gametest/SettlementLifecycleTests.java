package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.SettlementService;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** M3: founding = faction + garrison + persistence. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SettlementLifecycleTests {

    @GameTest(template = "empty_small")
    public static void settlement_state_persists(GameTestHelper helper) {
        SettlementState s = new SettlementState(UUID.randomUUID(), "greek", "Testos", new BlockPos(10, 70, -20),
                new BlockPos(-64, 0, -94), 2, "rr_testos", 1234L);
        s.plots().add(new SettlementState.PlotState(new Rect(1, 2, 18, 20), "fundamentals/residence", 3, 2, false, 2));
        SettlementManager m = new SettlementManager();
        m.add(s);
        m.markCellProcessed(42L);
        var tag = m.save(new net.minecraft.nbt.CompoundTag(), helper.getLevel().registryAccess());
        SettlementManager back = SettlementManager.load(tag, helper.getLevel().registryAccess());
        SettlementState t = back.get(s.id()).orElseThrow();
        helper.assertTrue(t.name().equals("Testos") && t.tier() == 2 && t.factionId().equals("rr_testos"), "fields lost");
        helper.assertTrue(t.plots().size() == 1 && t.plots().get(0).equals(s.plots().get(0)), "plots lost");
        helper.assertTrue(back.isCellProcessed(42L), "processed cells lost");
        helper.succeed();
    }

    /** World generation picks the culture from the biome (incl. Nature's Spirit biomes). */
    @GameTest(template = "empty_small")
    public static void spawner_chooses_culture_by_biome(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        java.util.function.Function<String, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> b = id ->
                biomes.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                        net.minecraft.resources.ResourceLocation.parse(id)));
        String cypress = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply("natures_spirit:cypress_fields"), 0.0);
        String chaparral = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply("natures_spirit:chaparral"), 0.0);
        String taiga = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply("minecraft:taiga"), 0.0);
        String ocean = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply("minecraft:deep_ocean"), 0.0);
        helper.assertTrue("greek".equals(cypress), "cypress fields -> " + cypress);
        helper.assertTrue("greek".equals(chaparral), "chaparral -> " + chaparral);
        helper.assertTrue("germanic".equals(taiga), "taiga -> " + taiga);
        helper.assertTrue(ocean == null, "ocean -> " + ocean);
        String meadow = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply("minecraft:meadow"), 0.0);
        String sunflower = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply("minecraft:sunflower_plains"), 0.0);
        String shore = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply("minecraft:stony_shore"), 0.0);
        helper.assertTrue("thracian".equals(meadow), "meadow -> " + meadow);
        helper.assertTrue("scythian".equals(sunflower), "sunflower plains -> " + sunflower);
        helper.assertTrue("illyrian".equals(shore), "stony shore -> " + shore);
        for (String[] w : new String[][]{{"minecraft:savanna", "carthaginian"}, {"minecraft:jungle", "carthaginian"}, {"natures_spirit:tropical_woods", "carthaginian"},
                {"minecraft:desert", "egyptian"}, {"minecraft:badlands", "egyptian"}, {"natures_spirit:lively_dunes", "egyptian"}}) {
            String is = io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.chooseCulture(biomes, b.apply(w[0]), 0.0);
            helper.assertTrue(w[1].equals(is), w[0] + " -> " + is);
        }
        helper.succeed();
    }

    /** A real MineColonies colony keeps AI settlements away (settlements.minColonyDistance). */
    @GameTest(template = "empty_small")
    public static void spawner_keeps_distance_to_player_colony(GameTestHelper helper) {
        var colonies = io.github.iixtapout.rebuildrome.integration.Integrations.colonies();
        var level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        // FakePlayer: never joins the player list, so no mod sends it network packets
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        int id = colonies.createColonyForTest(level, center, player, "Roma Testis");
        helper.assertTrue(id >= 0, "colony could not be created");
        try {
            helper.assertTrue(colonies.colonyCenters(level).stream().anyMatch(c -> c.distManhattan(center) <= 2),
                    "colony centre not reported: " + colonies.colonyCenters(level));
            helper.assertTrue(io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.tooCloseToColony(level, center.getX() + 200, center.getZ()),
                    "site 200 blocks from the colony was allowed");
            helper.assertFalse(io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.tooCloseToColony(level, center.getX() + 400, center.getZ()),
                    "site 400 blocks from the colony was refused");
        } finally {
            colonies.deleteColonyForTest(level, id);
        }
        helper.succeed();
    }

    @GameTest(template = "village", timeoutTicks = 12000)
    public static void founded_settlement_has_faction_and_garrison(GameTestHelper helper) {
        for (int z = 0; z < 150; z++)
            for (int x = 0; x < 150; x++) {
                int h = (int) Math.round(8 + 2 * Math.sin(x / 15.0) + 2 * Math.cos(z / 19.0));
                for (int y = 1; y <= h; y++)
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            (y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
            }
        BlockPos center = helper.absolutePos(new BlockPos(75, 8, 75));
        var founded = SettlementService.found(helper.getLevel(), center, "greek", 1, 777L, 4).orElseThrow();
        SettlementState state = founded.state();
        helper.assertTrue(state.factionId() != null && Integrations.factions().factionExists(state.factionId()),
                "no Recruits faction for " + state.name());
        helper.assertTrue(SettlementManager.get(helper.getLevel()).get(state.id()).isPresent(), "settlement not persisted");

        helper.succeedWhen(() -> {
            helper.assertTrue(founded.built().ticket().isDone(), "still building");
            var area = new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(150, 48, 150);
            var soldiers = helper.getLevel().getEntitiesOfClass(Mob.class, area,
                    m -> BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getNamespace().equals("recruits"));
            helper.assertTrue(soldiers.size() >= 4, "garrison too small: " + soldiers.size());
            for (Mob m : soldiers) {
                helper.assertTrue(m.getTeam() != null && m.getTeam().getName().equals(state.factionId()), "soldier not in faction");
                var chest = BuiltInRegistries.ITEM.getKey(m.getItemBySlot(EquipmentSlot.CHEST).getItem());
                var head = BuiltInRegistries.ITEM.getKey(m.getItemBySlot(EquipmentSlot.HEAD).getItem());
                helper.assertTrue(chest.getNamespace().equals("antiquelegacy") || head.getNamespace().equals("antiquelegacy"),
                        "soldier without antique gear: head=" + head + " chest=" + chest);
            }
            RebuildRome.LOGGER.info("[GameTest] {} founded with {} soldiers, faction {}", state.name(), soldiers.size(), state.factionId());
        });
    }

    /** Garrison duties: gate guards at the street ends, patrols that keep walking, riders on horseback. */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void garrison_guards_and_patrols(GameTestHelper helper) {
        for (int z = 0; z < 150; z++)
            for (int x = 0; x < 150; x++) {
                int h = (int) Math.round(8 + 1.5 * Math.sin(x / 21.0) + 1.5 * Math.cos(z / 17.0));
                for (int y = 1; y <= h; y++)
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            (y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
            }
        BlockPos center = helper.absolutePos(new BlockPos(75, 8, 75));
        var founded = SettlementService.found(helper.getLevel(), center, "greek", 3, 4242L, 6).orElseThrow();
        var built = founded.built();
        var guards = io.github.iixtapout.rebuildrome.military.GuardPlan.of(built.plan());
        long[] doneAt = {-1};
        java.util.Map<java.util.UUID, Integer> startIdx = new java.util.HashMap<>();
        helper.succeedWhen(() -> {
            helper.assertTrue(built.ticket().isDone(), "still building");
            var level = helper.getLevel();
            var area = new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(150, 48, 150);
            var soldiers = level.getEntitiesOfClass(Mob.class, area,
                    m -> m.getPersistentData().contains(io.github.iixtapout.rebuildrome.military.Duty.KEY));
            if (doneAt[0] < 0) {
                doneAt[0] = level.getGameTime();
                soldiers.forEach(m -> startIdx.put(m.getUUID(), io.github.iixtapout.rebuildrome.military.Duty.waypointIndex(m)));
            }
            helper.assertTrue(level.getGameTime() - doneAt[0] >= 900, "waiting for the garrison to walk");
            int gateGuards = 0, gateOk = 0, patrols = 0, moved = 0, riders = 0, mounted = 0;
            for (Mob m : soldiers) {
                String kind = io.github.iixtapout.rebuildrome.military.Duty.kind(m);
                boolean rider = BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath().equals("horseman");
                if (rider) { riders++; if (m.getVehicle() != null) mounted++; }
                if (kind.equals("patrol")) {
                    patrols++;
                    if (!startIdx.getOrDefault(m.getUUID(), -1).equals(io.github.iixtapout.rebuildrome.military.Duty.waypointIndex(m))) moved++;
                } else if (!rider) {
                    for (int[] g : guards.gates()) {
                        double d = Math.hypot(m.getX() - (built.origin().getX() + g[0]), m.getZ() - (built.origin().getZ() + g[1]));
                        if (d < 30) { gateGuards++; if (d < 5) gateOk++; break; }
                    }
                }
            }
            RebuildRome.LOGGER.info("[GameTest] garrison: {} soldiers, gate guards {}/{} at post, patrols {} ({} moved on), riders {} ({} mounted)",
                    soldiers.size(), gateOk, gateGuards, patrols, moved, riders, mounted);
            helper.assertTrue(soldiers.size() >= 8, "garrison too small: " + soldiers.size());
            helper.assertTrue(gateGuards >= 2 && gateOk == gateGuards, "gate guards not at their posts: " + gateOk + "/" + gateGuards);
            helper.assertTrue(patrols >= 2 && moved == patrols, "patrols stuck: " + moved + "/" + patrols);
            helper.assertTrue(riders >= 2 && mounted == riders, "riders without horse: " + mounted + "/" + riders);
        });
    }

    /** Growth: a village grows twice; new plots are built without floating, the garrison is reinforced. */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void settlement_grows_and_builds(GameTestHelper helper) {
        for (int z = 0; z < 150; z++)
            for (int x = 0; x < 150; x++) {
                int h = (int) Math.round(8 + 2 * Math.sin(x / 19.0) + 1.5 * Math.cos(z / 15.0));
                for (int y = 1; y <= h; y++)
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            (y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
            }
        var level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(75, 8, 75));
        var founded = SettlementService.found(level, center, "greek", 1, 9090L, 4).orElseThrow();
        SettlementState state = founded.state();
        int[] stage = {0};
        int[] builtBefore = {0}, garrisonBefore = {0};
        java.util.Map<Integer, Integer> levelsBefore = new java.util.HashMap<>();
        java.util.List<io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder.Expansion> expansions = new java.util.ArrayList<>();
        helper.succeedWhen(() -> {
            if (stage[0] == 0) {
                helper.assertTrue(founded.built().ticket().isDone(), "founding");
                builtBefore[0] = (int) state.plots().stream().filter(p -> p.builtLevel() > 0).count();
                for (int i = 0; i < state.plots().size(); i++)
                    if (state.plots().get(i).builtLevel() > 0) levelsBefore.put(i, state.plots().get(i).builtLevel());
                helper.assertTrue(state.plots().stream().filter(p -> p.builtLevel() > 0)
                        .allMatch(p -> p.floor() != io.github.iixtapout.rebuildrome.settlement.sim.SettlementState.PlotState.UNKNOWN_FLOOR),
                        "floors not recorded after founding");
                var g = io.github.iixtapout.rebuildrome.military.Garrison.count(level, state.center(), state.id());
                garrisonBefore[0] = g[0] + g[1];
                io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.growNow(level, state).ifPresent(expansions::add);
                stage[0] = 1;
            }
            if (stage[0] == 1) {
                helper.assertTrue(expansions.stream().allMatch(e -> e.ticket().isDone()), "first growth building");
                io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.growNow(level, state).ifPresent(expansions::add);
                stage[0] = 2;
            }
            helper.assertTrue(expansions.stream().allMatch(e -> e.ticket().isDone()), "second growth building");
            helper.assertTrue(state.tier() == 3 && state.builtTier() == 3, "tier " + state.tier() + " built " + state.builtTier());
            int builtAfter = (int) state.plots().stream().filter(p -> p.builtLevel() > 0).count();
            var g = io.github.iixtapout.rebuildrome.military.Garrison.count(level, state.center(), state.id());
            int floating = 0, newBuildings = 0;
            for (var e : expansions)
                for (var placed : e.placed()) {
                    if (!placed.plot().spec().role().equals("decor")) newBuildings++;
                    var bp = placed.blueprint();
                    var res = placed.placement().result();
                    for (int z = 0; z < bp.sizeZ(); z++)
                        for (int x = 0; x < bp.sizeX(); x++) {
                            var k = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.classify(bp.blockId(x, bp.groundLevel(), z));
                            if (k != io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.Kind.KEEP
                                    && k != io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.Kind.SOLID) continue;
                            int[] r = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.rotate(x, z, bp, placed.rotation());
                            if (level.getBlockState(res.origin().offset(r[0], bp.groundLevel(), r[1])).isAir()) floating++;
                        }
                }
            int upgradedPlots = 0;
            for (var e2 : levelsBefore.entrySet()) if (state.plots().get(e2.getKey()).builtLevel() > e2.getValue()) upgradedPlots++;
            RebuildRome.LOGGER.info("[GameTest] growth: plots built {} -> {} ({} buildings placed incl. upgrades, {} upgraded), garrison {} -> {} foot + {} riders, floating {}",
                    builtBefore[0], builtAfter, newBuildings, upgradedPlots, garrisonBefore[0], g[0], g[1], floating);
            helper.assertTrue(upgradedPlots >= 2, "existing buildings were not upgraded: " + upgradedPlots);
            helper.assertTrue(newBuildings >= 3, "too few new buildings (not decoration): " + newBuildings);
            helper.assertTrue(floating == 0, floating + " floating columns in new buildings");
            helper.assertTrue(g[0] == io.github.iixtapout.rebuildrome.military.Garrison.footSoldiers(3), "foot soldiers " + g[0]);
            helper.assertTrue(g[1] >= 1, "no riders at tier 3");
        });
    }

    /** The world is left twice while a village is being built: what stands stays, the rest is built, nothing twice. */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void founding_goes_on_after_a_restart(GameTestHelper helper) { brokenOff(helper, "greek", 5151L, false); }

    /** The same in a world from before unfinished work was written down: the houses have to be recognised. */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void old_unfinished_villages_are_finished(GameTestHelper helper) { brokenOff(helper, "gallic", 777L, true); }

    private static void brokenOff(GameTestHelper helper, String culture, long seed, boolean old) {
        var level = helper.getLevel();
        for (int z = 0; z < 150; z++)
            for (int x = 0; x < 150; x++) {
                int h = (int) Math.round(8 + 2 * Math.sin(x / 19.0) + 1.5 * Math.cos(z / 15.0));
                for (int y = 1; y <= h; y++)
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y == h ? Blocks.GRASS_BLOCK : y >= h - 3 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
            }
        BlockPos center = helper.absolutePos(new BlockPos(75, 8, 75));
        var founded = SettlementService.found(level, center, culture, 1, seed, 4).orElseThrow();
        SettlementState[] state = {founded.state()};
        SettlementBuilder.Built[] built = {founded.built()};
        java.util.Map<Integer, SettlementBuilder.Placed> all = new java.util.HashMap<>();
        java.util.Map<Integer, Integer> floors = new java.util.HashMap<>();
        int[] stage = {0};
        int houses = founded.state().works().open.size();
        helper.succeedWhen(() -> {
            var w = state[0].works();
            if (stage[0] < 2) {
                helper.assertTrue(w != null, "built before it could be broken off, stage " + stage[0]);
                boolean begun = w.open.values().stream().anyMatch(f -> f != SettlementState.PlotState.UNKNOWN_FLOOR);
                helper.assertTrue(stage[0] == 0 ? w.open.size() <= houses - 2 && begun : w.step >= 2 || old && w.open.isEmpty(), "building");
                built[0].ticket().drop();
                synchronized (built[0].placed()) { built[0].placed().forEach(p -> { if (!w.open.containsKey(p.plot().index())) all.put(p.plot().index(), p); }); }
                all.forEach((i, p) -> floors.put(i, state[0].plots().get(i).floor()));
                if (old) for (int i = 0; i < state[0].plots().size(); i++) {
                    var p = state[0].plots().get(i);
                    state[0].plots().set(i, new SettlementState.PlotState(p.footprint(), p.blueprintId(), p.rotation(), p.builtLevel(), p.landmark(), p.ring()));
                }
                var tag = state[0].save();
                if (old) { tag.remove("works"); tag.putInt("v", 1); }
                state[0] = SettlementState.load(tag);
                helper.assertTrue(state[0].works() != null && state[0].works().founding && !state[0].works().running, "not remembered: " + state[0].works());
                SettlementManager.get(level).add(state[0]);
                RebuildRome.LOGGER.info("[GameTest] {} broken off: {} of {} houses open, step {}, unsure {}", culture, state[0].works().open.size(), houses, w.step, state[0].works().unsure);
                built[0] = SettlementService.resume(level, state[0]).orElseThrow();
                stage[0]++;
            }
            helper.assertTrue(stage[0] == 2 && built[0].ticket().isDone(), "going on");
            synchronized (built[0].placed()) { built[0].placed().forEach(p -> all.put(p.plot().index(), p)); }
            helper.assertTrue(state[0].works() == null, "still unfinished");
            helper.assertTrue(all.size() == houses, all.size() + " of " + houses + " houses");
            double worst = 1;
            for (var e : all.entrySet()) {
                worst = Math.min(worst, e.getValue().placement().likeness(level, 0));
                int floor = state[0].plots().get(e.getKey()).floor(), is = e.getValue().placement().origin().getY() + e.getValue().blueprint().groundLevel();
                helper.assertTrue(floor == is, "house " + e.getKey() + " is written down at " + floor + " and stands at " + is);
                if (floors.containsKey(e.getKey())) helper.assertTrue(floors.get(e.getKey()) == floor, "house " + e.getKey() + " was built twice: " + floors.get(e.getKey()) + " and " + floor);
            }
            var g = io.github.iixtapout.rebuildrome.military.Garrison.count(level, state[0].center(), state[0].id());
            RebuildRome.LOGGER.info("[GameTest] {} finished after two restarts: {} houses, worst {}, garrison {}", culture, all.size(), String.format("%.2f", worst), g[0] + g[1]);
            helper.assertTrue(worst > 0.9, "a house is not whole: " + worst);
            helper.assertTrue(g[0] >= 4, "nobody guards it");
            gone(level, state[0]);
        });
    }

    /** New houses of a growing town, too: before, they were never built when the world was left in the middle of it. */
    @GameTest(template = "village", timeoutTicks = 12000)
    public static void growth_goes_on_after_a_restart(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int z = 0; z < 150; z++)
            for (int x = 0; x < 150; x++)
                for (int y = 1; y <= 8; y++)
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y == 8 ? Blocks.GRASS_BLOCK : y >= 5 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2);
        var founded = SettlementService.found(level, helper.absolutePos(new BlockPos(75, 8, 75)), "greek", 1, 616L, 4).orElseThrow();
        SettlementState[] state = {founded.state()};
        SettlementBuilder.Expansion[] ex = new SettlementBuilder.Expansion[1];
        java.util.Map<Integer, SettlementBuilder.Placed> all = new java.util.HashMap<>();
        int[] stage = {0}, news = {0};
        helper.succeedWhen(() -> {
            if (stage[0] == 0) {
                helper.assertTrue(founded.built().ticket().isDone(), "founding");
                ex[0] = io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.growNow(level, state[0]).orElseThrow();
                news[0] = state[0].works().open.size();
                stage[0] = 1;
            }
            if (stage[0] == 1) {
                var w = state[0].works();
                helper.assertTrue(w != null, "grew before it could be broken off");
                helper.assertTrue(w.open.size() < news[0] && !w.open.isEmpty() && w.open.firstEntry().getValue() != SettlementState.PlotState.UNKNOWN_FLOOR, "growing");
                ex[0].ticket().drop();
                synchronized (ex[0].placed()) { ex[0].placed().forEach(p -> { if (!w.open.containsKey(p.plot().index())) all.put(p.plot().index(), p); }); }
                state[0] = SettlementState.load(state[0].save());
                SettlementManager.get(level).add(state[0]);
                ex[0] = io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.goOn(level, state[0]).orElseThrow();
                stage[0] = 2;
            }
            helper.assertTrue(ex[0].ticket().isDone() && state[0].works() == null, "going on");
            synchronized (ex[0].placed()) { ex[0].placed().forEach(p -> all.put(p.plot().index(), p)); }
            double worst = 1;
            for (var e : all.entrySet()) {
                worst = Math.min(worst, e.getValue().placement().likeness(level, 0));
                helper.assertTrue(state[0].plots().get(e.getKey()).floor() == e.getValue().placement().origin().getY() + e.getValue().blueprint().groundLevel(), "floor of house " + e.getKey());
            }
            RebuildRome.LOGGER.info("[GameTest] growth after a restart: {} new houses, {} worked on, worst {}", news[0], all.size(), String.format("%.2f", worst));
            helper.assertTrue(all.size() >= news[0] && worst > 0.9, all.size() + " of " + news[0] + " houses, worst " + worst);
            gone(level, state[0]);
        });
    }

    /** Others want to build beside it. */
    private static void gone(ServerLevel level, SettlementState s) {
        io.github.iixtapout.rebuildrome.military.Garrison.men(level, s.center(), s.id()).forEach(net.minecraft.world.entity.Entity::discard);
        SettlementManager.get(level).remove(s.id());
    }
}
