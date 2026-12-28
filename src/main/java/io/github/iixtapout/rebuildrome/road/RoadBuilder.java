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
        if (bridge && cell.length > 8) return BridgeBuilder.build(level, style, cell, r);
        return switch (part) {
            case RoadRules.BANK -> bank(level, x, z, y);
            case RoadRules.MILESTONE -> milestone(level, style, x, z, y);
            case RoadRules.LANTERN -> lantern(level, style, x, z, y);
            case RoadRules.PARAPET -> parapet(level, style, x, y, z, k);
            case RoadRules.SIGN -> 0;   // signposts are placed by RoadService (they need the destinations)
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
        edits += clearCanopy(level, x, y + 2, z);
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
        edits += clearCanopy(level, x, y + 2, z);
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
        if (Math.floorMod(k, RoadStyle.LANTERN_EVERY) == 0) {   // lanterns on the bridge parapet
            p.setY(y + 2);
            if (level.getBlockState(p).isAir()) level.setBlock(p, Blocks.LANTERN.defaultBlockState(), FLAGS);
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

    private static int lantern(ServerLevel level, RoadStyle style, int x, int z, int y) {
        BlockPos base = new BlockPos(x, y + 1, z);
        for (int dy = 0; dy < 3; dy++) if (!natural(level.getBlockState(base.above(dy)))) return 0;
        int edits = fillBelow(level, x, y + 1, z, style.filler());
        level.setBlock(base, Block.updateFromNeighbourShapes(style.lanternPost().defaultBlockState(), level, base), FLAGS);
        level.setBlock(base.above(), Block.updateFromNeighbourShapes(style.lanternPost().defaultBlockState(), level, base.above()), FLAGS);
        level.setBlock(base.above(2), Blocks.LANTERN.defaultBlockState(), FLAGS);
        clearAbove(level, x, y + 4, z, y + 5);
        return edits + 3;
    }

    /**
     * A signboard beside the road (Finn 21.12.: the small way-sign arms were hard to read): a board three blocks wide
     * and two high on two log legs under a slab roof, standing across the road. Each face carries big glowing text
     * (a text display entity) for the travellers looking at it: "↑ Thasos" / "640 m".
     *
     * @param dirX,dirZ direction of the road towards the place named in {@code ahead}
     * @param side      +1/-1: which side of the road the sign stands on (the board extends away from the road)
     * @param ahead     {name, distance} for travellers going along dir; {@code back} for the opposite way
     * @return edits, 0 if the spot is not free
     */
    public static int signBoard(ServerLevel level, RoadStyle style, int x, int z, int y, double dirX, double dirZ, int side,
                                String[] ahead, String[] back) {
        Direction d = Direction.getNearest(dirX, 0, dirZ);
        // side +1 = the sign stands on the (-dirZ, dirX) side of the road, which is d's clockwise neighbour
        Direction out = side > 0 ? d.getClockWise() : d.getCounterClockWise();   // the board extends away from the road
        BlockPos foot = new BlockPos(x, y + 1, z);
        BlockPos[] cols = {foot, foot.relative(out), foot.relative(out, 2)};
        for (BlockPos c : cols)
            for (int dy = 0; dy < 4; dy++)
                if (!natural(level.getBlockState(c.above(dy)))) return 0;
        int edits = 0;
        boolean wood = style == RoadStyle.TRACK;
        BlockState plank = (wood ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS).defaultBlockState();
        BlockState log = (wood ? Blocks.SPRUCE_LOG : Blocks.DARK_OAK_LOG).defaultBlockState();
        BlockState slab = (wood ? Blocks.SPRUCE_SLAB : Blocks.DARK_OAK_SLAB).defaultBlockState();
        for (int i = 0; i < 3; i++) {
            BlockPos c = cols[i];
            edits += fillBelow(level, c.getX(), c.getY(), c.getZ(), Blocks.DIRT);
            level.setBlock(c, i == 1 ? Blocks.AIR.defaultBlockState() : log, FLAGS);
            level.setBlock(c.above(), plank, FLAGS);
            level.setBlock(c.above(2), plank, FLAGS);
            level.setBlock(c.above(3), slab, FLAGS);
            clearAbove(level, c.getX(), c.getY() + 4, c.getZ(), c.getY() + 6);
            edits += 4;
        }
        // big text in the middle of each face
        BlockPos mid = cols[1].above(2);
        text(level, mid, d.getOpposite(), ahead);   // read by travellers going along d
        text(level, mid, d, back);
        return edits + 2;
    }

    /** Takes up the paving of an abandoned road around (x, z): the ground looks as it does beside it again. */
    static void takeUp(ServerLevel level, RoadStyle style, int x, int z, int reach) {
        java.util.Set<Block> of = new java.util.HashSet<>();
        for (Block[] b : new Block[][]{style.paveBlocks(), style.paveSlabs(), style.curbBlocks(), style.curbSlabs(), style.shoulderBlocks()}) of.addAll(java.util.List.of(b));
        BlockState cover = null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int k = 0; k < 4 && cover == null; k++) {
            int cx = x + (k == 0 ? reach + 4 : k == 1 ? -reach - 4 : 0), cz = z + (k == 2 ? reach + 4 : k == 3 ? -reach - 4 : 0);
            BlockState s = level.getBlockState(p.set(cx, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1, cz));
            if (!of.contains(s.getBlock()) && (s.is(BlockTags.SAND) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.SNOW_BLOCK) || s.is(BlockTags.TERRACOTTA))) cover = s;
        }
        if (cover == null) cover = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int dz = -reach; dz <= reach; dz++)
            for (int dx = -reach; dx <= reach; dx++) {
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) - 1;
                BlockState s = level.getBlockState(p.set(x + dx, y, z + dz));
                if (!of.contains(s.getBlock())) continue;
                if (s.getBlock() instanceof net.minecraft.world.level.block.SlabBlock) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                    if (!of.contains(level.getBlockState(p.setY(y - 1)).getBlock())) continue;
                }
                level.setBlock(p, cover, FLAGS);
            }
    }

    /** Takes away what stands beside an old road around (x, z): lanterns, milestones and signposts with their texts. */
    static void clearFurniture(ServerLevel level, RoadStyle style, int x, int z, int reach) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dz = -reach; dz <= reach; dz++)
            for (int dx = -reach; dx <= reach; dx++) {
                int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x + dx, z + dz) - 1;
                boolean lantern = level.getBlockState(p.set(x + dx, top, z + dz)).is(Blocks.LANTERN) && level.getBlockState(p.setY(top - 1)).is(style.lanternPost());
                boolean stone = level.getBlockState(p.setY(top)).is(style.milestoneTop()) && level.getBlockState(p.setY(top - 1)).is(style.milestone());
                if (!lantern && !stone) continue;
                for (int y = top; y > top - 3; y--) {
                    BlockState s = level.getBlockState(p.setY(y));
                    if (s.is(Blocks.LANTERN) || s.is(style.lanternPost()) || s.is(style.milestone()) || s.is(style.milestoneTop())) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
        var box = new net.minecraft.world.phys.AABB(x - reach, level.getMinBuildHeight(), z - reach, x + reach + 1, level.getMaxBuildHeight(), z + reach + 1);
        for (var e : level.getEntities(net.minecraft.world.entity.EntityType.TEXT_DISPLAY, box, e -> e.getPersistentData().getBoolean("rebuildrome_road_sign"))) {
            Direction f = Direction.fromYRot(e.getYRot()), along = f.getClockWise();
            BlockPos mid = BlockPos.containing(e.getX() - f.getStepX() * 0.52, e.getY(), e.getZ() - f.getStepZ() * 0.52);
            for (int i = -1; i <= 1; i++)
                for (int dy = -2; dy <= 1; dy++) {
                    BlockState s = level.getBlockState(p.set(mid).move(along, i).move(0, dy, 0));
                    if (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.WOODEN_SLABS)) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            e.discard();
        }
    }

    private static void text(ServerLevel level, BlockPos mid, Direction facing, String[] lines) {
        var e = net.minecraft.world.entity.EntityType.TEXT_DISPLAY.create(level);
        if (e == null) return;
        double px = mid.getX() + 0.5 + facing.getStepX() * 0.52, pz = mid.getZ() + 0.5 + facing.getStepZ() * 0.52;
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        String json = net.minecraft.network.chat.Component.Serializer.toJson(
                net.minecraft.network.chat.Component.literal("↑ " + lines[0] + "\n" + lines[1]).withStyle(net.minecraft.ChatFormatting.BOLD),
                level.registryAccess());
        tag.putString("text", json);
        tag.putString("billboard", "fixed");
        tag.putInt("background", 0);
        tag.putBoolean("shadow", true);
        tag.putInt("line_width", 400);
        net.minecraft.nbt.CompoundTag brightness = new net.minecraft.nbt.CompoundTag();
        brightness.putInt("sky", 15);
        brightness.putInt("block", 15);
        tag.put("brightness", brightness);
        net.minecraft.nbt.CompoundTag tr = new net.minecraft.nbt.CompoundTag();
        tr.put("left_rotation", floats(0, 0, 0, 1));
        tr.put("right_rotation", floats(0, 0, 0, 1));
        tr.put("translation", floats(0, -0.45f, 0));
        tr.put("scale", floats(1.6f, 1.6f, 1.6f));
        tag.put("transformation", tr);
        e.load(withPos(tag, px, mid.getY(), pz, facing.toYRot()));
        e.getPersistentData().putBoolean("rebuildrome_road_sign", true);
        level.addFreshEntity(e);
    }

    private static net.minecraft.nbt.ListTag floats(float... v) {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (float f : v) l.add(net.minecraft.nbt.FloatTag.valueOf(f));
        return l;
    }

    private static net.minecraft.nbt.CompoundTag withPos(net.minecraft.nbt.CompoundTag tag, double x, double y, double z, float yaw) {
        net.minecraft.nbt.ListTag pos = new net.minecraft.nbt.ListTag();
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(x));
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(y));
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(z));
        tag.put("Pos", pos);
        tag.put("Rotation", floats(yaw, 0));
        return tag;
    }

    /**
     * Opens the sky above a road column: leaves, vines and branches up to 24 blocks overhead (jungle canopies too).
     * Trunks standing beside the road are kept; only the parts reaching over it go.
     */
    static int clearCanopy(ServerLevel level, int x, int from, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, from, z);
        int edits = 0;
        for (int yy = from; yy <= from + 24; yy++) {
            p.setY(yy);
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            boolean leaf = s.is(BlockTags.LEAVES) && !(s.hasProperty(BlockStateProperties.PERSISTENT) && s.getValue(BlockStateProperties.PERSISTENT));
            boolean hanging = s.is(Blocks.VINE) || s.is(Blocks.COCOA) || s.is(BlockTags.CAVE_VINES) || s.is(Blocks.BEE_NEST)
                    || s.is(Blocks.MANGROVE_PROPAGULE) || s.is(Blocks.SPORE_BLOSSOM);
            boolean branch = s.is(BlockTags.LOGS) && yy > from + 3;
            if (leaf || hanging || branch) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                edits++;
            } else if (!natural(s) || solidTerrain(s)) break;   // a roof, an overhang of rock: stop
        }
        return edits;
    }

    // ------------------------------------------------------------------ helpers

    static int fillBelow(ServerLevel level, int x, int y, int z, Block filler) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y - 1, z);
        int edits = 0;
        for (int n = 0; n < MAX_FILL && p.getY() > level.getMinBuildHeight(); n++) {
            BlockState s = level.getBlockState(p);
            boolean hole = s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || !s.getFluidState().isEmpty()
                    || s.is(BlockTags.LOGS) && removeTree(level, p.immutable()) > 0 || io.github.iixtapout.rebuildrome.city.TreeFeller.mushroom(s) && io.github.iixtapout.rebuildrome.city.TreeFeller.fell(level, p.immutable(), l -> false) > 0;
            if (!hole) break;
            level.setBlock(p, filler.defaultBlockState(), FLAGS);
            edits++;
            p.move(Direction.DOWN);
        }
        return edits;
    }

    static int clearAbove(ServerLevel level, int x, int from, int z, int to) {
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
            if (io.github.iixtapout.rebuildrome.city.TreeFeller.mushroom(s)) { edits += io.github.iixtapout.rebuildrome.city.TreeFeller.fell(level, p.immutable(), l -> false); continue; }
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
    public static int removeTree(ServerLevel level, BlockPos start) {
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
    /** Terrain and wild plants, including those of biome mods (tag {@code rebuildrome:natural_ground}). */
    public static final net.minecraft.tags.TagKey<Block> NATURAL_GROUND = BlockTags.create(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(io.github.iixtapout.rebuildrome.RebuildRome.MOD_ID, "natural_ground"));

    /** Everything else that grows or lies in the wild, ours and that of the other mods (plants, ores, moss, barnacles). */
    public static final net.minecraft.tags.TagKey<Block> NATURAL_GROWTH = BlockTags.create(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(io.github.iixtapout.rebuildrome.RebuildRome.MOD_ID, "natural_growth"));

    public static boolean natural(BlockState s) {
        if (s.isAir() || s.canBeReplaced() || s.is(NATURAL_GROUND) || s.is(NATURAL_GROWTH)) return true;
        if (s.getBlock() instanceof net.minecraft.world.level.block.BushBlock && !(s.getBlock() instanceof net.minecraft.world.level.block.CropBlock)
                || s.getBlock() instanceof net.minecraft.world.level.block.GrowingPlantBlock
                || s.getBlock() instanceof net.minecraft.world.level.block.VineBlock) return true;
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

    static Block pick(Block[] blocks, int r) {
        return blocks[Math.floorMod(r, blocks.length)];
    }
}
