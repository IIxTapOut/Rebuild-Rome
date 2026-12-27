package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.Surveyor;
import io.github.iixtapout.rebuildrome.road.RoadRules;
import io.github.iixtapout.rebuildrome.road.RoadService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Whether a place is good for a town, and where nearby it would be better. Works with the heights the world generator will give the land, so nothing
 * has to be loaded for it.
 */
public final class CitySites {
    private CitySites() {}

    private static final Map<Long, SiteRules.Land> KNOWN = new HashMap<>();

    /** The land around a groma. */
    static SiteRules.Land here(ServerLevel level, BlockPos groma) { return KNOWN.computeIfAbsent(groma.asLong(), k -> SiteRules.look(RoadService.land(level), groma.getX(), groma.getZ(), CityMenu.SIZES[1], 6)); }

    // ------------------------------------------------------------------ the search

    private static final String SPOT = "rebuildrome.site";
    private static final Map<UUID, CompletableFuture<int[]>> SEARCHES = new HashMap<>();

    /** The place the player was shown, or null. */
    public static BlockPos spot(ServerPlayer p) {
        var kept = p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        return kept.contains(SPOT) ? BlockPos.of(kept.getLong(SPOT)) : null;
    }

    private static void mark(ServerPlayer p, BlockPos at) {
        var kept = p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if (at == null) kept.remove(SPOT);
        else kept.putLong(SPOT, at.asLong());
        p.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, kept);          // survives his death
        io.github.iixtapout.rebuildrome.map.MapService.send(p);
    }

    static boolean searching(UUID player) { return SEARCHES.containsKey(player); }

    /** He has founded his town. */
    static void forget(ServerPlayer p) { mark(p, null); }

    /** Land that belongs to others: {x, z, distance to keep}. */
    private static List<int[]> others(ServerLevel level, int radius) {
        List<int[]> out = new ArrayList<>();
        for (var s : io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all()) if (!s.planned()) out.add(new int[]{s.center().getX(), s.center().getZ(), radius + 130});
        for (var t : io.github.iixtapout.rebuildrome.town.TownState.get(level).towns()) out.add(new int[]{t.center.getX(), t.center.getZ(), radius + 260});
        for (var c : io.github.iixtapout.rebuildrome.capital.CapitalState.get(level).all())
            if (c.site != null && c.definition() != null) out.add(new int[]{c.site.getX(), c.site.getZ(), c.definition().radius() + radius + 160});
        return out;
    }

    /** Looks for a better place in the background and tells the player where it is. */
    public static void search(ServerPlayer p, BlockPos from) { search(p, from, SiteRules.taken(others(p.serverLevel(), CityMenu.SIZES[1]), from.getX(), from.getZ())); }

    private static void search(ServerPlayer p, BlockPos from, boolean away) {
        if (searching(p.getUUID())) return;
        ServerLevel level = p.serverLevel();
        RoadRules.Terrain land = RoadService.land(level);
        List<int[]> others = others(level, CityMenu.SIZES[1]);
        SEARCHES.put(p.getUUID(), CompletableFuture.supplyAsync(() -> SiteRules.best(land, from.getX(), from.getZ(), CityMenu.SIZES[1], others, away), Surveyor.scout()));
    }

    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (SEARCHES.isEmpty() || event.getServer().getTickCount() % 10 != 3) return;
        SEARCHES.entrySet().removeIf(e -> {
            if (!e.getValue().isDone()) return false;
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(e.getKey());
            int[] xyz = null;
            try { xyz = e.getValue().join(); } catch (RuntimeException x) { RebuildRome.LOGGER.error("Search for a town site failed", x); }
            if (p == null) return true;
            if (xyz == null) { p.sendSystemMessage(Component.translatable("rebuildrome.city.site.none").withStyle(ChatFormatting.GOLD)); return true; }
            BlockPos at = new BlockPos(xyz[0], xyz[1], xyz[2]);
            mark(p, at);
            SiteRules.Land l = SiteRules.look(RoadService.land(p.serverLevel()), at.getX(), at.getZ(), CityMenu.SIZES[1], 6);
            double dx = at.getX() - p.getX(), dz = at.getZ() - p.getZ();
            p.sendSystemMessage(Component.translatable("rebuildrome.city.site.found", (int) Math.round(Math.hypot(dx, dz) / 10) * 10, side(dx, dz), Component.translatable("rebuildrome.city.land." + l.grade()), at.getX(), at.getZ()).withStyle(ChatFormatting.GOLD));
            return true;
        });
    }

    /** Point of the compass, as a name. */
    public static Component side(double dx, double dz) {
        return Component.translatable("rebuildrome.direction." + new String[]{"N", "NO", "O", "SO", "S", "SW", "W", "NW"}[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)]);
    }

    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        KNOWN.clear();
        SEARCHES.clear();
    }
}
