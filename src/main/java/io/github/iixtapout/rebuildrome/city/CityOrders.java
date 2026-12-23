package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.city.plan.CityWish;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.MonumentRegistry;
import io.github.iixtapout.rebuildrome.monument.MonumentRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Hands the lots of a city to the colony's builders, a few at a time and in a sensible order: first who builds, then
 * who feeds and houses people, then everything else. The player can order any lot out of turn or keep it free.
 */
public final class CityOrders {
    /** So many orders wait for each builder at most. */
    private static final int PER_BUILDER = 2;
    /** A building that needs research first is tried again after this many ticks. */
    private static final int AGAIN = 20 * 60 * 5;
    private static final Map<BlockPos, Long> REFUSED = new HashMap<>();

    private CityOrders() {}

    static void clear() { REFUSED.clear(); }

    /** Brings the state of all lots up to date and orders what is next; returns how many orders were given. */
    public static int update(ServerLevel level, CityState.City c) {
        if (c.colony < 0 || c.opened < 0 || !CityCatalog.INSTANCE.buildings().isDone()) return 0;
        var all = CityCatalog.INSTANCE.buildings().join();
        ColonyAccess colonies = Integrations.colonies();
        Map<BlockPos, Integer> huts = new HashMap<>();
        int builders = 0;
        for (var b : colonies.buildings(level, c.colony)) {
            huts.put(b.pos(), b.level());
            if (b.hut().endsWith("blockhutbuilder") && b.level() > 0) builders++;
        }
        java.util.Set<BlockPos> ordered = new java.util.HashSet<>();
        for (var o : colonies.structureOrders(level, c.colony)) ordered.add(o.pos());
        int open = 0;
        for (int i = 0; i < c.plan.lots.size(); i++) {
            CityCatalog.Building b = all.get(c.plan.lots.get(i).wish().id());
            if (b == null) continue;
            BlockPos at = CityService.anchor(c, i, b);
            CityState.Lot now = c.lot(i), then = now;
            boolean hut = b.shape().hut() != null;
            if (hut && huts.getOrDefault(at, 0) > 0) then = CityState.Lot.BUILT;
            else if (ordered.contains(at)) then = CityState.Lot.ORDERED;
            else if (now == CityState.Lot.ORDERED && level.isLoaded(at)) then = hut ? CityState.Lot.OPEN : CityState.Lot.BUILT;     // a finished decoration leaves the list
            else if (now == CityState.Lot.BUILT && hut && level.isLoaded(at)) then = CityState.Lot.OPEN;                              // torn down
            if (then == CityState.Lot.ORDERED) open++;
            if (then != now) { c.lots.put(i, then); CityState.get(level).setDirty(); }
        }
        if (!c.auto || c.working) return 0;
        ServerPlayer player = member(level, c.colony);
        if (player == null) return 0;
        int given = 0;
        for (int i : queue(c, all)) {
            if (open + given >= Math.max(1, builders) * PER_BUILDER) break;
            if (order(level, c, i, player) == ColonyAccess.Order.ORDERED) given++;
        }
        return given;
    }

    /** Lots that could be ordered now, the most urgent first. */
    static List<Integer> queue(CityState.City c, Map<String, CityCatalog.Building> all) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < c.plan.lots.size(); i++) if (c.lot(i) == CityState.Lot.OPEN && c.plan.lots.get(i).tier() <= c.opened && all.containsKey(c.plan.lots.get(i).wish().id())) out.add(i);
        out.sort(Comparator.<Integer>comparingInt(i -> c.plan.lots.get(i).tier()).thenComparingInt(i -> all.get(c.plan.lots.get(i).wish().id()).entry().order())
                .thenComparingInt(i -> i));
        return out;
    }

    /** Orders one lot, whatever its turn. */
    public static ColonyAccess.Order order(ServerLevel level, CityState.City c, int i, ServerPlayer player) {
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().join().get(c.plan.lots.get(i).wish().id());
        if (b == null) return ColonyAccess.Order.BLOCKED;
        BlockPos at = CityService.anchor(c, i, b);
        if (REFUSED.getOrDefault(at, 0L) > level.getGameTime()) return ColonyAccess.Order.NOT_YET;
        if (!level.isLoaded(at)) return ColonyAccess.Order.BLOCKED;
        var r = Integrations.colonies().orderNew(level, c.colony, b.shape().hut(), b.pack().name(), b.entry().firstLevel(), at, c.plan.lots.get(i).turns(), name(c.plan.lots.get(i).wish()), player);
        if (r == ColonyAccess.Order.ORDERED) {
            c.lots.put(i, CityState.Lot.ORDERED);
            CityState.get(level).setDirty();
        } else if (r == ColonyAccess.Order.NOT_YET) REFUSED.put(at, level.getGameTime() + AGAIN);
        return r;
    }

    static ServerPlayer member(ServerLevel level, int colony) {
        return level.players().stream().filter(p -> Integrations.colonies().isMember(level, colony, p)).findFirst().orElse(null);
    }

    /** Translation key of a building: the hut's own name, the monument's, or the last part of its path. */
    public static String name(CityWish w) {
        var buildings = CityCatalog.INSTANCE.buildings();
        CityCatalog.Building b = buildings.isDone() ? buildings.join().get(w.id()) : null;
        if (b == null) return w.id();
        if (b.entry().name().isPresent()) return b.entry().name().get();
        if (b.shape().hut() != null) return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(b.shape().hut())).getDescriptionId();
        String path = b.entry().path();
        if (path.startsWith("civil/domus") || path.startsWith("civil/insula")) return "rebuildrome.house." + path.substring(6);
        return MonumentRules.definitionFor(path, MonumentRegistry.INSTANCE.all()).map(d -> d.translationKey()).orElse(path);
    }
}
