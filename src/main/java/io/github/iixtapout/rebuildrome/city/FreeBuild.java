package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.town.TownBuilding;
import io.github.iixtapout.rebuildrome.town.TownService;
import io.github.iixtapout.rebuildrome.town.TownState;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Building without the plan: anything the town may build, put by the player where he likes, on and around its land. Aqueducts, bridges, quays and
 * arches ({@link TownBuilding#raw}) are set as they are; for all others the ground is levelled first.
 */
public final class FreeBuild {
    private FreeBuild() {}

    /** How far from the town's land one may still build. */
    private static final int BEYOND = 160;

    /** @param tier the town must have for it */
    public record Piece(String folder, String path, boolean leveled, boolean raw, int tier) {
        String blueprint() { return folder + "/" + path + (leveled ? "1" : ""); }
    }

    /** What can be set by itself: first the pieces no lot is planned for, then the buildings of the plan. */
    public static List<Piece> pieces() {
        List<Piece> out = new ArrayList<>();
        var all = CityCatalog.INSTANCE.buildings();
        if (!all.isDone()) return out;
        String folder = all.join().values().stream().filter(b -> b.people().equals(CityCatalog.ROMAN)).findFirst().map(b -> b.pack().path()).orElse("rebuildrome/roma");
        TownBuilding.Registry.INSTANCE.all().entrySet().stream().filter(e -> e.getValue().free() >= 0).sorted(Comparator.comparingInt((java.util.Map.Entry<String, TownBuilding> e) -> e.getValue().free()).thenComparing(java.util.Map.Entry::getKey))
                .forEach(e -> out.add(new Piece(folder, e.getKey(), false, e.getValue().raw(), e.getValue().free())));
        all.join().values().stream().filter(b -> b.people().equals(CityCatalog.ROMAN)).filter(b -> !b.entry().site().contains("forum") || b.entry().tiers().stream().anyMatch(t -> t > 0) && !b.entry().site().equals("forum"))
                .sorted(Comparator.comparingInt((CityCatalog.Building b) -> b.entry().laid() ? 1 : 0).thenComparingInt(b -> tier(b)).thenComparingInt(b -> b.entry().order()))
                .forEach(b -> { if (out.stream().noneMatch(p -> p.path.equals(b.entry().path()))) out.add(new Piece(b.pack().path(), b.entry().path(), b.entry().leveled(), false, tier(b))); });
        return out;
    }

    private static int tier(CityCatalog.Building b) { return b.entry().tiers().stream().mapToInt(Integer::intValue).min().orElse(0); }

    static CompoundTag write(ServerLevel level, TownState.Town t, ServerPlayer p) {
        CompoundTag out = new CompoundTag();
        ListTag l = new ListTag();
        for (Piece x : pieces()) {
            Blueprint b = BlueprintLocator.load(x.blueprint() + ".blueprint").orElse(null);
            if (b == null) continue;
            TownService.Offer o = TownService.offer(level, t, p, house(x, BlockPos.ZERO, 0, b), 1);
            CompoundTag c = new CompoundTag();
            c.putString("path", x.path);
            c.putString("blueprint", x.blueprint());
            c.putString("name", CityOrders.name(x.path));
            c.putString("icon", TownBuilding.Registry.INSTANCE.of(x.path).icon());
            c.putInt("tier", x.tier);
            c.putBoolean("raw", x.raw);
            c.putIntArray("cost", new int[]{o.cost().wood(), o.cost().stone(), o.cost().brick(), o.cost().marble()});
            c.putInt("coins", o.coins());
            c.putInt("seconds", o.seconds());
            c.putBoolean("enough", o.enough() || p.isCreative());
            l.add(c);
        }
        out.put("pieces", l);
        return out;
    }

    /** @param corner lowest column of its ground, on the floor */
    private static TownState.House house(Piece x, BlockPos corner, int turns, Blueprint b) {
        Rotation rot = Rotation.values()[turns & 3];
        int[] a = BlueprintPlacer.rotate(b.anchor()[0], b.anchor()[2], b, rot);
        int sx = BlueprintPlacer.rotatedSizeX(b, rot), sz = BlueprintPlacer.rotatedSizeZ(b, rot);
        return new TownState.House(x.folder, x.path, 0, x.leveled, new BlockPos(corner.getX() + a[0], corner.getY() + b.anchor()[1] - b.groundLevel(), corner.getZ() + a[1]), turns & 3,
                corner, corner.offset(sx - 1, 0, sz - 1));
    }

    /** Orders a building at {@code corner}; the message key of what is in the way, or null. */
    public static String place(ServerPlayer p, CityState.City c, TownState.Town t, String path, BlockPos corner, int turns) {
        ServerLevel level = p.serverLevel();
        Piece x = pieces().stream().filter(k -> k.path.equals(path)).findFirst().orElse(null);
        Blueprint b = x == null ? null : BlueprintLocator.load(x.blueprint() + ".blueprint").orElse(null);
        if (b == null || p.blockPosition().distSqr(corner) > 200 * 200) return "rebuildrome.town.answer.blocked";
        if (x.tier > CityOrders.tier(level, c)) return "rebuildrome.town.answer.tier";
        TownState.House h = house(x, corner, turns, b);
        Rect r = new Rect(h.low.getX(), h.low.getZ(), h.high.getX(), h.high.getZ());
        BlockPos mid = new BlockPos(r.centerX(), corner.getY(), r.centerZ());
        if (mid.getX() < t.x0 - BEYOND || mid.getX() > t.x1 + BEYOND || mid.getZ() < t.z0 - BEYOND || mid.getZ() > t.z1 + BEYOND) return "rebuildrome.town.free.far";
        if (TownState.get(level).towns().stream().anyMatch(o -> o != t && o.contains(mid)) || io.github.iixtapout.rebuildrome.rome.RomeService.tooNear(level, mid)
                || io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).nearest(mid, 140).isPresent()) return "rebuildrome.town.free.foreign";
        if (t.houses.stream().anyMatch(o -> overlaps(o, h, x.raw)) || t.sites.stream().anyMatch(o -> overlaps(o.house, h, x.raw))) return "rebuildrome.town.free.taken";
        if (!x.raw && onStreet(c, r)) return "rebuildrome.town.free.street";
        TownService.Answer a = TownService.order(level, t, p, h, false);
        if (a != TownService.Answer.ORDERED) return "rebuildrome.town.answer." + a.name().toLowerCase(java.util.Locale.ROOT);
        t.include(r.minX() - 4, r.minZ() - 4, r.maxX() + 4, r.maxZ() + 4);
        if (!x.raw) t.site(h.anchor).rough = true;
        for (int i = 0; i < c.plan.lots.size(); i++) {                           // no second house on the same ground
            var o = c.plan.lots.get(i).rect();
            if (c.lot(i) == CityState.Lot.OPEN && r.minX() <= c.x0 + o.maxX() && r.maxX() >= c.x0 + o.minX() && r.minZ() <= c.z0 + o.maxZ() && r.maxZ() >= c.z0 + o.minZ()) c.lots.put(i, CityState.Lot.CLOSED);
        }
        CityState.get(level).setDirty();
        return null;
    }

    /** Aqueducts and arches may lead over things, but not two of the same into one another. */
    private static boolean overlaps(TownState.House o, TownState.House h, boolean raw) {
        if (raw && TownBuilding.Registry.INSTANCE.of(o.path).raw() && !o.path.equals(h.path)) return false;
        return h.low.getX() <= o.high.getX() && h.high.getX() >= o.low.getX() && h.low.getZ() <= o.high.getZ() && h.high.getZ() >= o.low.getZ();
    }

    private static boolean onStreet(CityState.City c, Rect r) { return onStreet(c.plan, c.x0, c.z0, c.opened, c.wall, r.minX(), r.minZ(), r.maxX(), r.maxZ()); }

    /** Does a street or the wall run through this piece of land (world columns)? Also used by the ghost of the client. */
    public static boolean onStreet(CityPlan plan, int x0, int z0, int opened, boolean wall, int minX, int minZ, int maxX, int maxZ) {
        for (int z = Math.max(0, minZ - z0); z <= Math.min(plan.d - 1, maxZ - z0); z++) for (int x = Math.max(0, minX - x0); x <= Math.min(plan.w - 1, maxX - x0); x++) {
            int i = z * plan.w + x;
            if (plan.use[i] == CityPlan.STREET && plan.stage[i] <= opened || plan.use[i] == CityPlan.WALL && wall) return true;
        }
        return false;
    }

    /** Earthworks for a building somebody put into the landscape: level ground beneath it, gentle slopes around, but not into neighbours and streets. */
    public static PlacementQueue.Job ground(ServerLevel level, TownState.Town t, TownState.House h) {
        CityState.City c = CityState.get(level).of(t.id);
        Rect own = new Rect(h.low.getX(), h.low.getZ(), h.high.getX(), h.high.getZ());
        return SettlementBuilder.plot(level, own, h.low.getY(), Blocks.STONE_BRICKS.defaultBlockState(), (x, z) -> {
            if (own.contains(x, z)) return true;
            for (TownState.House o : t.houses) if (x >= o.low.getX() - 1 && x <= o.high.getX() + 1 && z >= o.low.getZ() - 1 && z <= o.high.getZ() + 1) return false;
            for (TownState.Site o : t.sites) if (o.house != h && x >= o.house.low.getX() - 1 && x <= o.house.high.getX() + 1 && z >= o.house.low.getZ() - 1 && z <= o.house.high.getZ() + 1) return false;
            return c == null || !onStreet(c, new Rect(x, z, x, z));
        });
    }
}
