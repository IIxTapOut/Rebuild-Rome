package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.tactics.Formation;
import io.github.iixtapout.rebuildrome.military.tactics.FormationLayout;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.military.tactics.FormationState;
import io.github.iixtapout.rebuildrome.military.tactics.Stance;
import io.github.iixtapout.rebuildrome.military.tactics.Tactic;
import io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Testudo, shield wall and phalanx with real soldiers: forming up, marching, protection, AI use, player orders. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TacticsGameTests {

    // each test has its own batch: soldiers see 32 blocks far, further than the gap between two test areas

    static CultureDefinition culture(String id) {
        return CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, id)).orElseThrow();
    }

    /** Drops a troop at the given spot (rows of six) and returns it. */
    static List<Mob> troop(GameTestHelper h, String culture, String faction, int x, int z, Object... unitsAndCounts) {
        List<Mob> out = new ArrayList<>();
        for (int i = 0; i < unitsAndCounts.length; i += 2) {
            String id = (String) unitsAndCounts[i];
            var role = culture(culture).unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
            for (int k = 0; k < (Integer) unitsAndCounts[i + 1]; k++) {
                int n = out.size();
                Mob m = Garrison.spawnUnit(h.getLevel(), role, h.absolutePos(new BlockPos(x + (n % 6) * 2, 1, z + (n / 6) * 2)), faction);
                h.assertTrue(m != null, "no " + id);
                Integrations.units().setAggressive(m);
                if (role.elephant()) Garrison.provide(h.getLevel(), m, role, new java.util.Random(n));
                out.add(m);
            }
        }
        return out;
    }

    /**
     * Runs {@code step} every tick until it returns true. For long measurements: {@code h.onEachTick} enters one task per tick
     * of the whole time limit and walks through all of them every tick.
     */
    static void loop(java.util.function.BooleanSupplier step) {
        var listener = new java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Post>() {
            @Override public void accept(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
                if (step.getAsBoolean()) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(this);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, listener);
    }

    static boolean rider(Mob m) {
        String t = io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.type(m);
        return "cavalry".equals(t) || "horse_archer".equals(t);
    }

    static void horse(GameTestHelper h, Mob m) {
        Garrison.mount(m, Garrison.spawnHorse(h.getLevel(), m.blockPosition(), new java.util.Random(), ""));
    }

    static void floor(GameTestHelper h) {
        for (int x = 0; x < 44; x++) for (int z = 0; z < 44; z++) {
            h.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
            for (int y = 1; y < 8; y++) if (!h.getBlockState(new BlockPos(x, y, z)).isAir()) h.setBlock(x, y, z, Blocks.AIR);
        }
    }

    private static void clear(List<Mob> a, List<Mob> b) {
        a.forEach(Mob::discard);
        b.forEach(Mob::discard);
    }

    private static Vec3 at(GameTestHelper h, double x, double z) {
        return h.absoluteVec(new Vec3(x, 1, z));
    }

    /** Strays: distance of the man furthest from his place. */
    private static double worst(Formation f, List<Mob> men) {
        double w = 0;
        for (Mob m : men) {
            var s = m.isAlive() ? f.place(m.getUUID()) : null;
            if (s == null) continue;
            double[] p = FormationLayout.world(s, f.x, f.z, f.yaw);
            w = Math.max(w, Math.hypot(m.getX() - p[0], m.getZ() - p[1]));
        }
        return w;
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "tactics_testudo")
    public static void testudo_closes_up_and_stops_arrows(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        String romans = Integrations.factions().createAiFaction("Legio Testudo", "roman").orElseThrow();
        List<Mob> men = troop(h, "roman", romans, 14, 10, "principes", 9);
        int goals = men.get(0).goalSelector.getAvailableGoals().size();
        Formation f = FormationService.form(level, java.util.UUID.randomUUID(), Tactic.TESTUDO, men, at(h, 22, 24), 0);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.cohesion() >= 0.99, "testudo not closed: " + f.cohesion() + " worst " + worst(f, men)))
                .thenIdle(20).thenExecute(() -> {
                    RebuildRome.LOGGER.info("[GameTest] testudo closed after {} ticks, worst man {} off", h.getTick(), worst(f, men));
                    h.assertTrue(worst(f, men) < 0.35, "ranks not dressed: " + worst(f, men));
                    long roof = men.stream().filter(m -> FormationService.stanceOf(m) == Stance.SHIELD_ROOF).count();
                    long front = men.stream().filter(m -> FormationService.stanceOf(m) == Stance.SHIELD_FRONT).count();
                    h.assertTrue(front == 3 && roof == 2, "stances: front " + front + " roof " + roof);
                    Mob archer = EntityType.SKELETON.create(level);
                    archer.moveTo(at(h, 22, 40));
                    double inside = hitRate(level, men, archer);
                    FormationService.dissolve(level, f);
                    double loose = hitRate(level, men, archer);
                    RebuildRome.LOGGER.info("[GameTest] arrows that hurt: testudo {} / loose {}", inside, loose);
                    h.assertTrue(loose > 0.95, "arrows should hit loose men: " + loose);
                    h.assertTrue(inside < 0.3, "testudo lets arrows through: " + inside);
                    h.assertTrue(men.get(0).goalSelector.getAvailableGoals().size() == goals, "soldier did not get his behaviour back");
                    h.assertTrue(FormationService.stanceOf(men.get(0)) == Stance.NONE, "shield still up");
                    clear(men, List.of());
                }).thenSucceed();
    }

    private static double hitRate(net.minecraft.server.level.ServerLevel level, List<Mob> men, Mob archer) {
        int hurt = 0, shots = 0;
        for (Mob m : men) for (int i = 0; i < 40; i++) {
            m.setHealth(m.getMaxHealth());
            m.invulnerableTime = 0;
            Arrow a = new Arrow(level, archer, new ItemStack(Items.ARROW), null);
            float before = m.getHealth();
            m.hurt(level.damageSources().arrow(a, archer), 6);
            shots++;
            if (m.getHealth() < before) hurt++;
        }
        return hurt / (double) shots;
    }

    @GameTest(template = "empty", timeoutTicks = 1600, batch = "tactics_march")
    public static void shieldwall_marches_over_a_hill_and_through_a_gate(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        // a bank two blocks high, then a wall with a gate three blocks wide
        for (int x = 0; x < 44; x++) for (int z = 14; z <= 19; z++) {
            h.setBlock(x, 1, z, Blocks.DIRT);
            if (z == 16 || z == 17) h.setBlock(x, 2, z, Blocks.DIRT);
        }
        for (int x = 0; x < 44; x++) for (int y = 1; y < 6; y++) if (x < 21 || x > 23 || y > 3) h.setBlock(x, y, 26, Blocks.STONE_BRICKS);
        String romans = Integrations.factions().createAiFaction("Legio Marsch", "roman").orElseThrow();
        List<Mob> men = troop(h, "roman", romans, 17, 3, "hastati", 10);
        Formation f = FormationService.form(level, java.util.UUID.randomUUID(), Tactic.SHIELDWALL, men, at(h, 22.5, 9), 0);
        Vec3 to = at(h, 22.5, 38);
        int[] narrowest = {99};
        h.onEachTick(() -> {
            if (!f.men.isEmpty() && Math.abs(f.z - at(h, 0, 26).z) < 1.5) {
                int files = (int) men.stream().map(m -> f.place(m.getUUID())).filter(s -> s != null && s.rank() == 0).count();
                narrowest[0] = Math.min(narrowest[0], files);
            }
        });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.cohesion() >= 0.9, "not formed " + f.cohesion()))
                .thenExecute(() -> f.march(to.x, to.y, to.z))
                .thenWaitUntil(() -> h.assertTrue(f.mode == Formation.Mode.HOLD && f.cohesion() >= 0.9, "still marching: z "
                        + (int) (f.z - h.absolutePos(BlockPos.ZERO).getZ()) + " cohesion " + f.cohesion() + " mode " + f.mode + " y " + f.y))
                .thenExecute(() -> {
                    RebuildRome.LOGGER.info("[GameTest] march done after {} ticks, {} files in the gate, worst {}", h.getTick(), narrowest[0], worst(f, men));
                    h.assertTrue(Math.hypot(f.x - to.x, f.z - to.z) < 1.5, "stopped short of the goal");
                    double gate = at(h, 0, 27).z;
                    h.assertTrue(men.stream().allMatch(m -> m.isAlive() && m.getZ() > gate), "men left behind the wall");
                    FormationService.dissolve(level, f);
                    clear(men, List.of());
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1400, batch = "tactics_phalanx")
    public static void ai_greeks_form_a_phalanx_that_keeps_its_ranks(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        FactionAccess fa = Integrations.factions();
        String greeks = fa.createAiFaction("Phalanx Test", "greek").orElseThrow(), gauls = fa.createAiFaction("Phalanx Gegner", "gallic").orElseThrow();
        fa.setRelation(greeks, gauls, FactionAccess.Relation.ENEMY);
        List<Mob> men = troop(h, "greek", greeks, 16, 8, "hoplite", 5, "phalangite", 7);
        List<Mob> foes = troop(h, "gallic", gauls, 16, 34, "warrior", 10);
        double[] strays = {0};
        Formation[] seen = {null};
        h.onEachTick(() -> {
            if (men.get(0).isRemoved()) return;
            Formation f = men.stream().filter(Mob::isAlive).map(FormationService::of).filter(java.util.Objects::nonNull).findFirst().orElse(null);
            if (f == null) return;
            seen[0] = f;
            if (f.cohesion() > 0.9 && f.inContact()) strays[0] = Math.max(strays[0], worst(f, men));
        });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(seen[0] != null && seen[0].tactic == Tactic.PHALANX, "no phalanx formed"))
                .thenWaitUntil(() -> h.assertTrue(foes.stream().filter(Mob::isAlive).count() <= 2 || men.stream().filter(Mob::isAlive).count() <= 4, "fight goes on"))
                .thenExecute(() -> {
                    long left = men.stream().filter(Mob::isAlive).count(), foesLeft = foes.stream().filter(Mob::isAlive).count();
                    RebuildRome.LOGGER.info("[GameTest] phalanx: {}/12 Greeks, {}/10 Gauls left after {} ticks, worst stray {}", left, foesLeft, h.getTick(), strays[0]);
                    h.assertTrue(foesLeft < 3, "phalanx lost against 10 warriors from the front");
                    h.assertTrue(strays[0] < 4, "man left the ranks: " + strays[0]);
                    clear(men, foes);
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "tactics_orders")
    public static void player_orders_and_casualties(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        player.moveTo(at(h, 22, 8).x, at(h, 22, 8).y, at(h, 22, 8).z, 0, 0);     // looks south
        List<Mob> men = troop(h, "roman", null, 14, 4, "principes", 8, "centurio", 1, "sagittarii", 3);
        for (Mob m : men) h.assertTrue(Integrations.units().hire(m, player), "not hired");
        h.assertTrue(TacticsOrders.soldiers(player).size() == 12, "soldiers heard: " + TacticsOrders.soldiers(player).size());
        h.assertTrue(TacticsOrders.order(player, "phalanx") == 0, "phalanx without spears");
        h.assertTrue(TacticsOrders.order(player, "testudo") == 9, "testudo refused");
        Formation f = FormationState.get(level).ownedBy(player.getUUID());
        h.assertTrue(f != null && f.support.size() == 3, "archers should support");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.cohesion() >= 0.99, "not closed " + f.cohesion()))
                .thenExecute(() -> {
                    Mob centurio = men.get(8);
                    h.assertTrue(f.place(centurio.getUUID()).rank() == 0, "centurion not in the front rank");
                    // the front man falls: somebody else must close the gap
                    Mob front = men.stream().filter(m -> f.men.contains(m.getUUID()) && f.place(m.getUUID()).rank() == 0 && m != centurio).findFirst().orElseThrow();
                    front.kill();
                }).thenIdle(60).thenExecute(() -> {
                    long rank0 = f.men.stream().filter(u -> f.place(u) != null && f.place(u).rank() == 0).count();
                    h.assertTrue(f.men.size() == 8 && rank0 == 3, "gap not closed: " + rank0 + " in front of " + f.men.size());
                    h.assertTrue(f.cohesion() > 0.8, "no order after a loss " + f.cohesion());
                    int n = TacticsOrders.order(player, "shieldwall");
                    h.assertTrue(n == 8, "shield wall with " + n);
                    TacticsOrders.order(player, "loose");
                    h.assertTrue(FormationState.get(level).ownedBy(player.getUUID()) == null, "formation not dissolved");
                    h.assertTrue(men.stream().allMatch(m -> FormationService.of(m) == null), "men still enlisted");
                    clear(men, List.of());
                }).thenSucceed();
    }
}
