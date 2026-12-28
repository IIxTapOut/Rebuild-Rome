package io.github.iixtapout.rebuildrome.wild;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import io.github.iixtapout.rebuildrome.settlement.build.SettlementBuilder;
import io.github.iixtapout.rebuildrome.settlement.gen.SettlementCells;
import io.github.iixtapout.rebuildrome.terrain.Footprint;
import io.github.iixtapout.rebuildrome.terrain.HeightGrid;
import io.github.iixtapout.rebuildrome.terrain.TerrainApplier;
import io.github.iixtapout.rebuildrome.terrain.TerrainFitter;
import io.github.iixtapout.rebuildrome.terrain.TerrainSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Something to come upon everywhere (docs/systeme/unterwegs.md; Finn, 28.12.: "dass auch so leere Flächen ein bisschen gefüllt sind"): wells, camps,
 * ruins, huts and shrines in the country between the towns, each where it belongs. Built when somebody comes near for the first time.
 */
public final class WildService {
    private WildService() {}

    private static final int CHECK = 80, MARGIN = 6, SALT = 57;
    private static final long SEED = 0x3D51A7C49E02L;
    /** Two of a kind stand at least so far apart. */
    private static final int APART = 1300;

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % CHECK != 53 || !RRConfig.WILD_PLACES.get()) return;
        int spacing = RRConfig.WILD_SPACING.get();
        for (ServerPlayer p : level.players()) {
            int cx = SettlementCells.cellOf(p.getBlockX(), spacing), cz = SettlementCells.cellOf(p.getBlockZ(), spacing);
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) tryCell(level, p, cx + dx, cz + dz, spacing);
        }
    }

    private static void tryCell(ServerLevel level, ServerPlayer player, int cx, int cz, int spacing) {
        WildState st = WildState.get(level);
        long key = SettlementCells.key(cx, cz), seed = level.getSeed() ^ SEED;
        if (st.processed(key)) return;
        int[] c = SettlementCells.candidate(cx, cz, spacing, seed);
        if (Math.hypot(player.getX() - c[0], player.getZ() - c[1]) > 170) return;
        if (!Chunks.ready(level, c[0] - 48, c[1] - 48, c[0] + 48, c[1] + 48)) return;
        st.mark(key);
        if (SettlementCells.roll(cx, cz, seed, SALT) > RRConfig.WILD_CHANCE.get()) return;
        Random rnd = new Random(seed ^ key);
        for (int n = 0; n < 6; n++) {
            int x = c[0] + (n == 0 ? 0 : rnd.nextInt(64) - 32), z = c[1] + (n == 0 ? 0 : rnd.nextInt(64) - 32);
            if (found(level, new BlockPos(x, 0, z), rnd, null).isPresent()) return;
        }
    }

    /** Whether the country is empty here: no town, no way, nothing that has been built already. */
    private static boolean empty(ServerLevel level, int x, int z) {
        if (io.github.iixtapout.rebuildrome.settlement.gen.SettlementSpawner.tooCloseToColony(level, x, z) || io.github.iixtapout.rebuildrome.capital.CapitalService.reserved(level, x, z, 10)) return false;
        BlockPos spawn = level.getSharedSpawnPos();
        if (Math.hypot(x - spawn.getX(), z - spawn.getZ()) < 160) return false;
        for (var s : io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all()) if (Math.hypot(s.center().getX() - x, s.center().getZ() - z) < 150) return false;
        for (var o : io.github.iixtapout.rebuildrome.town.TownState.get(level).towns()) if (Math.hypot(o.center.getX() - x, o.center.getZ() - z) < 220) return false;
        for (var b : io.github.iixtapout.rebuildrome.bandits.BanditState.get(level).camps()) if (Math.hypot(b.center.getX() - x, b.center.getZ() - z) < 70) return false;
        for (var t : io.github.iixtapout.rebuildrome.tomb.TombState.get(level).tombs()) if (Math.hypot(t.center.getX() - x, t.center.getZ() - z) < 90) return false;
        for (WildState.Place p : WildState.get(level).places()) if (Math.hypot(p.at().getX() - x, p.at().getZ() - z) < 120) return false;
        for (var r : io.github.iixtapout.rebuildrome.road.RoadState.get(level).roads())
            for (int k = 0; k < r.points(); k += 12) if (Math.abs(r.px[k] - x) < 26 && Math.abs(r.pz[k] - z) < 26) return false;
        if (io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) {               // the towns and villages of the drawn world are to come, whether anybody has seen them or not
            for (var p : io.github.iixtapout.rebuildrome.mare.MareWorld.places()) if (Math.hypot(p.x() - x, p.z() - z) < (p.rank() == 3 ? 290 : p.rank() == 2 ? 220 : 140)) return false;
            for (var w : io.github.iixtapout.rebuildrome.mare.MareWorld.wonders()) if (w.on(x, z, 50)) return false;
            var map = io.github.iixtapout.rebuildrome.mare.MareWorld.map();
            if (map.river(x, z) < 26 || map.coast(x, z) < 34) return false;
        }
        return true;
    }

    /** Builds one there if the ground is fit for it; with a given kind (tests, command) neither neighbours nor landscape matter. */
    public static Optional<WildState.Place> found(ServerLevel level, BlockPos xz, Random rnd, String kind) {
        int x = xz.getX(), z = xz.getZ();
        if (kind == null && !empty(level, x, z)) return Optional.empty();
        WildState st = WildState.get(level);
        var biome = level.getBiome(new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z));
        if (kind == null && (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER))) return Optional.empty();
        WildType type = kind != null ? WildType.Registry.INSTANCE.all().get(kind) : WildType.Registry.INSTANCE.choose(biome, rnd.nextDouble(),
                t -> st.places().stream().noneMatch(p -> p.type().equals(t.id()) && Math.hypot(p.at().getX() - x, p.at().getZ() - z) < APART));
        Blueprint bp = type == null ? null : BlueprintLocator.load(type.blueprint()).orElse(null);
        if (bp == null) return Optional.empty();
        Rotation rot = Rotation.values()[rnd.nextInt(4)];
        int w = BlueprintPlacer.rotatedSizeX(bp, rot), d = BlueprintPlacer.rotatedSizeZ(bp, rot), top = level.getMinBuildHeight();
        for (int dz = -d / 2 - MARGIN; dz <= d / 2 + MARGIN; dz += 3) for (int dx = -w / 2 - MARGIN; dx <= w / 2 + MARGIN; dx += 3)
            top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz));
        BlockPos origin = new BlockPos(x - w / 2 - MARGIN, Math.min(level.getMaxBuildHeight() - 1, top + 1), z - d / 2 - MARGIN);
        HeightGrid grid = TerrainSampler.sample(level, origin, w + 2 * MARGIN, d + 2 * MARGIN, level.getMinBuildHeight() + 1);
        Footprint fp = new Footprint(MARGIN, MARGIN, MARGIN + w - 1, MARGIN + d - 1);
        if (TerrainFitter.heightSpan(grid, fp) > type.span()) return Optional.empty();
        List<Integer> heights = new ArrayList<>();
        int foreign = 0, wet = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < grid.depth(); dz++) for (int dx = 0; dx < grid.width(); dx++) {
            int h = grid.get(dx, dz);
            BlockState s = level.getBlockState(p.set(origin.getX() + dx, h, origin.getZ() + dz));
            if (!TerrainApplier.isNaturalSurface(s)) foreign++;
            if (!level.getFluidState(p.move(0, 1, 0)).isEmpty()) wet++;
            if (fp.contains(dx, dz)) heights.add(h);
        }
        if (foreign > 6 || wet > 4) return Optional.empty();
        heights.sort(Integer::compare);
        int y = heights.get(heights.size() / 2);
        boolean[] used = new boolean[grid.width() * grid.depth()];
        for (int bz = 0; bz < bp.sizeZ(); bz++) for (int bx = 0; bx < bp.sizeX(); bx++)
            for (int by = 0; by < Math.min(3, bp.sizeY()); by++) {
                String id = bp.blockId(bx, by, bz);
                if (id == null || id.startsWith("structurize:") || id.equals("minecraft:air")) continue;
                int[] r = BlueprintPlacer.rotate(bx, bz, bp, rot);
                used[(MARGIN + r[1]) * grid.width() + MARGIN + r[0]] = true;
            }
        long grain = rnd.nextLong();
        var plan = TerrainFitter.fitAround(grid, used, y, MARGIN - 1, i -> new Random(grain + i / grid.width() / 3 * 7919L + i % grid.width() / 3).nextDouble());
        BlockPos corner = new BlockPos(x - w / 2, y, z - d / 2);
        WildState.Place place = new WildState.Place(type.id(), new BlockPos(x, y + 1, z));
        long seed = rnd.nextLong();
        PlacementQueue.submit(level, PlacementQueue.sequence(List.of(
                io.github.iixtapout.rebuildrome.tomb.TombService.trees(origin, grid),
                PlacementQueue.terrain(origin, plan, Blocks.STONE.defaultBlockState()),
                PlacementQueue.blueprint(BlueprintPlacer.prepare(level, bp, corner, rot)),
                PlacementQueue.once("life in a small place", l -> life(l, type, corner, w, d, bp.sizeY(), new Random(seed))),
                SettlementBuilder.floatingLeavesCleanup(origin.atY(y), Math.max(grid.width(), grid.depth()), y - 2, y + 24),
                PlacementQueue.light(place.at(), Math.max(w, d) / 2 + 2))));
        st.add(place);
        RebuildRome.LOGGER.info("Small place ({}) at {}", type.id(), place.at().toShortString());
        return Optional.of(place);
    }

    /** What is in the chests, and the beasts that belong there. */
    private static void life(ServerLevel level, WildType type, BlockPos corner, int w, int d, int high, Random rnd) {
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(w - 1, high, d - 1)))
            if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c && level.getBlockState(p).is(Blocks.CHEST) && c.getLootTable() == null && c.isEmpty()) {
                c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "chests/wild")), rnd.nextLong());
                c.setChanged();
            }
        type.animals().forEach((id, many) -> BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(id)).ifPresent(kind -> {
            for (int n = 0; n < many; n++)
                for (int trial = 0; trial < 14; trial++) {
                    int x = corner.getX() + rnd.nextInt(w + 6) - 3, z = corner.getZ() + rnd.nextInt(d + 6) - 3, y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (Math.abs(y - corner.getY() - 1) > 1 || !level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() || !level.noCollision(kind.getSpawnAABB(x + 0.5, y, z + 0.5))) continue;
                    if (kind.create(level) instanceof Mob m) {
                        m.moveTo(x + 0.5, y, z + 0.5, rnd.nextFloat() * 360, 0);
                        m.finalizeSpawn(level, level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.STRUCTURE, null);
                        m.setPersistenceRequired();
                        level.addFreshEntity(m);
                    }
                    break;
                }
        }));
    }
}
