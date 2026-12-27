package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.city.plan.CityWish;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.monument.MonumentRegistry;
import io.github.iixtapout.rebuildrome.monument.MonumentRules;
import io.github.iixtapout.rebuildrome.town.TownBuilding;
import io.github.iixtapout.rebuildrome.town.TownService;
import io.github.iixtapout.rebuildrome.town.TownState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The lots of a city and what is built on them: the player orders any lot he likes, or lets the town go on by itself – first who builds, then
 * who feeds and houses people, then everything else.
 */
public final class CityOrders {
    private CityOrders() {}

    public static TownState.Town town(ServerLevel level, CityState.City c) { return c.colony < 0 ? null : TownState.get(level).of(c.colony); }

    /** The house a lot is meant for, not built yet. */
    public static TownState.House house(CityState.City c, int i, CityCatalog.Building b) {
        var r = c.plan.lots.get(i).rect();
        int y = c.plan.lots.get(i).level();
        return new TownState.House(b.pack().path(), b.entry().path(), 0, b.entry().leveled(), CityService.anchor(c, i, b), c.plan.lots.get(i).turns(),
                new BlockPos(c.x0 + r.minX(), y, c.z0 + r.minZ()), new BlockPos(c.x0 + r.maxX(), y, c.z0 + r.maxZ()));
    }

    static CityCatalog.Building building(CityState.City c, int i) {
        var all = CityCatalog.INSTANCE.buildings();
        return all.isDone() ? all.join().get(c.plan.lots.get(i).wish().id()) : null;
    }

    /** Brings the state of all lots up to date, and orders what is next if the town builds by itself; returns how many orders were given. */
    public static int update(ServerLevel level, CityState.City c) {
        TownState.Town t = town(level, c);
        if (t == null || c.opened < 0 || !CityCatalog.INSTANCE.buildings().isDone()) return 0;
        for (int i = 0; i < c.plan.lots.size(); i++) {
            CityCatalog.Building b = building(c, i);
            if (b == null || b.entry().laid()) continue;
            BlockPos at = CityService.anchor(c, i, b);
            CityState.Lot now = c.lot(i), then = t.at(at) != null ? CityState.Lot.BUILT : t.site(at) != null ? CityState.Lot.ORDERED : now == CityState.Lot.CLOSED ? now : CityState.Lot.OPEN;
            if (then != now) { c.lots.put(i, then); CityState.get(level).setDirty(); }
        }
        if (c.working) return 0;
        if (!c.started) return start(level, c, t);
        return c.auto ? next(level, c, t) : 0;
    }

    /** The first houses stand as soon as the streets do, and the storehouse is not empty. */
    private static int start(ServerLevel level, CityState.City c, TownState.Town t) {
        c.started = true;
        CityState.get(level).setDirty();
        int n = 0;
        for (var e : CityCatalog.INSTANCE.buildings().join().values()) {
            int left = e.entry().start();
            for (int i = 0; i < c.plan.lots.size() && left > 0; i++)
                if (c.plan.lots.get(i).wish().id().equals(e.entry().id()) && c.plan.lots.get(i).opens() <= c.opened && c.lot(i) == CityState.Lot.OPEN
                        && TownService.order(level, t, null, house(c, i, e), true) == TownService.Answer.ORDERED) {
                    c.lots.put(i, CityState.Lot.ORDERED);
                    left--;
                    n++;
                }
        }
        return n;
    }

    /** One order at a time and only from the town's own store: nobody finds his purse empty because the town was busy. */
    private static int next(ServerLevel level, CityState.City c, TownState.Town t) {
        if (t.sites.size() >= TownService.crews(t)) return 0;
        for (int i : queue(c)) {
            TownState.House h = house(c, i, building(c, i));
            if (!TownService.offer(level, t, null, h, 1).enough()) return 0;             // saves up for it
            if (TownService.order(level, t, null, h, false) == TownService.Answer.ORDERED) { c.lots.put(i, CityState.Lot.ORDERED); return 1; }
        }
        int top = TownService.allowed(level, t);
        BlockPos mid = new BlockPos(c.x0 + c.plan.cx, c.groma.getY(), c.z0 + c.plan.cz);
        var up = t.houses.stream().filter(h -> h.leveled && h.level < top && t.site(h.anchor) == null && h.level < TownService.highest(level, t, h))
                .min(Comparator.<TownState.House>comparingInt(h -> GrowthRules.rank(h.role(), h.level, 60)).thenComparingDouble(h -> h.anchor.distSqr(mid)));
        return up.isPresent() && TownService.offer(level, t, null, up.get(), up.get().level + 1).enough() && TownService.upgrade(level, t, null, up.get().anchor) == TownService.Answer.ORDERED ? 1 : 0;
    }

    /** Lots that could be ordered now, the most useful first. */
    public static List<Integer> queue(CityState.City c) {
        Map<String, CityCatalog.Building> all = CityCatalog.INSTANCE.buildings().join();
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < c.plan.lots.size(); i++) if (c.lot(i) == CityState.Lot.OPEN && c.plan.lots.get(i).opens() <= c.opened && all.containsKey(c.plan.lots.get(i).wish().id())
                && !all.get(c.plan.lots.get(i).wish().id()).entry().laid()) out.add(i);
        out.sort(Comparator.<Integer>comparingInt(i -> c.plan.lots.get(i).opens()).thenComparingInt(i -> all.get(c.plan.lots.get(i).wish().id()).entry().order())
                .thenComparingInt(i -> i));
        return out;
    }

    /** Orders one lot, whatever its turn. */
    public static TownService.Answer order(ServerLevel level, CityState.City c, int i, ServerPlayer player) {
        CityCatalog.Building b = building(c, i);
        TownState.Town t = town(level, c);
        if (b == null || t == null || b.entry().laid()) return TownService.Answer.BLOCKED;
        var a = TownService.order(level, t, player, house(c, i, b), false);
        if (a == TownService.Answer.ORDERED) { c.lots.put(i, CityState.Lot.ORDERED); CityState.get(level).setDirty(); }
        return a;
    }

    /** Translation key of a building: its own name in the list, the monument's, or that of its kind. */
    public static String name(CityWish w) {
        var buildings = CityCatalog.INSTANCE.buildings();
        CityCatalog.Building b = buildings.isDone() ? buildings.join().get(w.id()) : null;
        return b == null ? w.id() : b.entry().name().orElseGet(() -> name(b.entry().path()));
    }

    public static String name(String path) {
        if (path.startsWith("civil/domus") || path.startsWith("civil/insula")) return "rebuildrome.house." + path.substring(6).replaceAll("[0-9]$", "");
        if (path.startsWith("horti/")) return "rebuildrome.square." + path.substring(6);
        if (TownBuilding.Registry.INSTANCE.of(path).raw() && !path.startsWith("monuments/")) return TownService.name(path);      // several pieces make one monument
        return MonumentRules.definitionFor(path, MonumentRegistry.INSTANCE.all()).map(d -> d.translationKey()).orElseGet(() -> TownService.name(path));
    }

    /** Symbol of a building on the plan. */
    public static String icon(CityWish w) {
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().isDone() ? CityCatalog.INSTANCE.buildings().join().get(w.id()) : null;
        return b == null ? "minecraft:bricks" : b.entry().laid() ? "minecraft:poppy" : TownBuilding.Registry.INSTANCE.of(b.entry().path()).icon();
    }

    static int tier(ServerLevel level, CityState.City c) { return c.colony < 0 ? 0 : Math.max(0, EmpireState.get(level).tierOrder(c.colony)); }
}
