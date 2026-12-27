package io.github.iixtapout.rebuildrome.settlement;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner;
import io.github.iixtapout.rebuildrome.settlement.plan.SettlementPlan;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Founding a settlement = name + faction + masterplan + construction + garrison + persistence.
 * Used by world generation (SettlementSpawner) and the debug command.
 */
public final class SettlementService {
    private SettlementService() {}

    public record Founded(SettlementState state, SettlementBuilder.Built built) {}

    public static Optional<Founded> found(ServerLevel level, BlockPos center, String cultureId, int tier, long seed, int minBuildings) { return found(level, center, cultureId, tier, seed, minBuildings, null); }

    /** @param called its name, null = one of its people's that is still free */
    public static Optional<Founded> found(ServerLevel level, BlockPos center, String cultureId, int tier, long seed,
                                          int minBuildings, String called) {
        CultureDefinition culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, cultureId)).orElse(null);
        if (culture == null) {
            RebuildRome.LOGGER.error("Unknown culture {}", cultureId);
            return Optional.empty();
        }
        SettlementManager manager = SettlementManager.get(level);
        String name = called != null ? called : pickName(culture, manager, seed);
        SettlementState[] state = new SettlementState[1];

        Optional<SettlementBuilder.Built> built = SettlementBuilder.build(level, center, cultureId, tier, seed,
                GridPlanner.Params.DEFAULT, minBuildings, (lvl, b) -> onComplete(lvl, b, culture, state[0], seed));
        if (built.isEmpty()) return Optional.empty();

        String own = cultureId.equals("roman") ? io.github.iixtapout.rebuildrome.capital.CapitalService.romanFaction(level) : null;      // Roman villages belong to Rome
        String faction = own != null ? own : Integrations.factions().createAiFaction(name, cultureId).orElse(null);
        SettlementState s = new SettlementState(UUID.randomUUID(), cultureId, name, center, built.get().origin(), tier,
                faction, level.getGameTime());
        var plan = built.get().plan();
        s.setRoads(plan.width(), plan.depth(), plan.roads());
        s.setPlaza(plan.plaza());
        s.setLastGrowthTick(level.getGameTime());
        int[] ring = plan.ringTiers();
        for (SettlementPlan.Plot p : built.get().plan().plots()) {
            boolean exists = SettlementPlan.requiredTier(p, ring[p.index()]) <= tier;
            s.plots().add(new SettlementState.PlotState(p.footprint(), p.spec().id(), p.rotationQuarterTurns(),
                    exists ? Math.max(1, tier) : 0, p.landmark(), ring[p.index()]));
        }
        s.setWorks(built.get().works());
        state[0] = s;
        manager.add(s);
        int x0 = s.planOrigin().getX(), z0 = s.planOrigin().getZ(), x1 = x0 + s.gridWidth(), z1 = z0 + s.gridDepth();
        io.github.iixtapout.rebuildrome.road.RoadService.goRound(level, io.github.iixtapout.rebuildrome.road.RoadState.settlementNode(s.id()), (x, z) -> x > x0 - 8 && z > z0 - 8 && x < x1 + 8 && z < z1 + 8);
        RebuildRome.LOGGER.info("Founded {} settlement '{}' at {} (faction {})", cultureId, name, center, faction);
        return Optional.of(new Founded(s, built.get()));
    }

    /** Close enough to see it: like the search for new places. */
    private static final int NEAR = 380, AREA = 76;

    /** Once a second: settlements that were left half built are finished as soon as somebody comes near; what is being built stays loaded. */
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 7) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (SettlementState s : SettlementManager.get(level).all()) {
                if (s.works() == null || !s.works().running && (!s.works().founding || level.players().stream().noneMatch(p ->
                        Math.hypot(p.getX() - s.center().getX(), p.getZ() - s.center().getZ()) < NEAR))) continue;
                io.github.iixtapout.rebuildrome.city.CityService.keepLoaded(level, s.center().getX() - AREA, s.center().getZ() - AREA, 2 * AREA + 1, 2 * AREA + 1);
                if (!s.works().running && io.github.iixtapout.rebuildrome.core.Chunks.around(level, s.center(), AREA)) resume(level, s);
            }
        }
    }

    /** Goes on with a settlement whose founding was broken off. */
    public static Optional<SettlementBuilder.Built> resume(ServerLevel level, SettlementState s) {
        CultureDefinition culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.culture())).orElse(null);
        long seed = s.works().seed;
        var built = culture == null ? Optional.<SettlementBuilder.Built>empty() : SettlementBuilder.resume(level, s, (lvl, b) -> onComplete(lvl, b, culture, s, seed));
        if (built.isEmpty()) s.setWorks(null);
        else RebuildRome.LOGGER.info("Goes on building {}: {} houses to do", s.name(), s.works().open.size());
        SettlementManager.get(level).setDirty();
        return built;
    }

    private static void onComplete(ServerLevel level, SettlementBuilder.Built built, CultureDefinition culture,
                                   SettlementState state, long seed) {
        if (state == null) return;
        state.setWorks(null);
        SettlementManager.get(level).setDirty();
        if (java.util.Arrays.stream(Garrison.count(level, state.center(), state.id())).sum() > 0) return;      // manned already
        var guards = io.github.iixtapout.rebuildrome.military.GuardPlan.of(built.plan());
        var soldiers = Garrison.deploy(level, built.origin(), guards, culture, state.tier(), state.factionId(), seed, state.id(), 0, 0);
        RebuildRome.LOGGER.info("Garrison of {}: {} soldiers, {} gates guarded", state.name(), soldiers.size(), guards.gates().size());
        // merchant at a corner stall of the agora
        var plaza = built.plan().plaza();
        var stall = io.github.iixtapout.rebuildrome.military.Duty.surface(level, built.origin().getX() + plaza.minX() + 3,
                built.origin().getZ() + plaza.maxZ() - 3);
        io.github.iixtapout.rebuildrome.trade.SettlementMarket.spawnTrader(level, state, stall);
        level.players().forEach(p -> {
            if (p.blockPosition().distSqr(state.center()) < 480 * 480) {
                p.displayClientMessage(Component.translatable("rebuildrome.settlement.founded",
                        Component.translatable(culture.displayName()), state.name()), false);
            }
        });
    }

    private static String pickName(CultureDefinition culture, SettlementManager manager, long seed) {
        List<String> names = culture.settlementNames();
        if (names.isEmpty()) return "Settlement " + Long.toHexString(seed & 0xFFFF);
        Random rnd = new Random(seed);
        for (int i = 0; i < names.size() * 2; i++) {
            String n = names.get(rnd.nextInt(names.size()));
            if (!manager.nameInUse(n)) return n;
        }
        return names.get(rnd.nextInt(names.size())) + " " + (manager.all().size() + 1);
    }
}
