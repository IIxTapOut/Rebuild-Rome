package io.github.iixtapout.rebuildrome.road;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Lays one cell of a road into the world. Only natural blocks are changed (terrain, plants, trees, water):
 * anything built by players, MineColonies or settlements stops the cell, so a road never damages buildings and
 * existing streets simply stay where two roads meet.
 */
public final class RoadBuilder {
    private RoadBuilder() {}

    private static final int FLAGS = Block.UPDATE_CLIENTS;
    private static final int CLEAR_ABOVE = 5, CUT_ABOVE = 8, MAX_FILL = 28;

    /**
     * @param cell {x, z, heightHalf, part, pointIndex, bridge} as made by {@link RoadRules#cells}
     * @return number of block edits (0 if the cell was skipped)
     */
    public static int build(ServerLevel level, RoadStyle style, long salt, int[] cell) {
        int x = cell[0], z = cell[1], h = cell[2], part = cell[3], k = cell[4];
        boolean bridge = cell[5] == 1;
        int y = Math.floorDiv(h, 2);
        boolean slab = (h & 1) == 1;
        long seed = (x * 3129871L) ^ (z * 116129781L) ^ salt;
        int r = (int) ((seed ^ (seed >>> 17)) & 0x7FFFFFFF);
        return switch (part) {
            case RoadRules.BANK -> bank(level, x, z, y);
            case RoadRules.MILESTONE -> milestone(level, style, x, z, y);
            case RoadRules.PARAPET -> parapet(level, style, x, y, z, k);
            default -> bridge ? deck(level, style, part, x, y, z, k, r) : surface(level, style, part, x, y, z, slab, r);
        };
    }

    // ------------------------------------------------------------------ parts

    private static int surface(ServerLevel level, RoadStyle style, int part, int x, int y, int z, boolean slab, int r) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        for (int dy = 0; dy <= CLEAR_ABOVE; dy++) {
            p.setY(y + dy);
            if (!natural(level.getBlockState(p))) return 0;   // a building or another road: leave the column alone
        }
        int edits = 0;
        edits += fillBelow(level, x, y, z, part == RoadRules.SHOULDER ? Blocks.DIRT : style.filler());
        Block top = switch (part) {
            case RoadRules.PAVE -> pick(style.paveBlocks(), r);
            case RoadRules.CURB -> pick(style.curbBlocks(), r);
            default -> pick(style.shoulderBlocks(), r);
        };
        p.setY(y);
        level.setBlock(p, top.defaultBlockState(), FLAGS);
        edits++;
        int clearFrom = y + 1;
        if (slab) {
            Block[] slabs = part == RoadRules.PAVE ? style.paveSlabs() : part == RoadRules.CURB ? style.curbSlabs() : new Block[0];
            if (slabs.length > 0) {
                p.setY(y + 1);
                level.setBlock(p, pick(slabs, r >>> 3).defaultBlockState(), FLAGS);
                edits++;
                clearFrom = y + 2;
            }
        }
        edits += clearAbove(level, x, clearFrom, z, y + CUT_ABOVE);
        if (top == Blocks.DIRT_PATH || top == Blocks.GRASS_BLOCK) {
            p.setY(y + 1);
            if (!level.getBlockState(p).isAir() && clearFrom == y + 1) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        return edits;
    }

    private static int bank(ServerLevel level, int x, int z, int y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        if (!natural(level.getBlockState(p))) return 0;
        int edits = fillBelow(level, x, y, z, Blocks.DIRT);
        BlockState here = level.getBlockState(p);
        if (here.isAir() || here.canBeReplaced() || here.is(BlockTags.DIRT) || !here.getFluidState().isEmpty()) {
            level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), FLAGS);
            edits++;
        }
        edits += clearAbove(level, x, y + 1, z, y + CUT_ABOVE);
        return edits;
    }

    private static int deck(ServerLevel level, RoadStyle style, int part, int x, int y, int z, int k, int r) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        if (!natural(level.getBlockState(p))) return 0;
        int edits = 0;
        Block top = part == RoadRules.PAVE && style.curb() > style.pave() ? pick(style.paveBlocks(), r) : style.deck();
        level.setBlock(p, top.defaultBlockState(), FLAGS);
        edits++;
        edits += understructure(level, style, x, y, z, k);
        edits += clearAbove(level, x, y + 1, z, y + CLEAR_ABOVE);
        return edits;
    }

    private static int parapet(ServerLevel level, RoadStyle style, int x, int y, int z, int k) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        if (!natural(level.getBlockState(p))) return 0;
        level.setBlock(p, style.deck().defaultBlockState(), FLAGS);
        p.setY(y + 1);
        if (natural(level.getBlockState(p))) {
            BlockState wall = style.parapet().defaultBlockState();
            level.setBlock(p, wall, FLAGS);
        }
        int edits = 2 + understructure(level, style, x, y, z, k);
        edits += clearAbove(level, x, y + 2, z, y + CLEAR_ABOVE);
        return edits;
    }

    /** Pillars every 8 points (2 thick), arch haunches beside them; the rest of the span stays open. */
    private static int understructure(ServerLevel level, RoadStyle style, int x, int y, int z, int k) {
        int m = Math.floorMod(k, 8);
        if (m == 0 || m == 1) return fillBelow(level, x, y, z, style.pillar());
        if (m == 2 || m == 7) {
            BlockPos below = new BlockPos(x, y - 1, z);
            if (natural(level.getBlockState(below))) { level.setBlock(below, style.deck().defaultBlockState(), FLAGS); return 1; }
        }
        return 0;
    }

    private static int milestone(ServerLevel level, RoadStyle style, int x, int z, int y) {
        BlockPos base = new BlockPos(x, y + 1, z);
        if (!natural(level.getBlockState(base)) || !natural(level.getBlockState(base.above()))) return 0;
        int edits = fillBelow(level, x, y + 1, z, style.filler());
        level.setBlock(base, style.milestone().defaultBlockState(), FLAGS);
        BlockState top = Block.updateFromNeighbourShapes(style.milestoneTop().defaultBlockState(), level, base.above());
        level.setBlock(base.above(), top, FLAGS);
        clearAbove(level, x, y + 3, z, y + 4);
        return edits + 2;
    }

    // ------------------------------------------------------------------ helpers

    private static int fillBelow(ServerLevel level, int x, int y, int z, Block filler) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y - 1, z);
        int edits = 0;
        for (int n = 0; n < MAX_FILL && p.getY() > level.getMinBuildHeight(); n++) {
            BlockState s = level.getBlockState(p);
            boolean hole = s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || !s.getFluidState().isEmpty()
                    || s.is(BlockTags.LOGS) && removeTree(level, p.immutable()) > 0;
            if (!hole) break;
            level.setBlock(p, filler.defaultBlockState(), FLAGS);
            edits++;
            p.move(Direction.DOWN);
        }
        return edits;
    }

    private static int clearAbove(ServerLevel level, int x, int from, int z, int to) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, from, z);
        int edits = 0;
        for (int yy = from; yy <= to; yy++) {
            p.setY(yy);
            BlockState s = level.getBlockState(p);
            if (s.isAir()) {
                if (yy > from + CLEAR_ABOVE) break;
                continue;
            }
            if (!natural(s)) break;
            if (s.is(BlockTags.LOGS)) { edits += removeTree(level, p.immutable()); continue; }
            if (yy > from + CLEAR_ABOVE - 1 && !solidTerrain(s)) continue;   // leave canopies above the clearance
            level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
            edits++;
        }
        return edits;
    }

    private static boolean solidTerrain(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL)
                || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.CLAY) || s.is(Blocks.SNOW_BLOCK);
    }

    /** Removes a whole tree (connected logs and natural leaves near the hit log). */
    static int removeTree(ServerLevel level, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        todo.add(start);
        seen.add(start);
        int removed = 0;
        while (!todo.isEmpty() && removed < 400) {
            BlockPos q = todo.poll();
            BlockState s = level.getBlockState(q);
            boolean log = s.is(BlockTags.LOGS);
            boolean leaf = s.is(BlockTags.LEAVES) && !(s.hasProperty(BlockStateProperties.PERSISTENT) && s.getValue(BlockStateProperties.PERSISTENT));
            if (!log && !leaf && !(s.is(Blocks.VINE) || s.is(Blocks.COCOA) || s.is(Blocks.BEE_NEST))) continue;
            level.setBlock(q, Blocks.AIR.defaultBlockState(), FLAGS);
            removed++;
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = q.offset(dx, dy, dz);
                        if (Math.abs(n.getX() - start.getX()) > 8 || Math.abs(n.getZ() - start.getZ()) > 8 || n.getY() < start.getY() - 2) continue;
                        if (!level.isLoaded(n) || !seen.add(n)) continue;
                        todo.add(n);
                    }
        }
        return removed;
    }

    /** Terrain, plants, trees, snow and water – everything a road builder may dig away or pave over. */
    public static boolean natural(BlockState s) {
        if (s.isAir() || s.canBeReplaced()) return true;
        if (!s.getFluidState().isEmpty() && s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) return true;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(BlockTags.LOGS)
                || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.SNOW)
                || s.is(BlockTags.ICE) || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.CORAL_BLOCKS)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) || s.is(net.neoforged.neoforge.common.Tags.Blocks.GRAVELS)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.SANDSTONE_BLOCKS)
                || s.is(Blocks.CLAY) || s.is(Blocks.MUD) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.CALCITE) || s.is(Blocks.TUFF)
                || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.CACTUS) || s.is(Blocks.BAMBOO) || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON)
                || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.MUSHROOM_STEM)
                || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.BEE_NEST) || s.is(Blocks.COCOA) || s.is(Blocks.MANGROVE_ROOTS)
                || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.POWDER_SNOW)
                || s.is(Blocks.PACKED_ICE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.POINTED_DRIPSTONE)
                || s.is(BlockTags.CAVE_VINES) || s.is(Blocks.VINE) || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.AZALEA)
                || s.is(Blocks.FLOWERING_AZALEA) || s.is(Blocks.BIG_DRIPLEAF) || s.is(Blocks.BIG_DRIPLEAF_STEM);
    }

    private static Block pick(Block[] blocks, int r) {
        return blocks[Math.floorMod(r, blocks.length)];
    }
}
