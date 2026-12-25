package io.github.iixtapout.rebuildrome.settlement.build;

import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.settlement.plan.MainStreets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Gates where the main streets leave a settlement (5 blocks clear, 4 high): a timber gatehouse in the Gallic palisade,
 * a stone gatehouse in dry-stone ring walls, a propylon for Greek towns, carved posts for open farmsteads and camps.
 *
 * Local frame: {@code k} = across the street (positive to the right when looking outwards), {@code r} = along it
 * (positive outwards), y above the street.
 */
public final class GateBuilder {
    /** Half the width of a gate including its towers: the ring wall leaves this much out. */
    static final int HALF = 6;
    private static final int CLEAR = 2;

    public enum Style { TIMBER, STONE, PROPYLON, POSTS, PYLON, PUNIC }

    public static Style style(CultureDefinition.Layout layout, CultureDefinition.Fortification fort, String culture) {
        if (culture.endsWith("egyptian")) return Style.PYLON;
        if (culture.endsWith("carthaginian")) return Style.PUNIC;
        return switch (layout) {
            case GRID -> Style.PROPYLON;
            case SCATTERED -> Style.POSTS;
            case HILL_FORT -> fort == null ? Style.TIMBER : Style.STONE;
        };
    }

    private final ServerLevel level;
    private final MainStreets.Exit exit;
    private final int wx, wz;
    private final Direction out, right;
    /** Street level (the block one stands in) per r = −3…3. */
    private final int[] street = new int[7];
    private final int top;

    private GateBuilder(ServerLevel level, BlockPos base, MainStreets.Exit exit) {
        this.level = level;
        this.exit = exit;
        this.wx = base.getX() + exit.x();
        this.wz = base.getZ() + exit.z();
        this.out = Direction.fromDelta(exit.dx(), 0, exit.dz());
        this.right = out.getClockWise();
        int max = Integer.MIN_VALUE;
        for (int r = -3; r <= 3; r++) {
            BlockPos p = at(0, r, 0);
            street[r + 3] = groundY(p.getX(), p.getZ());
            if (Math.abs(r) <= 1) max = Math.max(max, street[r + 3]);
        }
        this.top = max;
    }

    public static void build(ServerLevel level, BlockPos base, MainStreets.Exit exit, Style style, String culture,
                      CultureDefinition.Fortification fort, BlockState paving) {
        GateBuilder g = new GateBuilder(level, base, exit);
        g.passage(paving);
        switch (style) {
            case TIMBER -> g.timber();
            case STONE -> g.stone(fort);
            case PROPYLON -> g.propylon();
            case POSTS -> g.posts(culture);
            case PYLON -> g.pylon();
            case PUNIC -> g.punic();
        }
    }

    // ------------------------------------------------------------------ helpers

    private BlockPos at(int k, int r, int y) {
        return new BlockPos(wx + right.getStepX() * k + out.getStepX() * r, y, wz + right.getStepZ() * k + out.getStepZ() * r);
    }

    /** The ground, not a branch or a trunk above it: a tree over the street once lifted a whole gatehouse on stilts. */
    private int groundY(int x, int z) {
        BlockPos.MutableBlockPos p = io.github.iixtapout.rebuildrome.military.Duty.surface(level, x, z).mutable();
        while (p.getY() > level.getMinBuildHeight()) {
            BlockState s = level.getBlockState(p.below());
            if (s.blocksMotion() && !s.is(BlockTags.LEAVES) && !io.github.iixtapout.rebuildrome.city.TreeFeller.trunk(s) && !s.is(Blocks.MANGROVE_ROOTS) && !s.is(Blocks.BARRIER)) break;
            p.move(0, -1, 0);
        }
        return p.getY();
    }

    private void set(int k, int r, int y, BlockState s) {
        level.setBlock(at(k, r, y), s, Block.UPDATE_CLIENTS);
    }

    /** A column from solid ground up to (excluding) {@code to}. */
    private void column(int k, int r, int to, BlockState s) {
        BlockPos p = at(k, r, top);
        int y = Math.min(groundY(p.getX(), p.getZ()), top);
        for (; y < to; y++) set(k, r, y, s);
    }

    private static BlockState log(Block b, Direction.Axis axis) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(RotatedPillarBlock.AXIS) ? s.setValue(RotatedPillarBlock.AXIS, axis) : s;
    }

    private static BlockState stairs(Block b, Direction facing, boolean upsideDown) {
        return b.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
    }

    private static BlockState topSlab(Block b) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    private void lantern(int k, int r, int y) {
        set(k, r, y, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void banner(int k, int r, int y, Block wallBanner) {
        level.setBlock(at(k, r, y), wallBanner.defaultBlockState().setValue(WallBannerBlock.FACING, r > 0 ? out : out.getOpposite()), Block.UPDATE_CLIENTS);
    }

    /** Fence, wall and bar blocks find their neighbours. */
    private void connect(int fromK, int toK, int fromR, int toR, int fromY, int toY) {
        for (int k = fromK; k <= toK; k++) for (int r = fromR; r <= toR; r++) for (int y = fromY; y <= toY; y++) {
            BlockPos p = at(k, r, y);
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            BlockState u = Block.updateFromNeighbourShapes(s, level, p);
            if (u != s && !u.isAir()) level.setBlock(p, u, Block.UPDATE_CLIENTS);
        }
    }

    /** Levels the five clear lanes to the height of the street and clears the headroom. */
    private void passage(BlockState paving) {
        for (int r = -3; r <= 3; r++)
            for (int k = -CLEAR; k <= CLEAR; k++) {
                int y = street[r + 3];
                BlockPos p = at(k, r, y);
                int g = groundY(p.getX(), p.getZ());
                for (int q = g; q < y; q++) set(k, r, q, Blocks.DIRT.defaultBlockState());
                if (Math.abs(k) > 1 || !level.getBlockState(p.below()).blocksMotion()) set(k, r, y - 1, paving);
                for (int q = y; q < Math.max(y + 5, g + 1); q++) {
                    BlockState s = level.getBlockState(at(k, r, q));
                    if (!s.isAir()) set(k, r, q, Blocks.AIR.defaultBlockState());
                }
            }
        // trees whose crowns hang into the gatehouse
        for (int k = -HALF; k <= HALF; k++) for (int r = -2; r <= 2; r++) for (int y = top; y < top + 11; y++) {
            BlockState s = level.getBlockState(at(k, r, y));
            if (s.is(BlockTags.LEAVES) || io.github.iixtapout.rebuildrome.city.TreeFeller.trunk(s) || !s.isAir() && !s.blocksMotion()) set(k, r, y, Blocks.AIR.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ styles

    /** Two log towers joined by a covered walkway, open gate wings, trophies – Gallic oppidum. */
    private void timber() {
        Block log = Blocks.SPRUCE_LOG, stripped = Blocks.STRIPPED_SPRUCE_LOG, planks = Blocks.SPRUCE_PLANKS;
        int deck = top + 5;
        for (int side = -1; side <= 1; side += 2) {
            for (int a = 3; a <= 5; a++) for (int r = -1; r <= 1; r++) {
                boolean corner = a != 4 && r != 0;
                if (corner) column(side * a, r, deck + 3, log(log, Direction.Axis.Y));
                else if (a == 4 && r == 0) column(side * a, r, top, Blocks.DIRT.defaultBlockState());
                else column(side * a, r, deck, (a == 4 ? log(stripped, Direction.Axis.Y) : planks.defaultBlockState()));
                set(side * a, r, deck, planks.defaultBlockState());
                if (!corner && !(a == 4 && r == 0) && !(a == 3)) set(side * a, r, deck + 1, Blocks.SPRUCE_FENCE.defaultBlockState());
            }
            // loophole in the outer face, a shield-shaped trapdoor below it
            set(side * 4, 1, top + 3, Blocks.SPRUCE_FENCE.defaultBlockState());
            // hipped roof
            for (int a = 2; a <= 6; a++) for (int r = -2; r <= 2; r++) {
                boolean rim = a == 2 || a == 6 || Math.abs(r) == 2;
                if (rim) set(side * a, r, deck + 3, Blocks.SPRUCE_SLAB.defaultBlockState());
                else set(side * a, r, deck + 3, a == 4 && r == 0 ? planks.defaultBlockState() : topSlab(Blocks.SPRUCE_SLAB));
            }
            for (int a = 3; a <= 5; a++) for (int r = -1; r <= 1; r++) if (a != 4 || r != 0) set(side * a, r, deck + 4, Blocks.SPRUCE_SLAB.defaultBlockState());
            set(side * 4, 0, deck + 4, planks.defaultBlockState());
            set(side * 4, 0, deck + 5, Blocks.SPRUCE_FENCE.defaultBlockState());
            // gate wing, swung open against the tower
            for (int y = 0; y < 4; y++) for (int r = -1; r <= 0; r++)
                set(side * CLEAR, r, street[r + 3] + y, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true)
                        .setValue(TrapDoorBlock.FACING, side > 0 ? right.getOpposite() : right));
            banner(side * 4, 2, top + 3, Blocks.GREEN_WALL_BANNER);
            banner(side * 4, -2, top + 3, Blocks.GREEN_WALL_BANNER);
            set(side * 3, 2, deck, Blocks.AIR.defaultBlockState());
        }
        // lintel and walkway over the street
        Direction.Axis across = right.getAxis();
        for (int k = -CLEAR; k <= CLEAR; k++) {
            set(k, 1, deck - 1, log(stripped, across));
            set(k, -1, deck - 1, log(stripped, across));
            for (int r = -1; r <= 1; r++) set(k, r, deck, topSlabOrPlank(r, planks));
            set(k, 1, deck + 1, Blocks.SPRUCE_FENCE.defaultBlockState());
            set(k, -1, deck + 1, Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        set(0, 1, deck + 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, skullTurn()));
        lantern(0, 0, deck - 1);
        connect(-HALF, HALF, -2, 2, top, deck + 5);
    }

    private static BlockState topSlabOrPlank(int r, Block planks) {
        return r == 0 ? topSlab(Blocks.SPRUCE_SLAB) : planks.defaultBlockState();
    }

    /** Skull on a post looking outwards. */
    private int skullTurn() {
        return switch (out) { case SOUTH -> 8; case WEST -> 12; case EAST -> 4; default -> 0; };
    }

    /** Two battered stone towers with battlements, an arch and a raised portcullis – Dacian and Illyrian ring walls. */
    private void stone(CultureDefinition.Fortification fort) {
        Block main = BuiltInRegistries.BLOCK.getOptional(fort.block()).orElse(Blocks.COBBLESTONE);
        Block accent = fort.accent().flatMap(BuiltInRegistries.BLOCK::getOptional).orElse(main);
        boolean andesite = BuiltInRegistries.BLOCK.getKey(main).getPath().contains("andesite");
        Block stair = andesite ? Blocks.ANDESITE_STAIRS : Blocks.COBBLESTONE_STAIRS, slab = andesite ? Blocks.ANDESITE_SLAB : Blocks.COBBLESTONE_SLAB;
        Block parapet = andesite ? Blocks.ANDESITE_WALL : Blocks.COBBLESTONE_WALL;
        Block wood = andesite ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS;
        Block bannerColor = andesite ? Blocks.PURPLE_WALL_BANNER : Blocks.CYAN_WALL_BANNER;
        int deck = top + 6;
        for (int side = -1; side <= 1; side += 2) {
            for (int a = 3; a <= 5; a++) for (int r = -1; r <= 1; r++) {
                BlockPos p = at(side * a, r, top);
                int g = Math.min(groundY(p.getX(), p.getZ()), top);
                for (int y = g; y <= deck; y++) {
                    boolean corner = a != 4 && r != 0;
                    boolean course = (y - top) % 3 == 2;                 // bonding courses of dressed stone
                    set(side * a, r, y, (corner || course ? accent : main).defaultBlockState());
                }
            }
            // sloping foot
            for (int r = -1; r <= 1; r++) footing(side * 6, r, stairs(stair, side > 0 ? right.getOpposite() : right, false));
            for (int a = 3; a <= 5; a++) for (int o = -1; o <= 1; o += 2) footing(side * a, o * 2, stairs(stair, o > 0 ? out.getOpposite() : out, false));
            // projecting cornice and battlements
            for (int a = 2; a <= 6; a++) for (int r = -2; r <= 2; r++) {
                boolean rim = a == 2 || a == 6 || Math.abs(r) == 2;
                if (!rim) continue;
                if (a == 2 && Math.abs(r) < 2) continue;                 // the walkway joins here
                Direction in = Math.abs(r) == 2 ? (r > 0 ? out.getOpposite() : out) : (a == 6) == (side > 0) ? right.getOpposite() : right;
                set(side * a, r, deck, stairs(stair, in, true));
                set(side * a, r, deck + 1, (a + r) % 2 == 0 ? accent.defaultBlockState() : slab.defaultBlockState());
            }
            for (int a = 3; a <= 5; a++) for (int r = -1; r <= 1; r++) set(side * a, r, deck + 1, Blocks.AIR.defaultBlockState());
            // loopholes and the people's colours
            for (int o = -1; o <= 1; o += 2) {
                set(side * 4, o, top + 4, parapet.defaultBlockState());
                banner(side * 4, o * 2, top + 3, bannerColor);
            }
            set(side * 4, 0, deck + 1, Blocks.LANTERN.defaultBlockState());
            // spring of the arch
            for (int r = -1; r <= 1; r++) set(side * CLEAR, r, top + 4, stairs(stair, side > 0 ? right : right.getOpposite(), true));
        }
        for (int k = -CLEAR; k <= CLEAR; k++) for (int r = -1; r <= 1; r++) {
            set(k, r, top + 5, (k == 0 && r != 0 ? accent : main).defaultBlockState());   // keystone
            set(k, r, deck, r == 0 ? wood.defaultBlockState() : accent.defaultBlockState());
            if (r != 0) set(k, r, deck + 1, k % 2 == 0 ? accent.defaultBlockState() : slab.defaultBlockState());
        }
        for (int k = -1; k <= 1; k++) set(k, 0, top + 4, Blocks.IRON_BARS.defaultBlockState());   // raised portcullis
        set(0, 0, top + 5, Blocks.IRON_BLOCK.defaultBlockState());
        lantern(0, -1, top + 4);
        connect(-HALF, HALF, -2, 2, top, deck + 2);
    }

    private void footing(int k, int r, BlockState stair) {
        BlockPos p = at(k, r, top);
        int g = groundY(p.getX(), p.getZ());
        if (g <= top + 2) set(k, r, g, stair);
    }

    /** Free-standing columned gate with a low gable – entrance of a Greek town. */
    private void propylon() {
        Block column = Blocks.QUARTZ_PILLAR;
        int beam = top + 6;
        for (int side = -1; side <= 1; side += 2) for (int r = -1; r <= 1; r += 2) {
            for (int a = 3; a <= 4; a++) column(side * a, r, top, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            column(side * 3, r, top + 1, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            for (int y = top + 1; y < beam - 1; y++) set(side * 3, r, y, log(column, Direction.Axis.Y));
            set(side * 3, r, beam - 1, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        }
        for (int side = -1; side <= 1; side += 2) {
            // stylobate and a wall of ashlar between the columns
            column(side * 3, 0, top, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            for (int y = top; y < beam; y++) set(side * 3, 0, y, (y == top || y == beam - 1 ? Blocks.CUT_SANDSTONE : Blocks.SMOOTH_SANDSTONE).defaultBlockState());
            for (int r = -1; r <= 1; r++) footing(side * 4, r, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
            banner(side * 3, 2, top + 4, Blocks.BLUE_WALL_BANNER);
            banner(side * 3, -2, top + 4, Blocks.BLUE_WALL_BANNER);
        }
        // architrave, frieze with triglyphs, gable roof (ridge along the street)
        for (int k = -4; k <= 4; k++) for (int r = -1; r <= 1; r++) {
            set(k, r, beam, Blocks.SMOOTH_QUARTZ.defaultBlockState());
            if (Math.abs(r) == 1) set(k, r, beam + 1, (k % 2 == 0 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.BLUE_CONCRETE).defaultBlockState());
            else set(k, r, beam + 1, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        }
        for (int k = -5; k <= 5; k++) {
            int up = (5 - Math.abs(k)) / 2;
            for (int r = -2; r <= 2; r++) {
                int y = beam + 2 + up;
                boolean odd = (5 - Math.abs(k)) % 2 == 0;
                if (k == 0) { set(k, r, y, Blocks.BRICKS.defaultBlockState()); set(k, r, y + 1, Blocks.BRICK_SLAB.defaultBlockState()); }
                else set(k, r, y, odd ? Blocks.BRICK_SLAB.defaultBlockState() : topSlab(Blocks.BRICK_SLAB));
                if (Math.abs(r) == 1) for (int q = beam + 2; q < y; q++) set(k, r, q, Blocks.SMOOTH_QUARTZ.defaultBlockState());
            }
        }
        for (int r = -2; r <= 2; r += 4) set(0, r, beam + 5, Blocks.GOLD_BLOCK.defaultBlockState());    // akroterion
        lantern(0, 0, beam - 1);
        connect(-HALF, HALF, -2, 2, top, beam + 5);
    }

    /** Two battered towers with a hollow cornice, painted bands and flagstaffs, the winged sun over the way – Egyptian towns. */
    private void pylon() {
        Block stone = Blocks.SMOOTH_SANDSTONE, dressed = Blocks.CUT_SANDSTONE, stair = Blocks.SMOOTH_SANDSTONE_STAIRS;
        int head = top + 8;
        for (int side = -1; side <= 1; side += 2) {
            for (int a = 3; a <= 5; a++) for (int r = -1; r <= 1; r++) {
                column(side * a, r, head, stone.defaultBlockState());
                if (r != 0 || a != 4) for (int y : new int[]{top + 2, top + 5}) set(side * a, r, y, dressed.defaultBlockState());
                set(side * a, r, head, stone.defaultBlockState());
            }
            for (int o = -1; o <= 1; o += 2) for (int a = 3; a <= 5; a++) set(side * a, o, top + 6, (a == 4 ? Blocks.RED_TERRACOTTA : Blocks.BLUE_TERRACOTTA).defaultBlockState());
            // sloping foot and hollow cornice
            for (int r = -1; r <= 1; r++) footing(side * 6, r, stairs(stair, side > 0 ? right.getOpposite() : right, false));
            for (int a = 3; a <= 5; a++) for (int o = -1; o <= 1; o += 2) if (a != 4) footing(side * a, o * 2, stairs(stair, o > 0 ? out.getOpposite() : out, false));
            for (int a = 2; a <= 6; a++) for (int r = -2; r <= 2; r++) {
                boolean rim = a == 2 || a == 6 || Math.abs(r) == 2;
                if (rim) set(side * a, r, head, stairs(stair, Math.abs(r) == 2 ? (r > 0 ? out.getOpposite() : out) : (a == 6) == (side > 0) ? right.getOpposite() : right, true));
                set(side * a, r, head + 1, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
            }
            // flagstaff in front of each tower
            BlockPos foot = at(side * 4, 2, top);
            int g = groundY(foot.getX(), foot.getZ());
            for (int y = Math.min(g, top); y <= head + 3; y++) set(side * 4, 2, y, log(Blocks.STRIPPED_MANGROVE_LOG, Direction.Axis.Y));
            set(side * 4, 2, head + 4, Blocks.GOLD_BLOCK.defaultBlockState());
            level.setBlock(at(side * 5, 2, head + 3), (side > 0 ? Blocks.LIGHT_BLUE_WOOL : Blocks.RED_WOOL).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int k = -CLEAR; k <= CLEAR; k++) for (int r = -1; r <= 1; r++) {
            set(k, r, top + 5, dressed.defaultBlockState());
            set(k, r, top + 6, (r == 0 ? stone : k == 0 ? Blocks.GOLD_BLOCK : Math.abs(k) == 1 ? Blocks.LAPIS_BLOCK : Blocks.BLUE_TERRACOTTA).defaultBlockState());
            set(k, r, top + 7, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
        }
        lantern(0, 0, top + 4);
        connect(-HALF, HALF, -2, 2, top, head + 4);
    }

    /** Two whitewashed towers with purple bands and stepped battlements, a red beam over the way – Carthaginian towns. */
    private void punic() {
        Block white = Blocks.CALCITE, stone = Blocks.SMOOTH_SANDSTONE;
        int head = top + 7;
        for (int side = -1; side <= 1; side += 2) {
            for (int a = 3; a <= 5; a++) for (int r = -1; r <= 1; r++) {
                column(side * a, r, top + 1, Blocks.RED_TERRACOTTA.defaultBlockState());
                for (int y = top + 1; y < head; y++) set(side * a, r, y, (y == top + 5 ? Blocks.PURPLE_TERRACOTTA : (a != 4 && r != 0) ? stone : white).defaultBlockState());
                set(side * a, r, head, stone.defaultBlockState());
            }
            for (int a = 2; a <= 6; a++) for (int r = -2; r <= 2; r++) {
                boolean rim = a == 2 || a == 6 || Math.abs(r) == 2, corner = (a == 2 || a == 6) && Math.abs(r) == 2;
                if (!rim) continue;
                set(side * a, r, head, topSlab(Blocks.SMOOTH_SANDSTONE_SLAB));
                if (corner) { set(side * a, r, head + 1, Blocks.CUT_SANDSTONE.defaultBlockState()); set(side * a, r, head + 2, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState()); }
                else if ((a + r) % 2 == 0) set(side * a, r, head + 1, Blocks.CUT_SANDSTONE.defaultBlockState());
            }
            for (int o = -1; o <= 1; o += 2) banner(side * 4, o * 2, top + 4, Blocks.PURPLE_WALL_BANNER);
            set(side * 4, 0, head + 1, Blocks.CAMPFIRE.defaultBlockState());
        }
        Direction.Axis across = right.getAxis();
        for (int k = -CLEAR; k <= CLEAR; k++) for (int r = -1; r <= 1; r++) {
            set(k, r, top + 5, log(Blocks.STRIPPED_MANGROVE_LOG, across));
            set(k, r, top + 6, (Math.abs(r) == 1 && k == 0 ? Blocks.GOLD_BLOCK : stone).defaultBlockState());
            if (r != 0 && k % 2 == 0) set(k, r, top + 7, Blocks.CUT_SANDSTONE.defaultBlockState());
        }
        lantern(0, 0, top + 4);
        connect(-HALF, HALF, -2, 2, top, head + 2);
    }

    /** Two tall carved posts with a cross-beam, skulls and lanterns – Germanic farmsteads, Scythian camps. */
    private void posts(String culture) {
        boolean steppe = culture.equals("scythian");
        Block log = steppe ? Blocks.ACACIA_LOG : Blocks.DARK_OAK_LOG, stripped = steppe ? Blocks.STRIPPED_ACACIA_LOG : Blocks.STRIPPED_DARK_OAK_LOG;
        Block fence = steppe ? Blocks.ACACIA_FENCE : Blocks.DARK_OAK_FENCE, slab = steppe ? Blocks.ACACIA_SLAB : Blocks.DARK_OAK_SLAB;
        Block color = steppe ? Blocks.ORANGE_WALL_BANNER : Blocks.BLACK_WALL_BANNER;
        int beam = top + 5;
        Direction.Axis across = right.getAxis();
        for (int side = -1; side <= 1; side += 2) {
            column(side * 3, 0, beam + 2, log(log, Direction.Axis.Y));
            set(side * 3, 0, top + 2, log(stripped, Direction.Axis.Y));        // carved band
            set(side * 3, 0, beam + 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, skullTurn()));
            banner(side * 3, 1, top + 4, color);
            banner(side * 3, -1, top + 4, color);
            // a few metres of fence beside the gate
            for (int a = 4; a <= 6; a++) {
                BlockPos p = at(side * a, 0, top);
                int g = groundY(p.getX(), p.getZ());
                set(side * a, 0, g, a == 6 ? log(log, Direction.Axis.Y) : fence.defaultBlockState());
                if (a == 6) set(side * a, 0, g + 1, fence.defaultBlockState());
            }
            set(side * 4, 0, beam, log(stripped, across));
            lantern(side * 4, 0, beam - 1);
        }
        for (int k = -CLEAR; k <= CLEAR; k++) {
            set(k, 0, beam, log(stripped, across));
            set(k, 0, beam + 1, slab.defaultBlockState());
        }
        lantern(0, 0, beam - 1);
        connect(-HALF, HALF, -2, 2, top, beam + 3);
    }
}
