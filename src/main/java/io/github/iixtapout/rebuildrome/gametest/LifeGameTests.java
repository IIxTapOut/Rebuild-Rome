package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.life.CityPlace;
import io.github.iixtapout.rebuildrome.life.Crowd;
import io.github.iixtapout.rebuildrome.life.LifeRules;
import io.github.iixtapout.rebuildrome.life.Spot;
import io.github.iixtapout.rebuildrome.life.Townsman;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The people in the streets: they come out, find their way, stay on the ground, do what they came for, go home at night and run from danger. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LifeGameTests {
    private LifeGameTests() {}

    @GameTest(template = "empty_small", timeoutTicks = 24000, batch = "city_life")
    public static void people_live_in_the_city(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = CityGameTests.middle(helper, 24000);
        CityState.City[] city = new CityState.City[1];
        Crowd[] crowd = new Crowd[1];
        boolean[] failed = new boolean[1];
        int[] clock = {0}, most = {0}, worst = {0}, air = {0};
        Set<Integer> seen = new HashSet<>();
        Map<Spot.Kind, Integer> used = new EnumMap<>(Spot.Kind.class);
        Set<LifeRules.Role> roles = EnumSet.noneOf(LifeRules.Role.class);
        double[] cost = new double[1];
        long was = level.getDayTime();
        var colonies = io.github.iixtapout.rebuildrome.integration.Integrations.colonies();
        var owner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("rr_life".getBytes()), "Otiosus"));
        int[] colony = {-1};
        java.util.List<net.minecraft.world.entity.Entity> settlers = new java.util.ArrayList<>();
        Map<String, Integer> idle = new java.util.TreeMap<>();
        java.util.List<net.minecraft.world.entity.Mob> legion = new java.util.ArrayList<>();
        int[] guard = new int[4];
        boolean[] steward = {false};
        CityGameTests.land(helper, mid, (x, z) -> 12 + 4 * Math.sin(x / 26.0) + 3 * Math.cos(z / 22.0), -99, 0, () -> {
            colony[0] = colonies.createColonyForTest(level, mid.above(16), owner, "Roma Otiosa");
            CityService.propose(level, mid.above(14), CityGameTests.RADIUS, 0, -1, (d, c) -> {
                city[0] = c;
                failed[0] = c == null;
                if (c != null) CityService.carryOut(level, c, 5, false);
            });
        });
        helper.onEachTick(() -> {
            CityState.City c = city[0];
            if (c == null || c.working || PlacementQueue.pending() > 0 || clock[0] < 0) return;
            int t = clock[0]++;
            if (t == 0) { CityService.fill(level, c, 5, 2); return; }
            if (crowd[0] == null) {
                crowd[0] = new Crowd(level, new CityPlace(level, c, colony[0]));
                var p = new PlayerBalanceTests.Duelist(level);
                p.moveTo(c.x0 + c.plan.cx, c.plan.level[c.plan.cz * c.plan.w + c.plan.cx] + 1, c.z0 + c.plan.cz);
                Crowd.observer = p;
                level.setDayTime(2500);
                clock[0] = 10;
                BlockPos square = new BlockPos(c.x0 + c.plan.cx, c.plan.level[c.plan.cz * c.plan.w + c.plan.cx] + 1, c.z0 + c.plan.cz);
                settlers.addAll(colonies.settleForTest(level, colony[0], 14));
                settlers.forEach(e -> e.moveTo(square.getX() + 0.5, square.getY(), square.getZ() + 0.5));
                return;
            }
            Crowd k = crowd[0];
            k.tick();
            if (!k.ready()) { if (t < 3000) clock[0] = Math.max(11, t); return; }
            if (t < 5000) { clock[0] = 5000; k.resetCost(); level.setDayTime(2500); return; }
            int at = t - 5000;
            for (Townsman m : k.people()) {
                if (m.isRemoved() || m.isInside()) continue;
                seen.add(m.getId());
                roles.add(m.role());
                if (m.at() != null && at % 20 == 0) used.merge(m.at(), 1, Integer::sum);
                int x = Mth.floor(m.getX()) - c.x0, z = Mth.floor(m.getZ()) - c.z0;
                if (at % 5 == 0 && k.map().open(x, z) && m.at() != Spot.Kind.SIT && !onGround(k, m, x, z) && air[0]++ % 20 == 0)
                    RebuildRome.LOGGER.info("[Life] off the ground: {}", m.describe());
            }
            most[0] = Math.max(most[0], k.people().size());
            if (at < 2400 && at % 20 == 0) for (var e : settlers) {
                Spot.Kind near = null;
                for (Spot.Kind q : Spot.Kind.values()) for (Spot o : k.spots(q)) if (o.visited() && Math.hypot(o.x - e.getX(), o.z - e.getZ()) < 1.2) near = q;
                idle.merge(!e.isAlive() ? "dead" : e.getVehicle() != null ? "sitting" : near != null ? "at " + near : e.getDeltaMovement().horizontalDistance() > 0.02 ? "walking" : "standing", 1, Integer::sum);
            }
            if (at == 100) watch(level, c, colony[0], owner, legion, k);
            if (at == 100) {                                                 // a steward who works for the city is about near the town hall
                CityPlace.master = owner;
                io.github.iixtapout.rebuildrome.rome.experts.ExpertService.employer(owner).staff.add(new io.github.iixtapout.rebuildrome.rome.experts.ExpertState.Expert(9100, io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft.STEWARD,
                        io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Trait.PLAIN, "Tiro", 1, 3));
            }
            if (at == 1500) {
                Townsman tiro = k.regular("expert:9100");
                RebuildRome.LOGGER.info("[Life] the steward: {}", tiro == null ? "nowhere" : tiro.describe());
                steward[0] = tiro != null && !tiro.isRemoved();
                CityPlace.master = null;
                io.github.iixtapout.rebuildrome.rome.experts.ExpertState.get(level).employers().remove(owner.getUUID());
            }
            if (at == 2390) {
                int off = 0;
                for (var m : k.patrols.marching()) { int q = k.column(m.getX(), m.getZ()); if (q < 0 || !k.map().open(q % k.map().w, q / k.map().w)) off++; }
                RebuildRome.LOGGER.info("[Life] patrols of the player: {}, {} off the streets", k.patrols.report(), off);
                guard[0] = k.patrols.count();
                guard[1] = (int) k.patrols.walked();
                guard[2] = off;
                owner.moveTo(legion.getFirst().position());
                io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders.order(owner, "follow");
                guard[3] = (int) legion.stream().filter(m -> m.isNoAi() || io.github.iixtapout.rebuildrome.military.patrol.Patrols.on(m) || !io.github.iixtapout.rebuildrome.military.Duty.kind(m).isEmpty()).filter(m -> m.distanceTo(owner) < 70).count();
                legion.forEach(m -> { if (m.getVehicle() != null) m.getVehicle().discard(); m.discard(); });
            }
            if (at == 1200) k.people().forEach(m -> RebuildRome.LOGGER.info("[Life] {}", m.describe()));
            if (at == 1) RebuildRome.LOGGER.info("[Life] spots {}", java.util.Arrays.stream(Spot.Kind.values()).map(q -> q + "=" + k.spots(q).size()).toList());
            if (at == 2400) {
                cost[0] = k.cost();
                RebuildRome.LOGGER.info("[Life] {} doors, {} people at most, {} seen in two minutes, roles {}, places used {}, {} µs per tick, off the ground {}", k.doors().size(), most[0], seen.size(), roles,
                        used, String.format(java.util.Locale.ROOT, "%.0f", cost[0]), air[0]);
                RebuildRome.LOGGER.info("[Life] the {} colonists: {}", settlers.size(), idle);
                level.setDayTime(18000);
            }
            if (at == 2400 + 2600) {
                worst[0] = k.people().size();
                RebuildRome.LOGGER.info("[Life] at night {} people: {}", worst[0], k.people().stream().map(m -> m.role() + " " + m.wardrobe()).toList());
                level.setDayTime(11000);
            }
            if (at == 2400 + 2600 + 900) {
                int before = k.people().size();
                k.people().stream().filter(m -> !m.isInside()).findFirst().ifPresent(m -> m.hurt(level.damageSources().playerAttack(Crowd.observer), 1));
                RebuildRome.LOGGER.info("[Life] danger, {} people in the streets", before);
            }
            if (at == 2400 + 2600 + 900 + 380) {
                long out = k.people().stream().filter(m -> !m.isRemoved() && !m.isInside() && m.distanceToSqr(Crowd.observer) < 400).count();
                RebuildRome.LOGGER.info("[Life] a little later {} of {} still near", out, k.people().size());
                clock[0] = -1;
            }
        });
        helper.succeedWhen(() -> {
            if (failed[0]) throw new IllegalStateException("no plan");
            helper.assertTrue(clock[0] == -1, "still watching, " + clock[0]);
            Crowd.observer = null;
            level.setDayTime(was);
            crowd[0].people().forEach(net.minecraft.world.entity.Entity::discard);
            CityState.get(level).remove(city[0]);
            colonies.deleteColonyForTest(level, colony[0]);
            CityGameTests.force(level, mid, 0, false);
            require(crowd[0].doors().size() >= 15, "only " + crowd[0].doors().size() + " doors found");
            require(most[0] >= 15, "only " + most[0] + " people out in the morning");
            require(seen.size() > most[0], "nobody new came out");
            for (Spot.Kind s : new Spot.Kind[]{Spot.Kind.SIT, Spot.Kind.WATER, Spot.Kind.BUY, Spot.Kind.SELL}) require(used.getOrDefault(s, 0) > 0, "nobody at " + s);
            require(settlers.size() >= 10, "only " + settlers.size() + " colonists");
            require(idle.getOrDefault("sitting", 0) > 0 && idle.getOrDefault("at TALK", 0) > 0, "the colonists do not use the squares: " + idle);
            require(air[0] < 60, air[0] + " times somebody walked in the air or in the ground");
            require(worst[0] <= Math.max(6, most[0] / 3), worst[0] + " people out at night");
            require(steward[0], "the steward is not at the town hall");
            require(guard[0] == 3 && guard[1] > 250, "the patrols: " + java.util.Arrays.toString(guard));
            require(guard[2] == 0, guard[2] + " soldiers off the streets");
            require(guard[3] == 0, guard[3] + " soldiers do not come when they are called");
            require(cost[0] < 1500, cost[0] + " µs per tick are too much");
        });
    }

    /** On a step he is between the heights of the columns about him, never above or below all of them. */
    private static boolean onGround(Crowd k, Townsman m, int x, int z) {
        double low = Double.MAX_VALUE, high = -Double.MAX_VALUE;
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if (k.map().open(x + dx, z + dz)) {
            low = Math.min(low, k.map().feet[(z + dz) * k.map().w + x + dx]);
            high = Math.max(high, k.map().feet[(z + dz) * k.map().w + x + dx]);
        }
        return m.getY() > low - 0.3 && m.getY() < high + 0.3;
    }

    private static void require(boolean ok, String message) { if (!ok) { RebuildRome.LOGGER.error("[Life] {}", message); throw new IllegalStateException(message); } }

    /** Eight men on foot and two riders of the player are sent on patrol. */
    private static void watch(ServerLevel level, CityState.City c, int colony, net.minecraft.server.level.ServerPlayer owner, java.util.List<net.minecraft.world.entity.Mob> legion, Crowd k) {
        var units = io.github.iixtapout.rebuildrome.integration.Integrations.units();
        BlockPos at = new BlockPos(c.x0 + c.plan.cx, c.plan.level[c.plan.cz * c.plan.w + c.plan.cx] + 1, c.z0 + c.plan.cz);
        owner.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        for (int i = 0; i < 10; i++) {
            String id = i < 8 ? "hastati" : "equites";
            var role = TacticsGameTests.culture("roman").unitRoles().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
            var m = io.github.iixtapout.rebuildrome.military.Garrison.spawnUnit(level, role, at.offset(i % 5 - 2, 0, 3 + i / 5), null);
            io.github.iixtapout.rebuildrome.military.Garrison.provide(level, m, role, new java.util.Random(i));
            if (!units.hire(m, owner)) throw new IllegalStateException("not hired");
            legion.add(m);
        }
        int was = c.colony;
        c.colony = colony;
        int n = io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders.order(owner, "patrol");
        c.colony = was;
        if (n != 10) throw new IllegalStateException("only " + n + " men obey");
    }
}
