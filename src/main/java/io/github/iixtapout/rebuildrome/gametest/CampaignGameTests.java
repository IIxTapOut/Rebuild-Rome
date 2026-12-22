package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignRules;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignService;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Armies on campaign: the marching column, the night camp that leaves no trace, and the decision at the target. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CampaignGameTests {

    private static CampaignState.Campaign war(ServerLevel level, SettlementState a, SettlementState b) {
        DiplomacyService.set(level, a.factionId(), b.factionId(), Relation.NEUTRAL.withFlags(true, false, false));
        return CampaignService.launch(level, a, b).orElseThrow();
    }

    /** Chunks along the way stay loaded and ticking, as if a player walked beside the army. */
    private static void force(ServerLevel level, BlockPos from, int length, boolean on) {
        for (int x = -3; x <= length / 16 + 1; x++) for (int z = -4; z <= 4; z++)
            level.setChunkForced((from.getX() >> 4) + x, (from.getZ() >> 4) + z, on);
    }

    /** The battlefield round a town: outside of loaded chunks a man would stand frozen and never fall. */
    private static void field(ServerLevel level, BlockPos center, boolean on) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
            level.setChunkForced((center.getX() >> 4) + x, (center.getZ() >> 4) + z, on);
    }

    private static double worstPlace(ServerLevel level, CampaignState.Campaign c) {
        double worst = 0;
        int i = 0;
        for (UUID u : c.soldiers) {
            double[] p = CampaignRules.place(i++, c.riders, c.foot), w = c.at(c.done - p[0]);
            if (level.getEntity(u) instanceof Mob m) worst = Math.max(worst, Math.hypot(m.getX() - w[0], m.getZ() - w[1]) - CampaignRules.FILE);
        }
        return worst;
    }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "campaign_march")
    public static void army_marches_camps_and_leaves_no_trace(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long time = level.getDayTime();
        level.setDayTime(2000);
        BlockPos start = h.absolutePos(new BlockPos(20, 0, 20));
        force(level, start, 330, true);
        SettlementState a = DiplomacyGameTests.settlement(level, "gallic", "Gergovia" + System.nanoTime() % 1000, start, 4), b = DiplomacyGameTests.settlement(level, "greek", "Tarent" + System.nanoTime() % 1000, start.offset(330, 0, 0), 2);
        var c = war(level, a, b);
        c.pinned = true;
        double[] was = new double[1];
        Map<BlockPos, BlockState> ground = new HashMap<>();
        h.startSequence().thenIdle(60).thenExecute(() -> {
            CampaignService.materialize(level, c, a);
            h.assertTrue(c.soldiers.size() == CampaignRules.men(4), "army of " + c.soldiers.size());
            was[0] = c.done;
        }).thenIdle(500).thenExecute(() -> {
            double worst = worstPlace(level, c);
            RebuildRome.LOGGER.info("[GameTest] army marched {} blocks in 25 s, {} men, worst {} from his place", (int) (c.done - was[0]), c.soldiers.size(), String.format("%.1f", worst));
            h.assertTrue(c.done - was[0] > 35, "marched only " + (c.done - was[0]));
            h.assertTrue(worst < 7, "the column falls apart: " + worst);
            for (BlockPos p : BlockPos.betweenClosed(start.offset(20, -2, -50), start.offset(230, 9, 50))) ground.put(p.immutable(), level.getBlockState(p));
            level.setDayTime(13000);
        }).thenIdle(260).thenExecute(() -> {
            h.assertTrue(c.phase == CampaignState.Phase.CAMP && c.camp != null, "no camp: " + c.phase);
            long near = c.soldiers.stream().filter(u -> level.getEntity(u) instanceof Mob m && Math.hypot(m.getX() - c.camp.center.getX(), m.getZ() - c.camp.center.getZ()) < 13).count();
            RebuildRome.LOGGER.info("[GameTest] camp of {} blocks, {} of {} men in it", c.camp.blocks(), near, c.soldiers.size());
            h.assertTrue(c.camp.blocks() > 150, "poor camp: " + c.camp.blocks());
            h.assertTrue(near >= c.soldiers.size() * 0.8, "men not in the camp: " + near);
            was[0] = c.done;
            level.setDayTime(24000 + 500);
        }).thenIdle(300).thenExecute(() -> {
            long traces = ground.entrySet().stream().filter(e -> level.getBlockState(e.getKey()) != e.getValue()).count();
            ground.entrySet().stream().filter(e -> level.getBlockState(e.getKey()) != e.getValue()).limit(5)
                    .forEach(e -> RebuildRome.LOGGER.info("[GameTest] trace {}: {} instead of {}", e.getKey(), level.getBlockState(e.getKey()), e.getValue()));
            RebuildRome.LOGGER.info("[GameTest] camp struck, {} blocks differ, marched on {} blocks", traces, (int) (c.done - was[0]));
            h.assertTrue(traces == 0, traces + " blocks of the camp left");
            h.assertTrue(c.phase == CampaignState.Phase.MARCH && c.done - was[0] > 10, "does not march on: " + c.phase + " " + (c.done - was[0]));
            // peace: the army turns round
            DiplomacyService.set(level, a.factionId(), b.factionId(), Relation.NEUTRAL);
            was[0] = c.done;
        }).thenIdle(300).thenExecute(() -> {
            h.assertTrue(c.phase == CampaignState.Phase.RETURN && c.done < was[0] - 8, "does not turn home: " + c.phase + " " + (c.done - was[0]));
            c.pinned = false;
            CampaignService.step(level, CampaignState.get(level), c, level.getGameTime());
            h.assertTrue(!c.materialized && c.men == CampaignRules.men(4), "men lost on the way: " + c.men);
            CampaignState.get(level).remove(c);
            SettlementManager.get(level).all().removeAll(List.of(a, b));
            force(level, start, 330, false);
            level.setDayTime(time);
        }).thenSucceed();
    }

    /** Far from any player the numbers decide, and the army comes home. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "campaign_far")
    public static void unseen_campaign_ends_with_a_decision(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos far = h.absolutePos(BlockPos.ZERO).offset(9000, 0, 9000);
        SettlementState a = DiplomacyGameTests.settlement(level, "germanic", "Mattium" + System.nanoTime() % 1000, far, 5), b = DiplomacyGameTests.settlement(level, "gallic", "Bibracte" + System.nanoTime() % 1000, far.offset(400, 0, 0), 1);
        b.setProsperity(2);
        var c = war(level, a, b);
        CampaignState st = CampaignState.get(level);
        int before = DiplomacyState.get(level).chronicle().size();
        long now = level.getGameTime();
        long day = level.getDayTime();
        level.setDayTime(1000);
        int steps = 0;
        boolean fought = false;
        for (; steps < 2000 && st.campaigns().contains(c); steps++) {
            CampaignService.step(level, st, c, now += 20);
            fought |= c.phase == CampaignState.Phase.ASSAULT;
        }
        level.setDayTime(day);
        RebuildRome.LOGGER.info("[GameTest] unseen campaign: {} s, fought {}, {} men came home, chronicle +{}", steps, fought, c.men, DiplomacyState.get(level).chronicle().size() - before);
        h.assertTrue(fought && !st.campaigns().contains(c), "campaign did not end: " + c.phase + " at " + c.done);
        h.assertTrue(b.prosperity() == 0 || b.factionId().equals(a.factionId()), "five to one and no victory");
        h.assertTrue(DiplomacyState.get(level).chronicle().size() > before, "nothing in the chronicle");
        SettlementManager.get(level).all().removeAll(List.of(a, b));
        h.succeed();
    }

    /** Seen by the player the battle at the town is real. */
    @GameTest(template = "empty", timeoutTicks = 3000, batch = "campaign_battle")
    public static void army_fights_the_garrison_for_real(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long time = level.getDayTime();
        level.setDayTime(2000);
        BlockPos start = h.absolutePos(new BlockPos(20, 0, 20));
        field(level, start.offset(260, 0, 0), true);
        force(level, start, 260, true);
        SettlementState a = DiplomacyGameTests.settlement(level, "germanic", "Marobud" + System.nanoTime() % 1000, start, 5), b = DiplomacyGameTests.settlement(level, "gallic", "Noviodun" + System.nanoTime() % 1000, start.offset(260, 0, 0), 1);
        var c = war(level, a, b);
        c.pinned = true;
        c.done = c.length - CampaignRules.DEPLOY_SETTLEMENT - 4;
        h.startSequence().thenIdle(60).thenExecute(() -> {
            var culture = io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "gallic")).orElseThrow();
            for (int i = 0; i < 4; i++) {                              // the garrison of the little town
                var role = io.github.iixtapout.rebuildrome.military.Garrison.pick(culture.unitRoles().stream().filter(r -> !r.mounted() && r.minTier() <= 1).toList(), i);
                Mob m = io.github.iixtapout.rebuildrome.military.Garrison.spawnUnit(level, role, level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, b.center().offset(i * 2, 0, 0)), b.factionId());
                var t = new net.minecraft.nbt.CompoundTag();
                t.putString("s", b.id().toString());
                t.putString("role", role.role());
                m.getPersistentData().put(io.github.iixtapout.rebuildrome.military.Garrison.GARRISON_KEY, t);
                Integrations.units().setAggressive(m);
            }
            CampaignService.materialize(level, c, a);
        }).thenWaitUntil(() -> h.assertTrue(c.phase == CampaignState.Phase.RETURN, "battle not over: " + c.phase + ", " + c.men + " men; " + situation(level, c, b)))
                .thenExecute(() -> {
                    int[] g = io.github.iixtapout.rebuildrome.military.Garrison.count(level, b.center(), b.id());
                    RebuildRome.LOGGER.info("[GameTest] battle at the town: {} of {} attackers left, garrison {}, owner {}", c.men, c.full, g[0] + g[1], b.factionId());
                    h.assertTrue(c.men > 0 && (b.prosperity() == 0 || b.factionId().equals(a.factionId())), "attack failed");
                    c.pinned = false;
                    CampaignService.step(level, CampaignState.get(level), c, level.getGameTime());
                    CampaignState.get(level).remove(c);
                    level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(b.center()).inflate(90), m -> m.getTeam() != null).forEach(Mob::discard);
                    SettlementManager.get(level).all().removeAll(List.of(a, b));
                    field(level, start.offset(260, 0, 0), false);
                    force(level, start, 260, false);
                    level.setDayTime(time);
                }).thenSucceed();
    }

    /** Where a battle stands, for the message of a failed test. */
    private static String situation(ServerLevel level, CampaignState.Campaign c, SettlementState town) {
        var out = new StringBuilder(String.format(java.util.Locale.ROOT, "column %.0f of %.0f, halt %d, last fight %d ticks ago;", c.done, c.length, c.halt, level.getGameTime() - c.lastFight));
        for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(town.center()).inflate(120, 64, 120), m -> m.isAlive()
                && m.getPersistentData().contains(io.github.iixtapout.rebuildrome.military.Garrison.GARRISON_KEY))) {
            var near = c.soldiers.stream().map(level::getEntity).filter(java.util.Objects::nonNull).mapToDouble(e -> e.distanceTo(m)).min().orElse(-1);
            long aims = c.soldiers.stream().map(level::getEntity).filter(e -> e instanceof Mob x && x.getTarget() == m).count();
            out.append(String.format(java.util.Locale.ROOT, " defender %s hp %.0f at %d/%d/%d, nearest enemy %.1f, %d aim at him, he aims %s;", m.getType().toShortString(), m.getHealth(),
                    m.blockPosition().getX() - town.center().getX(), m.blockPosition().getY() - town.center().getY(), m.blockPosition().getZ() - town.center().getZ(), near, aims, m.getTarget() != null));
        }
        return out.toString();
    }
}
