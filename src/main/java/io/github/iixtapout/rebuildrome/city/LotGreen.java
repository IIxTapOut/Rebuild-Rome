package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.road.RoadBuilder;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.town.TownState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

/**
 * What grows on the building land of a town until somebody builds there: orchards, vegetable plots, vineyards, meadows and paddocks. All of it keeps
 * within its lot, crowns included, so that it can be cleared to the last leaf when the builders come (Finn, 27.12.).
 */
public final class LotGreen {
    private LotGreen() {}

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE, HIGH = 14;

    /** Every few seconds: a few lots that are still free, as long as their land is loaded. */
    public static void tend(ServerLevel level, CityState.City c) {
        if (c.foreign() || c.working || !c.started || c.opened < 0) return;
        int n = 0;
        for (int i = 0; i < c.plan.lots.size() && n < 3; i++) {
            Lot l = c.plan.lots.get(i);
            if (l.tier() > c.opened && !shaped(c, l) || c.lot(i) != CityState.Lot.OPEN || c.green.contains(i) || c.bare.contains(i)) continue;
            Rect r = l.rect();
            if (!Chunks.ready(level, c.x0 + r.minX(), c.z0 + r.minZ(), c.x0 + r.maxX(), c.z0 + r.maxZ())) continue;
            var b = CityCatalog.INSTANCE.buildings();
            if (!b.isDone() || b.join().get(l.wish().id()) == null || b.join().get(l.wish().id()).entry().laid()) { c.bare.add(i); continue; }
            if (!plant(level, c, i)) c.bare.add(i);                           // somebody uses it already
            n++;
        }
    }

    /** Land for a later ring that lies among streets already and has been levelled with them. */
    private static boolean shaped(CityState.City c, Lot l) {
        if (c.laid == null) return false;
        for (int z = l.rect().minZ(); z <= l.rect().maxZ(); z++) for (int x = l.rect().minX(); x <= l.rect().maxX(); x++) if (c.laid[z * c.plan.w + x] != l.level()) return false;
        return true;
    }

    /** A new ring is laid out: its lots start from bare ground. */
    static void clearRings(ServerLevel level, CityState.City c, int from, int to) {
        for (int i : List.copyOf(c.green)) if (c.plan.lots.get(i).tier() > from && c.plan.lots.get(i).tier() <= to) clear(level, c, i);
        c.bare.clear();
    }

    /** Plants one lot; false if its ground is not free. */
    public static boolean plant(ServerLevel level, CityState.City c, int i) {
        Lot l = c.plan.lots.get(i);
        Rect r = new Rect(c.x0 + l.rect().minX() + 1, c.z0 + l.rect().minZ() + 1, c.x0 + l.rect().maxX() - 1, c.z0 + l.rect().maxZ() - 1);
        if (r.sizeX() < 4 || r.sizeZ() < 4 || !free(level, r, l.level())) return false;
        new Work(level, r, l.level(), l.side(), new Random(c.x0 * 31L + c.z0 * 17L + i * 7919L)).plant();
        c.green.add(i);
        CityState.get(level).setDirty();
        return true;
    }

    private static boolean free(ServerLevel level, Rect r, int y) { return obstacle(level, r, y) == null; }

    /** The first thing in the way of a garden, null if the lot is free. */
    private static BlockPos obstacle(ServerLevel level, Rect r, int y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (!s.blocksMotion() || !RoadBuilder.natural(s)) return p;
            for (int k = 1; k <= 6; k++) if (!level.getBlockState(p.setY(y + k)).canBeReplaced()) return p;
        }
        return null;
    }

    /** For the test console. */
    public static String describe(ServerLevel level, CityState.City c, int i) {
        Lot l = c.plan.lots.get(i);
        BlockPos p = obstacle(level, new Rect(c.x0 + l.rect().minX() + 1, c.z0 + l.rect().minZ() + 1, c.x0 + l.rect().maxX() - 1, c.z0 + l.rect().maxZ() - 1), l.level());
        return (c.green.contains(i) ? "planted" : c.bare.contains(i) ? "bare" : "-") + (p == null ? "" : ", " + level.getBlockState(p).getBlock() + " at " + p.toShortString());
    }

    /** The builders come: everything that grows on the lots under this house goes. */
    public static void clearFor(ServerLevel level, TownState.Town t, TownState.House h) {
        CityState.City c = CityState.get(level).of(t.id);
        if (c == null || c.green.isEmpty()) return;
        for (int i : List.copyOf(c.green)) {
            Rect r = c.plan.lots.get(i).rect();
            if (h.low.getX() > c.x0 + r.maxX() || h.high.getX() < c.x0 + r.minX() || h.low.getZ() > c.z0 + r.maxZ() || h.high.getZ() < c.z0 + r.minZ()) continue;
            clear(level, c, i);
        }
    }

    static void clear(ServerLevel level, CityState.City c, int i) {
        Lot l = c.plan.lots.get(i);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int z = c.z0 + l.rect().minZ(); z <= c.z0 + l.rect().maxZ(); z++) for (int x = c.x0 + l.rect().minX(); x <= c.x0 + l.rect().maxX(); x++) {
            for (int y = l.level() + HIGH; y > l.level(); y--) if (ours(level.getBlockState(p.set(x, y, z)))) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
            BlockState s = level.getBlockState(p.set(x, l.level(), z));
            if (s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.COARSE_DIRT)) level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), FLAGS);
        }
        c.green.remove(i);
        CityState.get(level).setDirty();
    }

    private static boolean ours(BlockState s) {
        if (s.isAir()) return false;
        return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.FENCES) || s.is(BlockTags.FENCE_GATES) || s.getBlock() instanceof CropBlock || s.is(Blocks.HAY_BLOCK) || s.is(Blocks.WATER_CAULDRON)
                || s.is(Blocks.CAULDRON) || s.is(Blocks.COMPOSTER) || s.is(Blocks.SNOW) || s.canBeReplaced() || RoadBuilder.natural(s) && !s.blocksMotion();
    }

    /** One lot; coordinates of the world. */
    private static final class Work {
        final ServerLevel level;
        final Rect r;
        final int y, side;
        final Random rnd;
        final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

        Work(ServerLevel level, Rect r, int y, int side, Random rnd) { this.level = level; this.r = r; this.y = y; this.side = side; this.rnd = rnd; }

        void plant() {
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {            // mud, sand and gravel make way for soil
                set(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
                for (int k = 1; k <= 6; k++) if (!level.getBlockState(p.set(x, y + k, z)).isAir()) set(x, k, z, Blocks.AIR.defaultBlockState());
            }
            int least = Math.min(r.sizeX(), r.sizeZ());
            int kind = least < 8 ? rnd.nextInt(3) : rnd.nextInt(6);
            switch (kind) {
                case 0 -> vegetables();
                case 1 -> vineyard();
                case 2 -> meadow(true);
                case 3 -> paddock();
                default -> orchard();
            }
        }

        private void set(int x, int dy, int z, BlockState s) { level.setBlock(p.set(x, y + dy, z), s, FLAGS); }

        private boolean rim(int x, int z) { return x == r.minX() || x == r.maxX() || z == r.minZ() || z == r.maxZ(); }

        private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.DANDELION, Blocks.AZURE_BLUET};

        /** Grass and flowers in drifts. */
        private void meadow(boolean trees) {
            double a = rnd.nextDouble() * 6.3, b = rnd.nextDouble() * 6.3;
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
                double drift = Math.sin(x * 0.55 + a) + Math.sin(z * 0.48 + b) + Math.sin((x + z) * 0.33 + a);
                if (rnd.nextDouble() > 0.55 + 0.13 * drift) continue;
                int k = (int) ((Math.sin(x * 0.27 + b) + Math.sin(z * 0.31 + a) + 2) / 4 * FLOWERS.length);
                set(x, 1, z, rnd.nextInt(5) < 2 ? FLOWERS[Math.min(FLOWERS.length - 1, k)].defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState());
            }
            if (trees && Math.min(r.sizeX(), r.sizeZ()) >= 9) tree(r.minX() + 3 + rnd.nextInt(r.sizeX() - 6), r.minZ() + 3 + rnd.nextInt(r.sizeZ() - 6), rnd.nextInt(3));
        }

        /** Rows of fruit or olive trees over mown grass. */
        private void orchard() {
            int kind = rnd.nextInt(3), nx = Math.max(1, (r.sizeX() - 1) / 6), nz = Math.max(1, (r.sizeZ() - 1) / 6);
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) if (rnd.nextInt(6) == 0) set(x, 1, z, rnd.nextInt(4) == 0 ? Blocks.DANDELION.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState());
            for (int b = 0; b < nz; b++) for (int a = 0; a < nx; a++)
                tree(r.minX() + 3 + (nx == 1 ? (r.sizeX() - 6) / 2 : a * (r.sizeX() - 7) / (nx - 1)), r.minZ() + 3 + (nz == 1 ? (r.sizeZ() - 6) / 2 : b * (r.sizeZ() - 7) / (nz - 1)), kind);
        }

        /** Beds of wheat, carrots, beets and cabbages between narrow paths. */
        private void vegetables() {
            boolean along = r.sizeX() >= r.sizeZ();
            BlockState[] crops = {crop(Blocks.WHEAT, 7), crop(Blocks.CARROTS, 7), crop(Blocks.POTATOES, 7), crop(Blocks.BEETROOTS, 3)};
            int first = rnd.nextInt(crops.length);
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
                int across = along ? z - r.minZ() : x - r.minX(), down = along ? x - r.minX() : z - r.minZ(), n = along ? r.sizeX() : r.sizeZ();
                boolean way = across % 4 == 3 || down == n / 2;
                if (way) { set(x, 0, z, Blocks.DIRT_PATH.defaultBlockState()); set(x, 1, z, Blocks.AIR.defaultBlockState()); continue; }
                set(x, 0, z, Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
                set(x, 1, z, crops[(first + across / 4 + (down > n / 2 ? 2 : 0)) % crops.length]);
            }
        }

        private static BlockState crop(Block b, int age) { return ((CropBlock) b).getStateForAge(age); }

        /** Rows of vines on stakes. */
        private void vineyard() {
            boolean along = r.sizeX() >= r.sizeZ();
            BlockState leaf = leaf(Blocks.OAK_LEAVES), grapes = leaf(Blocks.FLOWERING_AZALEA_LEAVES);
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
                int across = along ? z - r.minZ() : x - r.minX(), down = along ? x - r.minX() : z - r.minZ();
                if (across % 3 != 1) { if (rnd.nextInt(7) == 0) set(x, 1, z, Blocks.SHORT_GRASS.defaultBlockState()); continue; }
                set(x, 0, z, Blocks.COARSE_DIRT.defaultBlockState());
                if (down % 4 == 0) { set(x, 1, z, Blocks.SPRUCE_FENCE.defaultBlockState()); set(x, 2, z, leaf); }
                else if (down % 4 != 2 || rnd.nextInt(3) > 0) set(x, 1, z, rnd.nextInt(5) == 0 ? grapes : leaf);
            }
        }

        /** A fenced pasture with a gate towards the street, hay and a trough. */
        private void paddock() {
            meadow(false);
            int gx = r.centerX(), gz = r.centerZ();
            switch (side) { case 0 -> gz = r.minZ(); case 1 -> gx = r.maxX(); case 2 -> gz = r.maxZ(); default -> gx = r.minX(); }
            for (int z = r.minZ(); z <= r.maxZ(); z++) for (int x = r.minX(); x <= r.maxX(); x++) {
                if (!rim(x, z)) continue;
                boolean corner = (x == r.minX() || x == r.maxX()) && (z == r.minZ() || z == r.maxZ()), ns = !corner && (x == r.minX() || x == r.maxX()), we = !corner && !ns;
                if (x == gx && z == gz) { set(x, 1, z, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, ns ? Direction.EAST : Direction.SOUTH)); continue; }
                var f = net.minecraft.world.level.block.CrossCollisionBlock.NORTH;
                set(x, 1, z, Blocks.OAK_FENCE.defaultBlockState().setValue(f, ns || corner && z == r.maxZ()).setValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH, ns || corner && z == r.minZ())
                        .setValue(net.minecraft.world.level.block.CrossCollisionBlock.EAST, we || corner && x == r.minX()).setValue(net.minecraft.world.level.block.CrossCollisionBlock.WEST, we || corner && x == r.maxX()));
            }
            int hx = r.minX() + 2, hz = r.minZ() + 2;
            set(hx, 1, hz, Blocks.HAY_BLOCK.defaultBlockState());
            set(hx + 1, 1, hz, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            set(hx, 2, hz, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            set(r.maxX() - 2, 1, r.maxZ() - 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            if (Math.min(r.sizeX(), r.sizeZ()) >= 12) tree(r.maxX() - 3, r.minZ() + 3, 0);
        }

        private static BlockState leaf(Block b) { return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true); }

        private static Block of(String id, Block otherwise) { return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("natures_spirit", id)).orElse(otherwise); }

        /** A small tree whose crown reaches two blocks to each side. @param kind olive, apple in blossom, oak */
        private void tree(int x, int z, int kind) {
            BlockState log = (kind == 0 ? of("olive_log", Blocks.OAK_LOG) : Blocks.OAK_LOG).defaultBlockState(), one = leaf(kind == 0 ? of("olive_leaves", Blocks.OAK_LEAVES) : Blocks.OAK_LEAVES), two = kind == 1 ? leaf(Blocks.FLOWERING_AZALEA_LEAVES) : one;
            int h = 3 + rnd.nextInt(2);
            set(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
            for (int k = 1; k <= h; k++) set(x, k, z, log);
            for (int dy = -1; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                double far = (dx * dx + dz * dz) / 5.4 + (dy - 0.4) * (dy - 0.4) / 2.6;
                if (far > 1 || far > 0.75 && rnd.nextInt(3) == 0 || x + dx < r.minX() || x + dx > r.maxX() || z + dz < r.minZ() || z + dz > r.maxZ()) continue;
                if (level.getBlockState(p.set(x + dx, y + h + dy, z + dz)).isAir()) level.setBlock(p, rnd.nextInt(3) == 0 ? two : one, FLAGS);
            }
        }
    }
}
