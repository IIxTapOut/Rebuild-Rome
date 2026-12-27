package io.github.iixtapout.rebuildrome.settlement.build;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Places a {@link Blueprint} instantly (later: spread over ticks / visible construction via PlacementQueue).
 *
 * Rules for AI settlements:
 * - structurize:blocksubstitution / blockfluidsubstitution → keep whatever terrain is there
 * - structurize:blocksolidsubstitution → solid ground if the spot is empty (foundations)
 * - minecolonies hut blocks → replaced, so no colonies are created by AI buildings
 * - blocks of mods that are not installed → air (logged once)
 */
public final class BlueprintPlacer {

    public record Result(int placed, int skipped, BlockPos origin, int sizeX, int sizeZ) {}

    private BlueprintPlacer() {}

    /**
     * Places the whole blueprint immediately.
     * @param groundAnchor world position of the blueprint's ground level at its minimal x/z corner
     *                     (after rotation), i.e. the terrain floor the building stands on.
     */
    public static Result place(ServerLevel level, Blueprint bp, BlockPos groundAnchor, Rotation rotation) {
        Placement p = prepare(level, bp, groundAnchor, rotation);
        while (!p.step(level, Integer.MAX_VALUE)) { /* until done */ }
        return p.result();
    }

    /** Shelves of the workshops, drawn for a mod this one no longer needs. */
    private static final String RACK = "minecolonies:blockminecoloniesrack";

    /** Prepares a placement that can be executed in small steps (bottom layer first, tile entities last). */
    public static Placement prepare(ServerLevel level, Blueprint bp, BlockPos groundAnchor, Rotation rotation) {
        var blockLookup = level.holderLookup(Registries.BLOCK);
        List<BlockState> states = new ArrayList<>(bp.palette().size());
        List<Kind> kinds = new ArrayList<>(bp.palette().size());
        for (CompoundTag entry : bp.palette()) {
            String id = entry.getString("Name");
            Kind kind = classify(id);
            kinds.add(kind);
            BlockState s = id.equals(RACK) ? Blocks.BARREL.defaultBlockState() : kind == Kind.NORMAL ? NbtUtils.readBlockState(blockLookup, entry) : Blocks.AIR.defaultBlockState();
            if (kind == Kind.NORMAL && s.isAir() && !id.endsWith(":air")) {
                RebuildRome.LOGGER.debug("Unknown block {} in {}", id, bp.name());
            }
            states.add(s.rotate(rotation));
        }
        // Tag-substitution markers carry their real block in the tile entity ("replacement.b").
        java.util.Map<Long, BlockState> tagReplacements = new java.util.HashMap<>();
        for (CompoundTag te : bp.tileEntities()) {
            if (!"structurize:tagsubstitution".equals(te.getString("id"))) continue;
            BlockState rep = Blocks.AIR.defaultBlockState();
            if (te.getCompound("replacement").contains("b")) {
                rep = NbtUtils.readBlockState(blockLookup, te.getCompound("replacement").getCompound("b")).rotate(rotation);
            }
            tagReplacements.put(BlockPos.asLong(te.getShort("x"), te.getShort("y"), te.getShort("z")), rep);
        }
        return new Placement(bp, groundAnchor.below(bp.groundLevel()), rotation, states, kinds, tagReplacements);
    }

    /** Step-wise placement state. */
    public static final class Placement {
        private final Blueprint bp;
        private final BlockPos origin;
        private final Rotation rotation;
        private final List<BlockState> states;
        private final List<Kind> kinds;
        private final java.util.Map<Long, BlockState> tagReplacements;
        private final int total;
        private int cursor;
        private int placed, skipped;
        private boolean done;
        /** Block entities by cell, for {@link #lay}. */
        private java.util.Map<Integer, CompoundTag> tiles;

        private Placement(Blueprint bp, BlockPos origin, Rotation rotation, List<BlockState> states, List<Kind> kinds,
                          java.util.Map<Long, BlockState> tagReplacements) {
            this.tagReplacements = tagReplacements;
            this.bp = bp;
            this.origin = origin;
            this.rotation = rotation;
            this.states = states;
            this.kinds = kinds;
            this.total = bp.sizeX() * bp.sizeY() * bp.sizeZ();
        }

        /** How much of the building stands already {@code dy} blocks higher than planned: share of its blocks that are there (0..1). */
        public double likeness(ServerLevel level, int dy) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int sx = bp.sizeX(), sz = bp.sizeZ(), all = 0, there = 0;
            for (int i = 0; i < total; i++) {
                int idx = bp.paletteIndex(i % sx, i / (sx * sz), i / sx % sz);
                BlockState s = states.get(idx);
                if (kinds.get(idx) != Kind.NORMAL || s.isAir() || s.is(net.minecraft.tags.BlockTags.DIRT)) continue;      // the ground looks like that anyway
                int[] r = rotate(i % sx, i / sx % sz, bp, rotation);
                all++;
                if (level.getBlockState(pos.set(origin.getX() + r[0], origin.getY() + i / (sx * sz) + dy, origin.getZ() + r[1])).is(s.getBlock())) there++;
            }
            return all == 0 ? 0 : there / (double) all;
        }

        /** World position of blueprint (0,0,0) after rotation. */
        public BlockPos origin() { return origin; }

        /** Places up to {@code budget} positions. Returns true when finished (incl. tile entities). */
        public boolean step(ServerLevel level, int budget) {
            if (done) return true;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int sx = bp.sizeX(), sz = bp.sizeZ();
            int end = (int) Math.min((long) cursor + budget, total);
            for (; cursor < end; cursor++) {
                int x = cursor % sx, z = (cursor / sx) % sz, y = cursor / (sx * sz);
                int idx = bp.paletteIndex(x, y, z);
                int[] r = rotate(x, z, bp, rotation);
                pos.set(origin.getX() + r[0], origin.getY() + y, origin.getZ() + r[1]);
                switch (kinds.get(idx)) {
                    case KEEP -> skipped++;
                    case SOLID -> {
                        if (!level.getBlockState(pos).blocksMotion()) {
                            level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                            placed++;
                        }
                    }
                    case HUT -> {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        skipped++;
                    }
                    case TAG -> {
                        level.setBlock(pos, tagReplacements.getOrDefault(BlockPos.asLong(x, y, z), Blocks.AIR.defaultBlockState()),
                                Block.UPDATE_CLIENTS);
                        placed++;
                    }
                    case NORMAL -> {
                        BlockState s = states.get(idx);
                        level.setBlock(pos, s, Block.UPDATE_CLIENTS);
                        placed++;
                        // sand over a cave or cellar would drop into it one day and leave a hole in the floor
                        if (s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock && net.minecraft.world.level.block.FallingBlock.isFree(level.getBlockState(pos.move(0, -1, 0))))
                            level.setBlock(pos, (s.is(net.minecraft.tags.BlockTags.SAND) ? Blocks.SANDSTONE : Blocks.COBBLESTONE).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            if (cursor >= total) {
                placeTileEntities(level);
                done = true;
            }
            return done;
        }

        /** Goes on until {@code blocks} blocks were changed (what stands there already is passed over), at least a few cells; returns the last one, null if none. */
        public BlockPos lay(ServerLevel level, int blocks) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            BlockPos last = null;
            int sx = bp.sizeX(), sz = bp.sizeZ(), looked = 0;
            if (tiles == null) {
                tiles = new java.util.HashMap<>();
                for (CompoundTag te : bp.tileEntities()) tiles.put((te.getShort("y") * sz + te.getShort("z")) * sx + te.getShort("x"), te);
            }
            for (int n = 0; n < blocks && !done && looked < 60000; looked++) {
                int[] r = rotate(cursor % sx, cursor / sx % sz, bp, rotation);
                pos.set(origin.getX() + r[0], origin.getY() + cursor / (sx * sz), origin.getZ() + r[1]);
                BlockState was = level.getBlockState(pos);
                CompoundTag tile = tiles.get(cursor);
                step(level, 1);
                BlockState is = level.getBlockState(pos);
                if (tile != null) placeTileEntity(level, tile);           // at once, or roofs would show their bare form while they rise
                if (was == is || is.isAir()) continue;
                n++;
                last = pos.immutable();
            }
            return last;
        }

        /** Where one goes on after the game was left. */
        public int cursor() { return cursor; }

        public void seek(int at) { cursor = Math.clamp(at, 0, total); }

        /** Share of the cells passed. */
        public double share() { return total == 0 ? 1 : cursor / (double) total; }

        private void placeTileEntities(ServerLevel level) {
            for (CompoundTag te : bp.tileEntities()) placeTileEntity(level, te);
        }

        private void placeTileEntity(ServerLevel level, CompoundTag te) {
            String id = te.getString("id");
            if (id.startsWith("minecolonies:") || id.equals("structurize:tagsubstitution")) return;
            int[] r = rotate(te.getShort("x"), te.getShort("z"), bp, rotation);
            BlockPos tp = new BlockPos(origin.getX() + r[0], origin.getY() + te.getShort("y"), origin.getZ() + r[1]);
            BlockEntity be = level.getBlockEntity(tp);
            if (be == null) return;
            CompoundTag copy = te.copy();
            copy.putInt("x", tp.getX());
            copy.putInt("y", tp.getY());
            copy.putInt("z", tp.getZ());
            be.loadWithComponents(copy, level.registryAccess());
            be.setChanged();
            level.sendBlockUpdated(tp, be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
        }

        public boolean isDone() { return done; }

        public Result result() {
            return new Result(placed, skipped, origin, rotatedSizeX(bp, rotation), rotatedSizeZ(bp, rotation));
        }
    }

    public static int rotatedSizeX(Blueprint bp, Rotation r) {
        return (r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90) ? bp.sizeZ() : bp.sizeX();
    }

    public static int rotatedSizeZ(Blueprint bp, Rotation r) {
        return (r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90) ? bp.sizeX() : bp.sizeZ();
    }

    /** Rotates a relative x/z so the result stays inside [0, rotatedSize). */
    public static int[] rotate(int x, int z, Blueprint bp, Rotation r) {
        return switch (r) {
            case NONE -> new int[]{x, z};
            case CLOCKWISE_90 -> new int[]{bp.sizeZ() - 1 - z, x};
            case CLOCKWISE_180 -> new int[]{bp.sizeX() - 1 - x, bp.sizeZ() - 1 - z};
            case COUNTERCLOCKWISE_90 -> new int[]{z, bp.sizeX() - 1 - x};
        };
    }

    public enum Kind { NORMAL, KEEP, SOLID, HUT, TAG }

    public static Kind classify(String id) {
        return switch (id) {
            case "structurize:blocksubstitution", "structurize:blockfluidsubstitution" -> Kind.KEEP;
            case "structurize:blocksolidsubstitution" -> Kind.SOLID;
            case "structurize:blocktagsubstitution" -> Kind.TAG; // anchor/tag marker, optionally carries a replacement block
            default -> id.startsWith("minecolonies:blockhut") ? Kind.HUT : Kind.NORMAL;
        };
    }
}
