package io.github.iixtapout.rebuildrome.settlement;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.GuardPlan;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.GridPlanner;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.plan.SettlementPlan;
import io.github.iixtapout.rebuildrome.settlement.sim.MusterRules;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementGrowth;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;

/**
 * Lets AI settlements grow: prosperity accumulates over in-game time even while nobody is near (numbers only);
 * the new buildings are built once a player is close and the area is loaded. The garrison is reinforced afterwards.
 */
public final class SettlementGrowthService {
    private static final int INTERVAL = 600;          // ticks
    private static final int AREA_RADIUS = 76;        // plan radius + terrain margin
    private static final int BUILD_DISTANCE = 220;    // player distance that triggers construction

    private SettlementGrowthService() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) update(level);
    }

    public static void update(ServerLevel level) {
        SettlementManager manager = SettlementManager.get(level);
        long now = level.getGameTime();
        for (SettlementState s : manager.all()) {
            if (s.lastGrowthTick() < 0) {
                s.setLastGrowthTick(now);
                manager.setDirty();
                continue;
            }
            double days = (now - s.lastGrowthTick()) / 24000.0;
            var r = SettlementGrowth.advance(s.tier(), s.prosperity(), days, RRConfig.SETTLEMENT_GROWTH_SPEED.get());
            s.setProsperity(r.prosperity());
            s.setLastGrowthTick(now);
            if (r.tier() > s.tier()) {
                s.setTier(r.tier());
                announce(level, s);
            }
            manager.setDirty();
            if (!playerNear(level, s.center()) || !areaLoaded(level, s.center())) continue;
            if (s.works() != null && s.works().founding) continue;                                 // first things first
            if ((s.builtTier() < s.tier() || s.works() != null && !s.works().running) && !s.capital()) startExpansion(level, s);
            else muster(level, s, now);
        }
    }

    /** Debug/command: lets the settlement grow one tier right now and starts construction immediately. */
    public static Optional<SettlementBuilder.Expansion> growNow(ServerLevel level, SettlementState s) {
        if (s.tier() >= SettlementGrowth.MAX_TIER || s.capital() || s.works() != null && s.works().founding) return Optional.empty();
        s.setTier(s.tier() + 1);
        s.setProsperity(0);
        SettlementManager.get(level).setDirty();
        announce(level, s);
        return startExpansion(level, s);
    }

    /** Goes on with new houses that were broken off when the world was left. */
    public static Optional<SettlementBuilder.Expansion> goOn(ServerLevel level, SettlementState s) { return startExpansion(level, s); }

    private static boolean busy(SettlementState s) { return s.works() != null && s.works().running; }

    private static Optional<SettlementBuilder.Expansion> startExpansion(ServerLevel level, SettlementState s) {
        if (busy(s)) return Optional.empty();           // a later update picks up the newer tier
        int forTier = s.tier();
        var expansion = SettlementBuilder.expand(level, s, lvl -> finish(lvl, s, forTier));
        if (expansion.isEmpty()) finish(level, s, forTier); // nothing new to build at this tier: still reinforce
        SettlementManager.get(level).setDirty();
        return expansion;
    }

    private static void finish(ServerLevel level, SettlementState s, int forTier) {
        s.setWorks(null);
        s.setBuiltTier(Math.max(s.builtTier(), forTier));
        SettlementManager.get(level).setDirty();
        reinforce(level, s);
    }

    /**
     * Daily roll call: fallen soldiers are replaced by and by ({@link MusterRules}). Not while the town is fought over –
     * a besieger who stays cuts it off from new men.
     */
    public static int muster(ServerLevel level, SettlementState s, long now) {
        if (busy(s) || s.roads() == null || s.factionId() == null) return 0;
        if (s.lastMuster() < 0) { s.setLastMuster(now); return 0; }
        double days = (now - s.lastMuster()) / 24000.0;
        if (days < 1 || !entitiesLoaded(level, s.center()) || foughtOver(level, s)) return 0;
        s.setLastMuster(now);
        int[] have = Garrison.count(level, s.center(), s.id());
        int[] full = Garrison.strength(level, s);
        int men = MusterRules.recruits(full[0] + full[1], have[0] + have[1], days);
        if (s.capital()) men = Math.min(men, (int) Math.ceil(io.github.iixtapout.rebuildrome.capital.CapitalRules.RECRUITS * days));
        return men == 0 ? 0 : reinforce(level, s, men);
    }

    /** Enemies in the town: an army of another realm, or a player who is at war with it. */
    private static boolean foughtOver(ServerLevel level, SettlementState s) {
        if (io.github.iixtapout.rebuildrome.military.campaign.CampaignService.storming(level, s.id())) return true;
        var ds = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(level);
        return level.players().stream().anyMatch(p -> !p.isSpectator() && p.blockPosition().distSqr(s.center()) < 130.0 * 130.0
                && ds.playerFaction(p.getUUID()) != null && !ds.playerFaction(p.getUUID()).equals(s.factionId())
                && ds.relation(ds.playerFaction(p.getUUID()), s.factionId()).war());
    }

    /** Entities arrive later than their chunks; counting too early would take the whole garrison for dead. */
    public static boolean entitiesLoaded(ServerLevel level, BlockPos c) {
        for (int x = (c.getX() - 104) >> 4; x <= (c.getX() + 104) >> 4; x++)
            for (int z = (c.getZ() - 104) >> 4; z <= (c.getZ() + 104) >> 4; z++)
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(x, z))) return false;
        return true;
    }

    /** Fills up the garrison to the strength of the current tier (also replaces fallen soldiers). */
    public static int reinforce(ServerLevel level, SettlementState s) {
        return reinforce(level, s, Integer.MAX_VALUE);
    }

    private static int reinforce(ServerLevel level, SettlementState s, int most) {
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.culture()));
        if (culture.isEmpty() || s.roads() == null || io.github.iixtapout.rebuildrome.rome.civil.CivilService.holds(level, s)) return 0;
        int[] have = Garrison.count(level, s.center(), s.id());
        var guards = s.capital() ? io.github.iixtapout.rebuildrome.capital.CapitalService.guards(level, s) : GuardPlan.of(planOf(s));
        if (guards == null) return 0;
        var added = Garrison.deploy(level, s.planOrigin(), guards, culture.get(), s.tier(), s.factionId(),
                s.id().getLeastSignificantBits() ^ s.tier(), s.id(), have[0], have[1], most, Garrison.strength(level, s));
        RebuildRome.LOGGER.info("Garrison of {} reinforced: {} new (had {} foot, {} riders)", s.name(), added.size(), have[0], have[1]);
        return added.size();
    }

    /** Masterplan skeleton (plaza + streets) of a stored settlement. */
    public static SettlementPlan planOf(SettlementState s) {
        GridPlanner.Params p = GridPlanner.Params.DEFAULT;
        int half = s.gridWidth() / 2, hp = p.plazaSize() / 2;
        Rect plaza = s.plaza() != null ? s.plaza() : new Rect(half - hp, half - hp, half + hp, half + hp);
        return new SettlementPlan(s.gridWidth(), s.gridDepth(), half, half, plaza, s.roadMask(), List.of());
    }

    private static boolean playerNear(ServerLevel level, BlockPos center) {
        return level.players().stream().anyMatch(p -> p.blockPosition().distSqr(center) < (double) BUILD_DISTANCE * BUILD_DISTANCE);
    }

    private static boolean areaLoaded(ServerLevel level, BlockPos c) {
        return Chunks.around(level, c, AREA_RADIUS);
    }

    private static void announce(ServerLevel level, SettlementState s) {
        RebuildRome.LOGGER.info("Settlement {} grew to tier {}", s.name(), s.tier());
        Component msg = Component.translatable("rebuildrome.settlement.grew", s.name(),
                Component.translatable("rebuildrome.culture." + s.culture()),
                Component.translatable("rebuildrome.settlement_tier." + s.tier())).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for (var p : level.players())
            if (p.blockPosition().distSqr(s.center()) < 600.0 * 600.0) p.sendSystemMessage(msg);
    }
}
