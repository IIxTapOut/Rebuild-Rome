package io.github.iixtapout.rebuildrome.settlement.gen;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.settlement.SettlementService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Places foreign settlements while the player explores: every few seconds the cells around each player are checked. A site is
 * decided on ({@link #wanted}) long before anybody can see it, its land is loaded ahead of the player, a culture is chosen by biome
 * preference and the settlement founded (tier 1); the land stays loaded until the last house stands, so nobody sees it grow out of
 * the ground. Cells are examined only once (stored in SettlementManager).
 */
public final class SettlementSpawner {
    private static final int CHECK_INTERVAL = 100;
    private static final int AREA_RADIUS = 76; // settlement radius + terrain margin
    /** Blocks from the player at which the work begins, and at which a site that is not founded yet is given up again. */
    public static final int REACH = 380, LOST = 520;

    /** A site whose land is being loaded or built on. */
    private static final class Site {
        final int cx, cz;
        /** Places that could do, the best first. */
        final List<int[]> places;
        /** In the drawn world: whose village it is and what it is called. */
        io.github.iixtapout.rebuildrome.mare.MareWorld.Place drawn;
        int x, z, tried;
        long since;
        io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.Ticket works;
        Site(int cx, int cz, List<int[]> places, long now) { this.cx = cx; this.cz = cz; this.places = places; go(now); }
        void go(long now) { x = places.get(tried)[0]; z = places.get(tried)[1]; since = now; }
    }

    private static final int TRIES = 3;
    private static final Map<Long, Site> SITES = new java.util.LinkedHashMap<>();
    /** What the scout has to say about the cells around the players. */
    private static final Map<Long, java.util.concurrent.CompletableFuture<List<int[]>>> SCOUTED = new java.util.HashMap<>();

    private SettlementSpawner() {}

    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        SITES.clear();
        SCOUTED.clear();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (!RRConfig.SETTLEMENTS_ENABLED.get()) return;
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % 20 == 0 && !SITES.isEmpty()) SITES.values().removeIf(s -> !work(level, s, now));
        if (now % CHECK_INTERVAL != 0) return;
        int spacing = RRConfig.SETTLEMENT_SPACING.get();
        SettlementManager manager = SettlementManager.get(level);
        if (io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) { drawn(level, manager); return; }
        for (ServerPlayer player : level.players()) {
            int pcx = SettlementCells.cellOf(player.getBlockX(), spacing), pcz = SettlementCells.cellOf(player.getBlockZ(), spacing);
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++) tryCell(level, manager, player, pcx + dx, pcz + dz, spacing);
        }
    }

    /** Where a village of the drawn map may stand, blocks from its place: the first that does is taken. */
    private static final int[][] ABOUT = {{0, 0}, {28, 0}, {-28, 0}, {0, 28}, {0, -28}, {40, 40}, {-40, 40}, {40, -40}, {-40, -40}};

    /** The drawn world has its villages at fixed places, with their people and name (Finn, 27.12.: no Roman village at Memphis). */
    private static void drawn(ServerLevel level, SettlementManager manager) {
        var all = io.github.iixtapout.rebuildrome.mare.MareWorld.places();
        for (int i = 0; i < all.size(); i++) {
            var p = all.get(i);
            long key = SettlementCells.key(DRAWN + (p.id().hashCode() & 0xFFFFF), DRAWN);
            if (p.rank() > 1 || manager.isCellProcessed(key) || SITES.containsKey(key)) continue;
            double near = level.players().stream().filter(q -> !q.isSpectator()).mapToDouble(q -> Math.hypot(q.getX() - p.x(), q.getZ() - p.z())).min().orElse(1e9);
            if (near > REACH || near > 150 && SITES.values().stream().anyMatch(s -> s.works == null) || tooCloseToColony(level, p.x(), p.z())) continue;
            Site s = new Site(DRAWN + (p.id().hashCode() & 0xFFFFF), DRAWN, java.util.Arrays.stream(ABOUT).map(o -> new int[]{p.x() + o[0], p.z() + o[1]}).toList(), level.getGameTime());
            s.drawn = p;
            SITES.put(key, s);
        }
    }

    /** Far off all cells of a world. */
    private static final int DRAWN = 4_000_000;

    private static void tryCell(ServerLevel level, SettlementManager manager, ServerPlayer player, int cx, int cz, int spacing) {
        long key = SettlementCells.key(cx, cz);
        if (manager.isCellProcessed(key) || SITES.containsKey(key)) return;
        long seed = level.getSeed();
        // where the capitals lie decides who lives here: they are found in the first minutes of a world
        List<Realms.Seat> seats = io.github.iixtapout.rebuildrome.capital.CapitalService.seats(level);
        if (seats == null) return;
        int half = spacing / 2;
        if (SettlementCells.roll(cx, cz, seed, 1) > RRConfig.SETTLEMENT_CHANCE.get() && Realms.ruler(cx * spacing + half, cz * spacing + half, seats) == null) { manager.markCellProcessed(key); return; }
        var scouted = SCOUTED.get(key);
        if (scouted == null) {
            var land = io.github.iixtapout.rebuildrome.road.RoadService.land(level);
            var noise = level.getChunkSource().getGenerator().getBiomeSource();
            var climate = level.getChunkSource().randomState().sampler();
            SCOUTED.put(key, java.util.concurrent.CompletableFuture.supplyAsync(() -> Realms.prefer(SiteScout.places(cx, cz, spacing, seed, land), c -> noise.getNoiseBiome(c[0] >> 2, land.roughGround(c[0], c[1]) >> 2, c[1] >> 2, climate),
                    c -> SiteScout.score(land, c[0], c[1]), seats), io.github.iixtapout.rebuildrome.core.Surveyor.scout()));
            return;
        }
        if (!scouted.isDone()) return;
        List<int[]> places;
        try {
            places = scouted.join().stream().filter(c -> wanted(level, c)).sorted(java.util.Comparator.comparing(c -> onRoad(level, c))).limit(TRIES).toList();      // beside the great roads, not on them
        } catch (RuntimeException e) {
            RebuildRome.LOGGER.error("Cell {},{} could not be scouted", cx, cz, e);
            places = List.of();
        }
        if (places.isEmpty()) {
            RebuildRome.LOGGER.info("Cell {},{}: no place for a settlement", cx, cz);
            manager.markCellProcessed(key);
            SCOUTED.remove(key);
            return;
        }
        int[] c = places.get(0);
        double dist = Math.hypot(player.getX() - c[0], player.getZ() - c[1]);
        // one site after the other: loading land is work, too – unless the player is almost there
        if (dist > REACH || dist > 150 && SITES.values().stream().anyMatch(s -> s.works == null)) return;
        SITES.put(key, new Site(cx, cz, places, level.getGameTime()));
    }

    /** Far enough from the spawn point, from capitals and colonies? */
    private static boolean wanted(ServerLevel level, int[] c) {
        BlockPos spawn = level.getSharedSpawnPos();
        return Math.hypot(c[0] - spawn.getX(), c[1] - spawn.getZ()) >= RRConfig.SETTLEMENT_MIN_SPAWN_DISTANCE.get()
                && !io.github.iixtapout.rebuildrome.capital.CapitalService.reserved(level, c[0], c[1], 90) && !tooCloseToColony(level, c[0], c[1]);
    }

    private static boolean onRoad(ServerLevel level, int[] c) {
        for (var r : io.github.iixtapout.rebuildrome.road.RoadState.get(level).roads())
            for (int k = 0; k < r.points(); k += 16) if (Math.abs(r.px[k] - c[0]) < 90 && Math.abs(r.pz[k] - c[1]) < 90) return true;
        return false;
    }

    /** Once a second: keeps the land loaded, founds the settlement as soon as all of it is there. @return false when done with it */
    private static boolean work(ServerLevel level, Site s, long now) {
        if (s.works != null && s.works.isDone()) return false;
        // from the middle outwards, so the land is not asked for all at once
        int r = s.works != null ? AREA_RADIUS : (int) Math.min(AREA_RADIUS, 16 + (now - s.since) / 2);
        io.github.iixtapout.rebuildrome.city.CityService.keepLoaded(level, s.x - r, s.z - r, 2 * r + 1, 2 * r + 1);
        if (s.works != null) return true;
        if (level.players().stream().noneMatch(p -> Math.hypot(p.getX() - s.x, p.getZ() - s.z) < LOST)) return false;      // he went elsewhere; next time
        if (r < AREA_RADIUS || !Chunks.ready(level, s.x - r, s.z - r, s.x + r, s.z + r)) {
            if ((now - s.since) / 20 % 30 == 29) RebuildRome.LOGGER.debug("Cell {},{}: still waiting for its land after {} s", s.cx, s.cz, (now - s.since) / 20);
            return true;
        }
        long t = System.nanoTime();
        s.works = found(level, s);
        long ms = (System.nanoTime() - t) / 1_000_000;
        if (ms > 60) RebuildRome.LOGGER.debug("Founding a settlement took {} ms in one tick", ms);
        if (s.works == null && ++s.tried < s.places.size()) { s.go(now); return true; }       // the second best place, then
        SettlementManager.get(level).markCellProcessed(SettlementCells.key(s.cx, s.cz));
        SCOUTED.remove(SettlementCells.key(s.cx, s.cz));
        return s.works != null;
    }

    private static io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.Ticket found(ServerLevel level, Site s) {
        long key = SettlementCells.key(s.cx, s.cz), seed = level.getSeed();
        // while this one was looked for, a village may have been founded by command: two on one place eat each other's roofs
        if (SettlementManager.get(level).all().stream().anyMatch(o -> Math.hypot(o.center().getX() - s.x, o.center().getZ() - s.z) < 2 * AREA_RADIUS)) {
            RebuildRome.LOGGER.info("Cell {},{}: taken", s.cx, s.cz);
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.x, s.z);
        BlockPos center = new BlockPos(s.x, y, s.z);
        Holder<Biome> biome = level.getBiome(center);
        if (s.drawn != null) {
            var founded = SettlementService.found(level, center, s.drawn.culture(), 1, seed ^ key, 4, s.drawn.name());
            RebuildRome.LOGGER.info("{} ({}): {}", s.drawn.name(), s.drawn.culture(), founded.isPresent() ? "founded" : "no room at " + center.toShortString());
            return founded.map(f -> f.built().ticket()).orElse(null);
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
            RebuildRome.LOGGER.info("Cell {},{}: water", s.cx, s.cz);
            return null;
        }
        var seats = io.github.iixtapout.rebuildrome.capital.CapitalService.seats(level);
        String culture = Realms.choose(level.registryAccess().registryOrThrow(Registries.BIOME), biome, SettlementCells.roll(s.cx, s.cz, seed, 2), s.x, s.z, seats == null ? List.of() : seats);
        if (culture == null) return null;
        var founded = SettlementService.found(level, center, culture, 1, seed ^ key, 4); // village core (35 % of the plan) needs 4+ buildings
        RebuildRome.LOGGER.info("Cell {},{}: {} {}", s.cx, s.cz, culture, founded.isPresent() ? "founded" : "site unsuitable");
        return founded.map(f -> f.built().ticket()).orElse(null);
    }

    /** True if a player colony centre lies within {@code settlements.minColonyDistance} of the site. */
    public static boolean tooCloseToColony(ServerLevel level, int x, int z) {
        return SettlementCells.tooClose(io.github.iixtapout.rebuildrome.integration.Integrations.colonies().colonyCenters(level)
                        .stream().map(p -> new int[]{p.getX(), p.getZ()}).toList(), x, z, RRConfig.SETTLEMENT_MIN_COLONY_DISTANCE.get());
    }

    /**
     * Picks the culture whose most specific matching biome tag is smallest (e.g. "cypress" beats "plains").
     * Ties are broken by {@code roll}. The playable culture (Romans) is excluded for now.
     */
    public static String chooseCulture(net.minecraft.core.Registry<Biome> registry, Holder<Biome> biome, double roll) {
        List<String> best = new ArrayList<>();
        int bestSize = Integer.MAX_VALUE;
        for (Map.Entry<ResourceLocation, CultureDefinition> e : CultureRegistry.INSTANCE.all().entrySet()) {
            if (e.getValue().playable()) continue;
            int size = Integer.MAX_VALUE;
            for (String tag : e.getValue().preferredBiomeTags()) {
                TagKey<Biome> key = TagKey.create(Registries.BIOME, ResourceLocation.parse(tag));
                // our own culture tags (rebuildrome:thracian_lands …) are hand-picked, so they count as most specific
                if (biome.is(key)) size = Math.min(size, key.location().getNamespace().equals(RebuildRome.MOD_ID) ? 1
                        : registry.getTag(key).map(t -> t.size()).orElse(Integer.MAX_VALUE - 1));
            }
            if (size == Integer.MAX_VALUE) continue;
            if (size < bestSize) { bestSize = size; best.clear(); }
            if (size == bestSize) best.add(e.getKey().getPath());
        }
        if (best.isEmpty()) return null;
        best.sort(String::compareTo);
        return best.get((int) Math.min(best.size() - 1, Math.floor(roll * best.size())));
    }
}
