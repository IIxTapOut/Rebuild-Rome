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
 * Places foreign settlements while the player explores: every few seconds the cells around each player are
 * checked; when a cell's candidate site is fully loaded, a culture is chosen by biome preference and the
 * settlement is founded (tier 1). Cells are examined only once (stored in SettlementManager).
 *
 * Later improvement: build the core already during chunk generation (custom structure) so it is never seen popping in.
 */
public final class SettlementSpawner {
    private static final int CHECK_INTERVAL = 100;
    private static final int AREA_RADIUS = 76; // settlement radius + terrain margin

    private SettlementSpawner() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (!RRConfig.SETTLEMENTS_ENABLED.get()) return;
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % CHECK_INTERVAL != 0) return;
        int spacing = RRConfig.SETTLEMENT_SPACING.get();
        SettlementManager manager = SettlementManager.get(level);
        for (ServerPlayer player : level.players()) {
            int pcx = SettlementCells.cellOf(player.getBlockX(), spacing), pcz = SettlementCells.cellOf(player.getBlockZ(), spacing);
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++)
                    tryCell(level, manager, player, pcx + dx, pcz + dz, spacing);
        }
    }

    private static void tryCell(ServerLevel level, SettlementManager manager, ServerPlayer player, int cx, int cz, int spacing) {
        long key = SettlementCells.key(cx, cz);
        if (manager.isCellProcessed(key)) return;
        long seed = level.getSeed();
        int[] c = SettlementCells.candidate(cx, cz, spacing, seed);
        double dist = Math.hypot(player.getX() - c[0], player.getZ() - c[1]);
        if (dist > 150) return; // wait until the player comes closer so the whole site is loaded
        BlockPos min = new BlockPos(c[0] - AREA_RADIUS, 0, c[1] - AREA_RADIUS);
        BlockPos max = new BlockPos(c[0] + AREA_RADIUS, 0, c[1] + AREA_RADIUS);
        if (!Chunks.ready(level, min.getX(), min.getZ(), max.getX(), max.getZ())) return;

        manager.markCellProcessed(key);
        BlockPos spawn = level.getSharedSpawnPos();
        if (Math.hypot(c[0] - spawn.getX(), c[1] - spawn.getZ()) < RRConfig.SETTLEMENT_MIN_SPAWN_DISTANCE.get()) return;
        if (SettlementCells.roll(cx, cz, seed, 1) > RRConfig.SETTLEMENT_CHANCE.get()) return;
        if (io.github.iixtapout.rebuildrome.capital.CapitalService.reserved(level, c[0], c[1], 90)) {
            RebuildRome.LOGGER.info("Cell {},{}: skipped, land of a capital", cx, cz);
            return;
        }
        if (tooCloseToColony(level, c[0], c[1])) {
            RebuildRome.LOGGER.info("Cell {},{}: skipped, a player colony is too close", cx, cz);
            return;
        }

        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c[0], c[1]);
        BlockPos center = new BlockPos(c[0], y, c[1]);
        Holder<Biome> biome = level.getBiome(center);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_DEEP_OCEAN)) return;

        String culture = chooseCulture(level.registryAccess().registryOrThrow(Registries.BIOME), biome, SettlementCells.roll(cx, cz, seed, 2));
        if (culture == null) return;
        long siteSeed = seed ^ key;
        var founded = SettlementService.found(level, center, culture, 1, siteSeed, 4); // village core (35 % of the plan) needs 4+ buildings
        RebuildRome.LOGGER.info("Cell {},{}: {} {}", cx, cz, culture, founded.isPresent() ? "founded" : "site unsuitable");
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
