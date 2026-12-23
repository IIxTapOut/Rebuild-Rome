package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.HouseService;
import io.github.iixtapout.rebuildrome.monument.HouseState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Raises what stands already, if the player wants it that way (switch in the city plan): one building after the other gets
 * its next level, the lowest first. The builders lead by one level, because nobody can build higher than his own hut, the
 * town hall follows, because the city's tier hangs on it. New buildings go first.
 */
public final class CityGrowth {
    /** A building that could not be ordered (research, a builder of too low a level) is tried again after a day. */
    private static final int AGAIN = 24000;
    private static final Map<BlockPos, Long> REFUSED = new HashMap<>();

    private CityGrowth() {}

    static void clear() { REFUSED.clear(); }

    private record Step(int rank, double far, BlockPos pos, HouseState.Entry house) {}

    /**
     * @param ordered places with an order of the builders
     * @param idle    there is no new building left for them at the moment
     * @return how many upgrades were ordered
     */
    public static int update(ServerLevel level, CityState.City c, ServerPlayer player, List<ColonyAccess.Building> huts, Set<BlockPos> ordered, int builders, boolean idle) {
        var houses = HouseState.get(level).of(c.colony);
        int busy = 0;
        for (var h : huts) if (h.level() > 0 && ordered.contains(h.pos())) busy++;
        for (var e : houses) if (e.level() > 0 && e.ordered() > 0) busy++;
        int free = GrowthRules.atOnce(builders, idle) - busy;
        if (free <= 0) return 0;

        Map<String, Integer> order = new HashMap<>();
        for (var b : CityCatalog.INSTANCE.buildings().join().values()) if (b.shape().hut() != null && !c.foreign()) order.merge(b.shape().hut(), b.entry().order(), Math::min);
        int tier = EmpireState.get(level).tierOrder(c.colony), top = GrowthRules.allowed(tier);
        BlockPos mid = new BlockPos(c.x0 + c.plan.cx, c.groma.getY(), c.z0 + c.plan.cz);
        List<Step> steps = new ArrayList<>();
        for (var h : huts)
            if (h.level() > 0 && h.level() < top && !ordered.contains(h.pos()) && ready(level, h.pos()))
                steps.add(new Step(GrowthRules.rank(h.hut(), h.level(), order.getOrDefault(h.hut(), 99)), h.pos().distSqr(mid), h.pos(), null));
        for (var e : HouseService.upgradable(level, c.colony))
            if (ready(level, e.pos())) steps.add(new Step(GrowthRules.rank("", e.level(), 60), e.pos().distSqr(mid), e.pos(), e));
        steps.sort(Comparator.comparingInt(Step::rank).thenComparingDouble(Step::far));

        int given = 0, tried = 0;
        for (Step s : steps) {
            if (given >= free || tried++ >= 8) break;                    // the rest in five seconds
            boolean ok = s.house != null ? HouseService.upgrade(level, c.colony, s.house)
                    : Integrations.colonies().upgradeHut(level, c.colony, s.pos, player) == ColonyAccess.Order.ORDERED;
            if (ok) given++;
            else REFUSED.put(s.pos, level.getGameTime() + AGAIN);
        }
        return given;
    }

    private static boolean ready(ServerLevel level, BlockPos pos) { return REFUSED.getOrDefault(pos, 0L) <= level.getGameTime() && level.isLoaded(pos); }
}
