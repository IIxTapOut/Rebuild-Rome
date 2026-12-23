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

    static void clear() {
        REFUSED.clear();
        CityGrowth.clear();
    }

    /** Brings the state of all lots up to date and orders what is next; returns how many orders were given. */
    public static int update(ServerLevel level, CityState.City c) { return update(level, c, member(level, c.colony)); }

    /** @param player in whose name orders are given; null = none are given */
    public static int update(ServerLevel level, CityState.City c, ServerPlayer player) {
        if (c.colony < 0 || c.opened < 0 || !CityCatalog.INSTANCE.buildings().isDone()) return 0;
        var all = CityCatalog.INSTANCE.buildings().join();
        ColonyAccess colonies = Integrations.colonies();
        Map<BlockPos, Integer> huts = new HashMap<>();
        int builders = 0;
        var standing = colonies.buildings(level, c.colony);
        for (var b : standing) {
            huts.put(b.pos(), b.level());
            if (b.hut().endsWith("blockhutbuilder") && b.level() > 0) builders++;
        }
        java.util.Set<BlockPos> ordered = new java.util.HashSet<>();
        for (var o : colonies.structureOrders(level, c.colony)) ordered.add(o.pos());
        int open = 0;
        for (int i = 0; i < c.plan.lots.size(); i++) {
            CityCatalog.Building b = all.get(c.plan.lots.get(i).wish().id());
            if (b == null || b.entry().laid()) continue;
            BlockPos at = CityService.anchor(c, i, b);
            CityState.Lot now = c.lot(i), then = now;
            boolean hut = b.shape().hut() != null, there = level.isLoaded(at);
            if (hut && huts.getOrDefault(at, 0) > 0) then = CityState.Lot.BUILT;
            else if (ordered.contains(at)) then = CityState.Lot.ORDERED;
            else if (there && now == CityState.Lot.ORDERED)              // the order is gone: done, or called off by the player
                then = !hut && done(level, c.plan.lots.get(i), b, at) ? CityState.Lot.BUILT : CityState.Lot.CLOSED;
            else if (there && hut && (now == CityState.Lot.BUILT || now == CityState.Lot.WAITING) && !huts.containsKey(at)) then = CityState.Lot.CLOSED;     // taken away
            if (then == CityState.Lot.ORDERED) open++;
            if (then != now) { c.lots.put(i, then); CityState.get(level).setDirty(); }
        }
        if (player != null)                                              // huts that stand there already and only lack a builder
            for (int i = 0; i < c.plan.lots.size(); i++)
                if (c.lot(i) == CityState.Lot.WAITING && order(level, c, i, player) == ColonyAccess.Order.ORDERED) open++;
        if (player == null || c.working) return 0;
        int given = 0, room = Math.max(1, builders) * PER_BUILDER;
        boolean held = false;
        if (c.auto) for (int i : queue(c, all)) {
            if (open + given >= room) break;
            var r = order(level, c, i, player);
            if (r == ColonyAccess.Order.ORDERED) given++;
            if (r == ColonyAccess.Order.NO_BUILDER || r == ColonyAccess.Order.WAITING) { held = true; break; }      // the builder's hut comes first
        }
        if (c.grow && !held && builders > 0) CityGrowth.update(level, c, player, standing, ordered, builders, open + given < builders);
        return given;
    }

    /** Lots that could be ordered now, the most urgent first. */
    static List<Integer> queue(CityState.City c, Map<String, CityCatalog.Building> all) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < c.plan.lots.size(); i++) if (c.lot(i) == CityState.Lot.OPEN && c.plan.lots.get(i).opens() <= c.opened && all.containsKey(c.plan.lots.get(i).wish().id())
                && !all.get(c.plan.lots.get(i).wish().id()).entry().laid()) out.add(i);
        out.sort(Comparator.<Integer>comparingInt(i -> c.plan.lots.get(i).opens()).thenComparingInt(i -> all.get(c.plan.lots.get(i).wish().id()).entry().order())
                .thenComparingInt(i -> i));
        return out;
    }

    /** Orders one lot, whatever its turn. */
    public static ColonyAccess.Order order(ServerLevel level, CityState.City c, int i, ServerPlayer player) {
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().join().get(c.plan.lots.get(i).wish().id());
        if (b == null) return ColonyAccess.Order.BLOCKED;
        if (b.entry().laid()) return ColonyAccess.Order.ORDERED;          // CityService.govern sends the works
        BlockPos at = CityService.anchor(c, i, b);
        if (REFUSED.getOrDefault(at, 0L) > level.getGameTime()) return ColonyAccess.Order.NOT_YET;
        if (!level.isLoaded(at)) return ColonyAccess.Order.BLOCKED;
        var r = Integrations.colonies().orderNew(level, c.colony, b.shape().hut(), b.pack().name(), b.entry().firstLevel(), at, c.plan.lots.get(i).turns(), name(c.plan.lots.get(i).wish()), player);
        if (r == ColonyAccess.Order.ORDERED || r == ColonyAccess.Order.WAITING) {
            c.lots.put(i, r == ColonyAccess.Order.ORDERED ? CityState.Lot.ORDERED : CityState.Lot.WAITING);
            CityState.get(level).setDirty();
        } else if (r == ColonyAccess.Order.NOT_YET) REFUSED.put(at, level.getGameTime() + AGAIN);
        return r;
    }

    /** Has a decoration been finished? (The order alone does not tell: the player may have cancelled it.) */
    private static boolean done(ServerLevel level, io.github.iixtapout.rebuildrome.city.plan.Lot l, CityCatalog.Building b, BlockPos at) {
        var bp = io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load(b.pack().path() + "/" + b.entry().firstLevel()).orElse(null);
        if (bp == null) return true;
        var rot = net.minecraft.world.level.block.Rotation.values()[l.turns()];
        int[] a = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.rotate(bp.anchor()[0], bp.anchor()[2], bp, rot);
        int all = 0, set = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = bp.groundLevel() + 1; y < bp.sizeY(); y++)
            for (int z = 0; z < bp.sizeZ(); z += 2)
                for (int x = y % 2; x < bp.sizeX(); x += 2) {
                    String id = bp.blockId(x, y, z);
                    if (id.endsWith(":air") || id.startsWith("structurize:")) continue;
                    int[] r = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.rotate(x, z, bp, rot);
                    all++;
                    if (!level.getBlockState(p.set(at.getX() + r[0] - a[0], at.getY() + y - bp.anchor()[1], at.getZ() + r[1] - a[1])).isAir()) set++;
                }
        return set >= all * 0.6;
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
