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
     * @param groundAnchor world position of the blueprint's ground level at its minimal x/z corner
     *                     (after rotation), i.e. the terrain floor the building stands on.
     */
    public static Result place(ServerLevel level, Blueprint bp, BlockPos groundAnchor, Rotation rotation) {
        var blockLookup = level.holderLookup(Registries.BLOCK);
        List<BlockState> states = new ArrayList<>(bp.palette().size());
        List<Kind> kinds = new ArrayList<>(bp.palette().size());
        for (CompoundTag entry : bp.palette()) {
            String id = entry.getString("Name");
            Kind kind = classify(id);
            kinds.add(kind);
            BlockState s = kind == Kind.NORMAL ? NbtUtils.readBlockState(blockLookup, entry) : Blocks.AIR.defaultBlockState();
            if (kind == Kind.NORMAL && s.isAir() && !id.endsWith(":air")) {
                RebuildRome.LOGGER.debug("Unknown block {} in {}", id, bp.name());
            }
            states.add(s.rotate(rotation));
        }

        int rx = rotatedSizeX(bp, rotation), rz = rotatedSizeZ(bp, rotation);
        BlockPos origin = groundAnchor.below(bp.groundLevel());
        int placed = 0, skipped = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int y = 0; y < bp.sizeY(); y++) {
            for (int z = 0; z < bp.sizeZ(); z++) {
                for (int x = 0; x < bp.sizeX(); x++) {
                    int idx = bp.paletteIndex(x, y, z);
                    Kind kind = kinds.get(idx);
                    int[] r = rotate(x, z, bp, rotation);
                    pos.set(origin.getX() + r[0], origin.getY() + y, origin.getZ() + r[1]);
                    switch (kind) {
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
                        case NORMAL -> {
                            level.setBlock(pos, states.get(idx), Block.UPDATE_CLIENTS);
                            placed++;
                        }
                    }
                }
            }
        }

        // Tile entities (Domum Ornamentum textures, chests, signs, ...).
        for (CompoundTag te : bp.tileEntities()) {
            String id = te.getString("id");
            if (id.startsWith("minecolonies:")) continue;
            int[] r = rotate(te.getShort("x"), te.getShort("z"), bp, rotation);
            BlockPos tp = new BlockPos(origin.getX() + r[0], origin.getY() + te.getShort("y"), origin.getZ() + r[1]);
            BlockEntity be = level.getBlockEntity(tp);
            if (be != null) {
                CompoundTag copy = te.copy();
                copy.putInt("x", tp.getX());
                copy.putInt("y", tp.getY());
                copy.putInt("z", tp.getZ());
                be.loadWithComponents(copy, level.registryAccess());
                be.setChanged();
                level.sendBlockUpdated(tp, be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return new Result(placed, skipped, origin, rx, rz);
    }

    public static int rotatedSizeX(Blueprint bp, Rotation r) {
        return (r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90) ? bp.sizeZ() : bp.sizeX();
    }

    public static int rotatedSizeZ(Blueprint bp, Rotation r) {
        return (r == Rotation.CLOCKWISE_90 || r == Rotation.COUNTERCLOCKWISE_90) ? bp.sizeX() : bp.sizeZ();
    }

    /** Rotates a relative x/z so the result stays inside [0, rotatedSize). */
    static int[] rotate(int x, int z, Blueprint bp, Rotation r) {
        return switch (r) {
            case NONE -> new int[]{x, z};
            case CLOCKWISE_90 -> new int[]{bp.sizeZ() - 1 - z, x};
            case CLOCKWISE_180 -> new int[]{bp.sizeX() - 1 - x, bp.sizeZ() - 1 - z};
            case COUNTERCLOCKWISE_90 -> new int[]{z, bp.sizeX() - 1 - x};
        };
    }

    enum Kind { NORMAL, KEEP, SOLID, HUT }

    static Kind classify(String id) {
        return switch (id) {
            case "structurize:blocksubstitution", "structurize:blockfluidsubstitution" -> Kind.KEEP;
            case "structurize:blocksolidsubstitution" -> Kind.SOLID;
            default -> id.startsWith("minecolonies:blockhut") ? Kind.HUT : Kind.NORMAL;
        };
    }
}
