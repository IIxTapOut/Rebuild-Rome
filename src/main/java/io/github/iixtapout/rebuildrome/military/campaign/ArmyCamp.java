package io.github.iixtapout.rebuildrome.military.campaign;

import io.github.iixtapout.rebuildrome.core.Chunks;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The night camp of an army beside its road: commander's tent, tents of the men, fire, supplies and a ring of stakes, every
 * piece set on the ground as it lies. Remembers each changed block; when the army moves on, the place looks as before.
 */
public final class ArmyCamp {
    private ArmyCamp() {}

    private static final int RADIUS = 11, KEEP_AWAY = 95;

    /** A block of the camp and what was there before. */
    private record Change(BlockState before, BlockState after) {}

    public static final class Built {
        public final BlockPos center;
        private final Map<BlockPos, Change> changes;

        private Built(BlockPos center, Map<BlockPos, Change> changes) {
            this.center = center;
            this.changes = changes;
        }

        public int blocks() { return changes.size(); }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("center", center.asLong());
            Map<BlockState, Integer> ids = new HashMap<>();
            ListTag palette = new ListTag();
            long[] pos = new long[changes.size()];
            int[] states = new int[changes.size() * 2];
            int i = 0;
            for (var e : changes.entrySet()) {
                pos[i] = e.getKey().asLong();
                int k = 0;
                for (BlockState s : new BlockState[]{e.getValue().before, e.getValue().after})
                    states[2 * i + k++] = ids.computeIfAbsent(s, x -> { palette.add(NbtUtils.writeBlockState(x)); return palette.size() - 1; });
                i++;
            }
            t.put("palette", palette);
            t.putLongArray("pos", pos);
            t.putIntArray("states", states);
            return t;
        }

        public static Built load(CompoundTag t, HolderLookup.Provider registries) {
            var blocks = registries.lookupOrThrow(Registries.BLOCK);
            List<BlockState> palette = new ArrayList<>();
            for (Tag e : t.getList("palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) e));
            long[] pos = t.getLongArray("pos");
            int[] states = t.getIntArray("states");
            Map<BlockPos, Change> changes = new LinkedHashMap<>();
            for (int i = 0; i < pos.length; i++)
                changes.put(BlockPos.of(pos[i]), new Change(palette.get(states[2 * i]), palette.get(states[2 * i + 1])));
            return new Built(BlockPos.of(t.getLong("center")), changes);
        }
    }

    // ------------------------------------------------------------------ pitching

    /** Pitches the camp near the road point (x, z); {@code yaw} = direction of march. Empty if there is no suitable ground. */
    public static Optional<Built> pitch(ServerLevel level, String culture, int men, double x, double z, double yaw, int denarii) {
        BlockPos site = site(level, x, z, yaw);
        if (site == null) return Optional.empty();
        Map<BlockPos, Change> changes = new LinkedHashMap<>();
        // the open side of the camp looks to the road
        double toRoad = Math.toDegrees(Math.atan2(-(x - site.getX()), z - site.getZ()));
        Rotation rot = switch (Math.floorMod((int) Math.round(toRoad / 90), 4)) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;                                  // yaw 0 = south, where the tents open
        };
        piece(level, changes, site, rot, "fire", 0, 1, Rotation.NONE);
        BlockPos chest = piece(level, changes, site, rot, culture + "_command", 0, -6, Rotation.NONE);
        int[][] tents = {{-7, -1, 3}, {7, -1, 1}, {-7, 5, 3}, {7, 5, 1}, {-7, -7, 0}, {7, -7, 0}};
        int n = Math.min(tents.length, Math.max(2, (men + 3) / 4));
        for (int i = 0; i < n; i++)
            piece(level, changes, site, rot, culture + "_tent", tents[i][0], tents[i][1],
                    tents[i][2] == 3 ? Rotation.COUNTERCLOCKWISE_90 : tents[i][2] == 1 ? Rotation.CLOCKWISE_90 : Rotation.NONE);
        piece(level, changes, site, rot, "supplies", -3, 7, Rotation.NONE);
        stakes(level, changes, site, rot);
        if (chest != null) pay(level, chest, denarii);
        for (BlockPos p : List.copyOf(changes.keySet())) {             // grass dies under tents and stakes: remember it too
            BlockPos below = p.below();
            BlockState s = level.getBlockState(below);
            if (!changes.containsKey(below) && s.is(Blocks.GRASS_BLOCK)) changes.put(below, new Change(s, s));
        }
        return Optional.of(new Built(site, changes));
    }

    /** Flat dry ground beside the road, away from towns and colonies. */
    private static BlockPos site(ServerLevel level, double x, double z, double yaw) {
        BlockPos best = null;
        double bestScore = 5;
        for (int off : new int[]{17, -17, 23, -23, 30, -30}) for (int along : new int[]{0, 14, -14}) {
            double r = Math.toRadians(yaw), side = Math.toRadians(yaw + 90);
            int cx = (int) Math.floor(x - Math.sin(r) * along - Math.sin(side) * off), cz = (int) Math.floor(z + Math.cos(r) * along + Math.cos(side) * off);
            if (tooClose(level, cx, cz)) continue;
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE, trees = 0;
            boolean bad = false;
            List<Integer> hs = new ArrayList<>();
            for (int dx = -12; dx <= 12 && !bad; dx += 3) for (int dz = -12; dz <= 12; dz += 3) {      // not on a road, nor on what somebody has built
                if (!Chunks.readyAt(level, cx + dx, cz + dz)) { bad = true; break; }
                if (!io.github.iixtapout.rebuildrome.terrain.TerrainApplier.isNaturalSurface(level.getBlockState(new BlockPos(cx + dx, RoadService.realColumn(level, cx + dx, cz + dz)[0], cz + dz)))) { bad = true; break; }
            }
            for (int dx = -10; dx <= 10 && !bad; dx += 5) for (int dz = -10; dz <= 10; dz += 5) {
                if (!Chunks.readyAt(level, cx + dx, cz + dz)) { bad = true; break; }
                int[] col = RoadService.realColumn(level, cx + dx, cz + dz);
                if (col[1] != Integer.MIN_VALUE) { bad = true; break; }
                lo = Math.min(lo, col[0]);
                hi = Math.max(hi, col[0]);
                hs.add(col[0]);
                if (!level.getBlockState(new BlockPos(cx + dx, col[0] + 2, cz + dz)).isAir()) trees++;
            }
            if (bad) continue;
            double score = hi - lo + trees * 0.5 + Math.abs(off) * 0.02;
            if (score < bestScore) {
                bestScore = score;
                hs.sort(Integer::compare);
                best = new BlockPos(cx, hs.get(hs.size() / 2) + 1, cz);
            }
        }
        return best;
    }

    private static boolean tooClose(ServerLevel level, int x, int z) {
        for (var s : SettlementManager.get(level).all())
            if (Math.hypot(s.center().getX() - x, s.center().getZ() - z) < KEEP_AWAY) return true;
        for (BlockPos p : Integrations.colonies().colonyCenters(level)) if (Math.hypot(p.getX() - x, p.getZ() - z) < KEEP_AWAY) return true;
        return false;
    }

    private static int[] turn(int dx, int dz, Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> new int[]{-dz, dx};
            case CLOCKWISE_180 -> new int[]{-dx, -dz};
            case COUNTERCLOCKWISE_90 -> new int[]{dz, -dx};
            default -> new int[]{dx, dz};
        };
    }

    /** Sets one piece with its middle at (dx, dz) of the camp plan; returns the position of its first chest, or null if not built or none. */
    private static BlockPos piece(ServerLevel level, Map<BlockPos, Change> changes, BlockPos site, Rotation camp, String name, int dx, int dz, Rotation own) {
        Optional<Blueprint> bp = BlueprintLocator.load("rebuildrome/camp/" + name + ".blueprint");
        if (bp.isEmpty()) return null;
        Rotation rot = camp.getRotated(own);
        int[] c = turn(dx, dz, camp);
        int sx = BlueprintPlacer.rotatedSizeX(bp.get(), rot), sz = BlueprintPlacer.rotatedSizeZ(bp.get(), rot), sy = bp.get().sizeY();
        int x0 = site.getX() + c[0] - sx / 2, z0 = site.getZ() + c[1] - sz / 2;
        List<Integer> hs = new ArrayList<>();
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) hs.add(RoadService.realColumn(level, x0 + x, z0 + z)[0]);
        hs.sort(Integer::compare);
        int ground = hs.get(hs.size() / 2);
        if (hs.get(hs.size() - 1) - ground > 1 || ground - hs.get(0) > 1) return null;                              // too uneven for this tent
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < sy + 2; y++) for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++)
            if (y > 1 && !level.getBlockState(p.set(x0 + x, ground + y, z0 + z)).canBeReplaced()) return null;          // a tree in the way
        Map<BlockPos, BlockState> before = new LinkedHashMap<>();
        for (int y = 0; y < sy; y++) for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            BlockPos q = new BlockPos(x0 + x, ground + y, z0 + z);
            before.put(q, level.getBlockState(q));
        }
        BlueprintPlacer.place(level, bp.get(), new BlockPos(x0, ground, z0), rot);
        BlockPos chest = null;
        for (var e : before.entrySet()) {
            BlockState now = level.getBlockState(e.getKey());
            if (now != e.getValue()) record(changes, e.getKey(), e.getValue(), now);
            if (chest == null && now.is(Blocks.CHEST)) chest = e.getKey();
        }
        return chest;
    }

    private static void record(Map<BlockPos, Change> changes, BlockPos at, BlockState before, BlockState after) {
        Change old = changes.get(at);
        changes.put(at.immutable(), new Change(old == null ? before : old.before, after));
    }

    /** Ring of sharpened stakes with a gate to the road. */
    private static void stakes(ServerLevel level, Map<BlockPos, Change> changes, BlockPos site, Rotation camp) {
        for (int i = 0; i < 72; i++) {
            double a = Math.PI * 2 * i / 72;
            int dx = (int) Math.round(Math.cos(a) * RADIUS), dz = (int) Math.round(Math.sin(a) * RADIUS);
            if (dz > RADIUS - 2 && Math.abs(dx) < 3) continue;         // the gate
            int[] c = turn(dx, dz, camp);
            int x = site.getX() + c[0], z = site.getZ() + c[1], g = RoadService.realColumn(level, x, z)[0];
            if (Math.abs(g + 1 - site.getY()) > 3) continue;
            BlockPos p = new BlockPos(x, g + 1, z);
            if (changes.containsKey(p) || !level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()) continue;
            set(level, changes, p, Blocks.SPRUCE_LOG.defaultBlockState());
            if (i % 2 == 0 && level.getBlockState(p.above()).canBeReplaced()) set(level, changes, p.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
    }

    private static void set(ServerLevel level, Map<BlockPos, Change> changes, BlockPos p, BlockState s) {
        BlockState before = level.getBlockState(p);
        if (level.setBlock(p, s, Block.UPDATE_CLIENTS)) record(changes, p, before, s);
    }

    private static void pay(ServerLevel level, BlockPos chest, int denarii) {
        if (!(level.getBlockEntity(chest) instanceof ChestBlockEntity c)) return;
        c.setItem(11, new ItemStack(io.github.iixtapout.rebuildrome.core.RRRegistries.DENARIUS.get(), Math.min(64, denarii)));
        c.setItem(13, new ItemStack(net.minecraft.world.item.Items.BREAD, 8));
        c.setItem(15, new ItemStack(net.minecraft.world.item.Items.ARROW, 16));
    }

    // ------------------------------------------------------------------ leaving

    public static boolean loaded(ServerLevel level, Built b) {
        for (int dx : new int[]{-16, 16}) for (int dz : new int[]{-16, 16})
            if (!Chunks.readyAt(level, b.center.getX() + dx, b.center.getZ() + dz)) return false;
        return true;
    }

    /** Puts the ground back as it was – except where somebody has built or broken something meanwhile. */
    public static void strike(ServerLevel level, Built b) {
        List<Map.Entry<BlockPos, Change>> all = new ArrayList<>(b.changes.entrySet());
        for (int i = all.size() - 1; i >= 0; i--) {                    // from the top, so nothing pops off
            BlockPos p = all.get(i).getKey();
            Change c = all.get(i).getValue();
            BlockState now = level.getBlockState(p);
            if (now == c.before || !now.is(c.after.getBlock()) && !(c.before.is(Blocks.GRASS_BLOCK) && now.is(Blocks.DIRT))) continue;
            if (level.getBlockEntity(p) instanceof Container box) box.clearContent();
            level.setBlock(p, c.before, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** Where man {@code i} spends the night: sentries at the stakes, the others round the fire and before the tents. */
    static BlockPos post(ServerLevel level, BlockPos center, int i) {
        double a = i < 4 ? Math.PI / 4 + i * Math.PI / 2 : i * 2.4, r = i < 4 ? 8.5 : i < 12 ? 3.4 : 5.4;
        int x = center.getX() + (int) Math.round(Math.cos(a) * r), z = center.getZ() + (int) Math.round(Math.sin(a) * r);
        return new BlockPos(x, RoadService.realColumn(level, x, z)[0] + 1, z);
    }
}
