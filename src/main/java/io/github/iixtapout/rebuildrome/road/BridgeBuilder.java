package io.github.iixtapout.rebuildrome.road;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Builds the bridges of the roads column by column, each as the people of the land around it would have built it (Finn, 28.12.: "richtig schön und passend
 * zur Umgebung, wie von Hand platziert"): round arches of stone with cutwaters and a gate at either end, trestles of tree trunks in the north, stone
 * piers with timber arches on the Danube, sandstone and obelisks on the Nile. Which column is which part of the bridge says {@link BridgeRules}.
 */
public final class BridgeBuilder {
    private BridgeBuilder() {}

    private static final int FLAGS = Block.UPDATE_CLIENTS;
    /** Bridges of this length have a gate at both ends, from the second on only a pair of pillars. */
    private static final int GREAT = 44, MIDDLE = 18;

    private enum Kind { ROMAN, GREEK, EGYPTIAN, PUNIC, ILLYRIAN, DACIAN, TIMBER }

    /**
     * @param mason the walls, {@code ring} the arch stones, {@code trim} bands and capitals, {@code wall} the parapet, {@code stand} what a statue stands on
     * @param stairs, slab of the same stone
     */
    private record Stone(Block[] mason, Block ring, Block trim, Block wall, Block stand, Block stairs, Block slab) {}

    private static Block own(String id, Block otherwise) { return RoadStyle.own(id, otherwise); }

    private static Stone stone(Kind k) {
        return switch (k) {
            case GREEK -> new Stone(new Block[]{Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_BRICKS, Blocks.SMOOTH_QUARTZ, Blocks.CALCITE}, Blocks.QUARTZ_BLOCK, Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.DIORITE_WALL,
                    Blocks.CHISELED_QUARTZ_BLOCK, Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ_SLAB);
            case EGYPTIAN -> new Stone(new Block[]{Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.CUT_SANDSTONE}, Blocks.CUT_SANDSTONE, Blocks.CYAN_TERRACOTTA, Blocks.SANDSTONE_WALL,
                    Blocks.CHISELED_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB);
            case PUNIC -> new Stone(new Block[]{Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE}, Blocks.CUT_RED_SANDSTONE, Blocks.RED_TERRACOTTA, Blocks.SANDSTONE_WALL,
                    Blocks.CHISELED_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB);
            case ILLYRIAN -> new Stone(new Block[]{own("cobbled_travertine", Blocks.COBBLESTONE), own("travertine_bricks", Blocks.STONE_BRICKS), own("travertine", Blocks.STONE)}, own("polished_travertine", Blocks.POLISHED_ANDESITE),
                    own("travertine_tiles", Blocks.SMOOTH_SANDSTONE), own("travertine_brick_wall", Blocks.STONE_BRICK_WALL), own("chiseled_travertine", Blocks.CHISELED_STONE_BRICKS), own("travertine_brick_stairs", Blocks.STONE_BRICK_STAIRS),
                    own("travertine_brick_slab", Blocks.STONE_BRICK_SLAB));
            default -> new Stone(new Block[]{Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE}, Blocks.POLISHED_ANDESITE,
                    Blocks.SMOOTH_STONE, Blocks.STONE_BRICK_WALL, Blocks.CHISELED_STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB);
        };
    }

    /** Whose land it is decides; the great roads of the Romans have their arches also among people who build with wood. */
    private static Kind kind(ServerLevel level, RoadStyle road, int x, int z) {
        String people = people(level, x, z);
        boolean paved = road.id().equals("roman") || road.id().equals("greek");
        return switch (people) {
            case "egyptian" -> Kind.EGYPTIAN;
            case "carthaginian" -> Kind.PUNIC;
            case "greek" -> Kind.GREEK;
            case "illyrian" -> Kind.ILLYRIAN;
            case "thracian" -> Kind.DACIAN;
            case "gallic", "germanic", "scythian" -> paved ? Kind.ROMAN : Kind.TIMBER;
            case "roman" -> Kind.ROMAN;
            default -> switch (road.id()) {
                case "greek" -> Kind.GREEK;
                case "egyptian" -> Kind.EGYPTIAN;
                case "punic" -> Kind.PUNIC;
                case "illyrian" -> Kind.ILLYRIAN;
                case "thracian" -> Kind.DACIAN;
                case "roman" -> Kind.ROMAN;
                default -> Kind.TIMBER;
            };
        };
    }

    /** The people in whose land a place lies: that of the nearest town, of the great ones from farther away; "" = nobody's. */
    private static String people(ServerLevel level, int x, int z) {
        String best = "";
        double least = 2600;
        if (io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) {
            for (var p : io.github.iixtapout.rebuildrome.mare.MareWorld.places()) {
                double d = Math.hypot(p.x() - x, p.z() - z) / (p.rank() == 3 ? 1.5 : p.rank() == 2 ? 1.2 : 1);
                if (d < least) { least = d; best = p.culture(); }
            }
            return best;
        }
        var seats = io.github.iixtapout.rebuildrome.capital.CapitalService.seats(level);
        if (seats != null) for (var s : seats) {
            double d = Math.hypot(s.x() - x, s.z() - z);
            if (d < least) { least = d; best = s.culture(); }
        }
        return best;
    }

    // ------------------------------------------------------------------ one column

    /** What a column needs to know: its cell, the height of the deck, of the water, and which way is outwards and along. */
    private record At(ServerLevel level, int x, int z, int y, boolean half, int s, int length, int lat, int water, Direction out, Direction.Axis along, boolean square, int r) {
        /** Points from the nearer end. */
        int end() { return Math.min(s, length - 1 - s); }
        boolean great() { return length >= GREAT; }
    }

    /** @param cell as made by {@link RoadRules#cells} for a point of a bridge */
    static int build(ServerLevel level, RoadStyle style, int[] cell, int r) {
        int x = cell[0], z = cell[1], part = cell[3], y = Math.floorDiv(cell[2], 2), side = cell[8] < 0 ? -1 : 1, nx = cell[9] * side, nz = cell[10] * side;
        Direction out = Math.abs(nx) >= Math.abs(nz) ? nx >= 0 ? Direction.EAST : Direction.WEST : nz >= 0 ? Direction.SOUTH : Direction.NORTH;
        boolean square = Math.min(Math.abs(nx), Math.abs(nz)) < 12;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        if (part != RoadRules.OUTSIDE && !RoadBuilder.natural(level.getBlockState(p))) return 0;
        int water = Integer.MIN_VALUE;
        for (int yy = y - 1; yy > y - 14; yy--) if (!level.getFluidState(p.set(x, yy, z)).isEmpty()) { water = yy; break; } else if (!level.getBlockState(p).isAir() && !level.getBlockState(p).canBeReplaced()) break;
        if (water == Integer.MIN_VALUE) water = y - BridgeRules.rise(cell[7]) - (cell[7] < 14 ? 0 : (int) Math.round(Math.min(4.5, cell[7] / 18.0) * Math.sin(Math.PI * (cell[6] + 0.5) / cell[7])));
        At at = new At(level, x, z, y, (cell[2] & 1) == 1, cell[6], cell[7], Math.abs(cell[8]), water, out, out.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X, square, r);
        Kind kind = kind(level, style, x, z);
        if (at.end() < 0) return ramp(at, part, kind, style);
        int edits = part == RoadRules.OUTSIDE ? 0 : RoadBuilder.clearAbove(level, x, y + 1, z, y + (at.great() && at.end() < 5 ? 10 : 6)) + RoadBuilder.clearCanopy(level, x, y + 3, z);
        return edits + switch (kind) {
            case TIMBER -> timber(at, part);
            case DACIAN -> dacian(at, part, style);
            default -> arches(at, part, kind, stone(kind), style);
        };
    }

    /** The way up to the bridge: solid, between walls, with the same parapet. */
    private static int ramp(At a, int part, Kind kind, RoadStyle style) {
        if (part == RoadRules.OUTSIDE) return 0;
        RoadBuilder.clearAbove(a.level, a.x, a.y + 1, a.z, a.y + 6);
        boolean wood = kind == Kind.TIMBER, planks = wood || kind == Kind.DACIAN, face = part == RoadRules.PARAPET;
        Stone m = wood ? RUBBLE : stone(kind);
        column(a, a.y - 1, m.mason());
        if (planks) {
            plank(a, part, a.r % 5 == 0 ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, null);
            return 3;
        }
        put(a, a.y, face ? m.trim().defaultBlockState() : part == RoadRules.PAVE ? RoadBuilder.pick(paving(kind, style), a.r).defaultBlockState() : m.ring().defaultBlockState());
        if (!face) { if (a.half) put(a, a.y + 1, RoadBuilder.pick(slabs(kind, style), a.r).defaultBlockState()); return 3; }
        put(a, a.y + 1, a.half ? m.mason()[0].defaultBlockState() : wall(m.wall(), a));
        if (a.half) put(a, a.y + 2, wall(m.wall(), a));
        return 3;
    }

    /** Fieldstones, for the feet of wooden bridges. */
    private static final Stone RUBBLE = new Stone(new Block[]{Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.STONE}, Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.COBBLESTONE_WALL,
            Blocks.COBBLESTONE, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB);

    // ------------------------------------------------------------------ stone

    private static int arches(At a, int part, Kind kind, Stone m, RoadStyle style) {
        BridgeRules.Bay bay = BridgeRules.bay(a.s, a.length, a.length < 30 ? 9 : 11.5);
        boolean pier = bay.pier() < 1.3;
        int edits = 0;
        if (part == RoadRules.OUTSIDE) {
            if (a.great() && gate(a, part, kind, m)) return 1;
            if (!pier || a.end() < 2 || a.length < 14) return 0;                    // cutwaters before the piers
            edits += column(a, a.water + 1, m.mason());
            put(a, a.water + 1, pick(m.mason(), a.r).defaultBlockState());
            put(a, a.water + 2, stairs(m.stairs(), a.out.getOpposite(), Half.BOTTOM));
            return edits + 2;
        }
        boolean face = part == RoadRules.PARAPET;
        edits += under(a, bay, pier, face, m);
        Block top = part == RoadRules.PAVE ? RoadBuilder.pick(paving(kind, style), a.r) : part == RoadRules.CURB ? m.ring() : m.trim();
        put(a, a.y, top.defaultBlockState());
        if (!face && a.half) put(a, a.y + 1, part == RoadRules.PAVE ? RoadBuilder.pick(slabs(kind, style), a.r).defaultBlockState() : m.slab().defaultBlockState());
        if (face) {
            boolean stand = bay.pier() < 0.8 && a.length >= 14;
            put(a, a.y + 1, stand ? m.stand().defaultBlockState() : a.half ? m.mason()[0].defaultBlockState() : wall(m.wall(), a));
            if (a.half) put(a, a.y + 2, stand ? m.stand().defaultBlockState() : wall(m.wall(), a));
            int on = a.y + (a.half ? 3 : 2);
            if (stand && a.end() > 3) {
                if (bay.number() % 2 == 0 && a.length >= 30) put(a, on, statue(a, m));
                else put(a, on, Blocks.LANTERN.defaultBlockState());
            }
        }
        if (a.great()) gate(a, part, kind, m);
        else if (a.length >= MIDDLE && a.end() == 1 && face) {                       // a pair of pillars at either end
            put(a, a.y + 1, m.stand().defaultBlockState());
            put(a, a.y + 2, m.mason()[0].defaultBlockState());
            put(a, a.y + 3, m.trim().defaultBlockState());
            put(a, a.y + 4, statue(a, m));
        } else if (face && a.length < MIDDLE && a.end() == 1) {                      // a light at every corner of a small one
            put(a, a.y + (a.half ? 2 : 1), m.stand().defaultBlockState());
            put(a, a.y + (a.half ? 3 : 2), Blocks.LANTERN.defaultBlockState());
        }
        return edits + 3;
    }

    /** What one walks on, in full blocks and in slabs that look the same, so that the steps of the ramp do not show as stripes. */
    private static Block[] paving(Kind k, RoadStyle style) {
        return switch (k) {
            case EGYPTIAN -> new Block[]{Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.SMOOTH_SANDSTONE};
            case PUNIC -> new Block[]{Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.GRANITE, Blocks.SMOOTH_SANDSTONE};
            case ILLYRIAN -> new Block[]{own("travertine", Blocks.STONE), own("travertine_tiles", Blocks.STONE_BRICKS)};
            case GREEK -> new Block[]{Blocks.ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.STONE};
            default -> RoadStyle.ROMAN.paveBlocks();
        };
    }

    private static Block[] slabs(Kind k, RoadStyle style) {
        return switch (k) {
            case EGYPTIAN -> new Block[]{Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICK_SLAB, Blocks.SMOOTH_SANDSTONE_SLAB};
            case PUNIC -> new Block[]{Blocks.SANDSTONE_SLAB, Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.GRANITE_SLAB, Blocks.SMOOTH_SANDSTONE_SLAB};
            case ILLYRIAN -> new Block[]{own("travertine_slab", Blocks.STONE_SLAB), own("travertine_tile_slab", Blocks.STONE_BRICK_SLAB)};
            case GREEK -> new Block[]{Blocks.ANDESITE_SLAB, Blocks.POLISHED_ANDESITE_SLAB, Blocks.STONE_SLAB};
            default -> RoadStyle.ROMAN.paveSlabs();
        };
    }

    /** The body below the deck: piers down to the bed, between them round arches whose stones show on the outside. */
    private static int under(At a, BridgeRules.Bay bay, boolean pier, boolean face, Stone m) {
        if (pier || a.end() == 0) return column(a, a.y - 1, m.mason());
        int crown = a.y - 2, spring = a.water;
        double u = Math.abs(bay.middle());
        int sole = Math.min(a.y - 1, (int) Math.ceil(spring + (crown - spring + 0.6) * Math.sqrt(Math.max(0, 1 - u * u)) + 0.3));
        for (int y = a.y - 1; y >= sole; y--) put(a, y, face && (y == sole || u > 0.86) ? m.ring().defaultBlockState() : pick(m.mason(), a.r + y).defaultBlockState());
        return a.y - sole;
    }

    /** Three blocks deep, at both ends of a great bridge. Returns whether something stands in this column. */
    private static boolean gate(At a, int part, Kind kind, Stone m) {
        int e = a.end(), base = a.y + 1;
        if (kind == Kind.EGYPTIAN || kind == Kind.PUNIC) {                           // two pairs: obelisks, or columns with a golden ball
            if (part != RoadRules.OUTSIDE || e != 1 && e != 5) return false;
            column(a, a.y, m.mason());
            put(a, a.y, m.mason()[0].defaultBlockState());
            boolean obelisk = kind == Kind.EGYPTIAN;
            put(a, base, m.stand().defaultBlockState());
            for (int k = 1; k < 8; k++) put(a, base + k, (obelisk ? k == 6 ? Blocks.CYAN_TERRACOTTA : k > 6 ? Blocks.SANDSTONE_WALL : Blocks.SMOOTH_SANDSTONE : k % 3 == 0 ? Blocks.RED_TERRACOTTA : Blocks.WHITE_TERRACOTTA).defaultBlockState());
            put(a, base + 8, gold());
            return true;
        }
        if (e > 2) return false;
        boolean greek = kind == Kind.GREEK;
        int lat = part == RoadRules.OUTSIDE ? 4 : part == RoadRules.PARAPET ? 3 : part == RoadRules.CURB ? 2 : 1;
        if (lat >= 3) {
            if (greek && (e == 1 || lat == 4)) { if (lat == 4) return false; }
            if (lat == 4) { column(a, a.y, m.mason()); put(a, a.y, pick(m.mason(), a.r).defaultBlockState()); }
            for (int k = 0; k < 7; k++) {
                BlockState s = k == 0 ? m.stand().defaultBlockState() : k == 5 ? m.trim().defaultBlockState()
                        : greek ? Blocks.QUARTZ_PILLAR.defaultBlockState() : pick(m.mason(), a.r + 3 * k).defaultBlockState();
                if (greek && e == 1 && k > 0 && k < 5) s = Blocks.AIR.defaultBlockState();
                put(a, base + k, s);
            }
        } else if (lat == 2) put(a, base + 4, stairs(m.stairs(), a.out, Half.TOP));                                                             // the spring of the arch
        if (lat < 3) put(a, base + 5, e == 1 ? m.mason()[0].defaultBlockState() : m.ring().defaultBlockState());
        if (lat < 3) put(a, base + 6, greek ? Blocks.LIGHT_BLUE_TERRACOTTA.defaultBlockState() : m.mason()[0].defaultBlockState());
        put(a, base + 7, e == 1 ? m.trim().defaultBlockState() : slab(m.slab(), SlabType.BOTTOM));
        if (e == 1 && a.lat <= 1) { put(a, base + 8, m.stand().defaultBlockState()); put(a, base + 9, statue(a, m)); }
        if (e == 1 && lat == 4) put(a, base + 8, gold());
        if (e == 1 && a.lat <= 1) put(a, base + 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        return true;
    }

    // ------------------------------------------------------------------ stone piers with timber between them, as Trajan had it built over the Danube

    private static int dacian(At a, int part, RoadStyle style) {
        Stone m = stone(Kind.DACIAN);
        BridgeRules.Bay bay = BridgeRules.bay(a.s, a.length, 13);
        boolean pier = bay.pier() < 1.8 || a.end() == 0;
        if (part == RoadRules.OUTSIDE) {
            if (a.great() && gate(a, part, Kind.ROMAN, m)) return 1;
            if (!pier || a.end() < 2) return 0;
            column(a, a.water + 1, m.mason());
            put(a, a.water + 1, m.mason()[0].defaultBlockState());
            put(a, a.water + 2, stairs(m.stairs(), a.out.getOpposite(), Half.BOTTOM));
            return 2;
        }
        boolean face = part == RoadRules.PARAPET;
        BlockState beam = log(Blocks.STRIPPED_SPRUCE_LOG, a.along);
        if (pier) {
            column(a, a.y - 2, m.mason());
            put(a, a.y - 2, m.trim().defaultBlockState());
            put(a, a.y - 1, beam);
        } else {
            put(a, a.y - 1, face || a.lat <= 1 ? beam : air(a, a.y - 1));
            double u = Math.abs(bay.middle()), next = Math.min(1, u + 0.16);
            int rib = rib(a, u);                                                 // a rib of bent beams on either side, posts on it
            if (face) {
                for (int y = Math.min(rib, rib(a, next) + 1); y <= rib; y++) put(a, y, y == rib ? beam : Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                if (a.s % 3 == 0) for (int y = rib + 1; y < a.y - 1; y++) put(a, y, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            }
        }
        plank(a, part, a.r % 5 == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, pier && bay.pier() < 0.8 ? m.stand() : null);
        if (a.great()) gate(a, part, Kind.ROMAN, m);
        return 4;
    }

    private static int rib(At a, double u) { return (int) Math.round(a.water + 1.2 + (a.y - 3 - a.water) * Math.sqrt(Math.max(0, 1 - u * u))); }

    // ------------------------------------------------------------------ trunks and planks

    private static int timber(At a, int part) {
        BridgeRules.Bay bay = BridgeRules.bay(a.s, a.length, 6);
        boolean piles = bay.pier() < 0.6 || a.end() == 0;
        Direction.Axis across = a.along == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        Block log = Blocks.SPRUCE_LOG, bare = Blocks.STRIPPED_SPRUCE_LOG;
        if (part == RoadRules.OUTSIDE) {
            if (a.great() && a.end() == 1) {                                         // the carved ends of the gate beam
                put(a, a.y + 6, log(bare, across));
                return 1;
            }
            if (!piles || a.end() < 1 || a.length < 10) return 0;                    // raking piles against the current
            column(a, a.water + 1, new Block[]{log});
            put(a, a.water + 1, log.defaultBlockState());
            return 2;
        }
        boolean face = part == RoadRules.PARAPET;
        if (piles) {
            if (face || a.lat <= 1) column(a, a.y - 1, new Block[]{log});
            put(a, a.y - 1, log(bare, across));
        } else {
            put(a, a.y - 1, face || a.lat <= 1 ? log(log, a.along) : air(a, a.y - 1));
            if (face && bay.pier() < 1.6) put(a, a.y - 2, Blocks.SPRUCE_FENCE.defaultBlockState());        // braces
        }
        plank(a, part, a.r % 7 == 0 ? Blocks.STRIPPED_SPRUCE_WOOD : a.r % 4 == 0 ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, piles ? log : null);
        if (a.length >= MIDDLE && a.end() == 1) {                                    // a gate of two posts and a beam
            int h = a.great() ? 6 : 5;
            if (face) for (int k = 1; k < h; k++) put(a, a.y + k, k == 3 ? Blocks.DARK_OAK_LOG.defaultBlockState() : bare.defaultBlockState());
            put(a, a.y + h, log(bare, across));
            put(a, a.y + h + 1, slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            if (a.lat <= 1) put(a, a.y + h - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        return 4;
    }

    /** Planks, a railing, and on its posts a lantern here and there. */
    private static void plank(At a, int part, Block plank, Block slab, Block rail, Block post) {
        boolean face = part == RoadRules.PARAPET;
        put(a, a.y, face ? log(Blocks.STRIPPED_DARK_OAK_LOG, a.along) : plank.defaultBlockState());
        if (!face) { if (a.half) put(a, a.y + 1, slab.defaultBlockState()); return; }
        int up = a.y + 1;
        if (a.half) put(a, up++, plank.defaultBlockState());
        put(a, up, post != null ? post.defaultBlockState() : wall(rail, a));
        if (post != null && a.end() > 2) {
            BridgeRules.Bay bay = BridgeRules.bay(a.s, a.length, 6);
            put(a, up + 1, bay.number() % 2 == 0 ? Blocks.LANTERN.defaultBlockState() : wall(rail, a));
        } else if (a.end() == 1 && a.length < MIDDLE) put(a, up + 1, Blocks.LANTERN.defaultBlockState());
    }

    // ------------------------------------------------------------------ blocks

    private static void put(At a, int y, BlockState s) {
        BlockPos p = new BlockPos(a.x, y, a.z);
        BlockState here = a.level.getBlockState(p);
        if (here != s && (RoadBuilder.natural(here) || mine(here))) a.level.setBlock(p, s, FLAGS);
    }

    /** What is there, if it is nothing but air or water. */
    private static BlockState air(At a, int y) { return a.level.getBlockState(new BlockPos(a.x, y, a.z)); }

    /** Parts of a bridge that another column of it has set already. */
    private static boolean mine(BlockState s) {
        return s.is(net.minecraft.tags.BlockTags.WALLS) || s.is(net.minecraft.tags.BlockTags.WOODEN_FENCES) || s.is(net.minecraft.tags.BlockTags.PLANKS) || s.is(net.minecraft.tags.BlockTags.STONE_BRICKS)
                || s.is(Blocks.SMOOTH_SANDSTONE) || s.is(Blocks.SMOOTH_QUARTZ) || s.is(Blocks.QUARTZ_BRICKS) || s.is(net.minecraft.tags.BlockTags.SLABS);
    }

    /** From {@code from} down to the bed of the river. */
    private static int column(At a, int from, Block[] of) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(a.x, from, a.z);
        int n = 0;
        for (; n < 40; n++, p.move(Direction.DOWN)) {
            BlockState s = a.level.getBlockState(p);
            if (!(s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty())) { if (n > 0) break; else continue; }
            a.level.setBlock(p, pick(of, a.r + p.getY()).defaultBlockState(), FLAGS);
        }
        return n;
    }

    private static Block pick(Block[] of, int r) { return of[Math.floorMod(r * 31 + (r >>> 5), of.length)]; }

    private static BlockState log(Block b, Direction.Axis axis) { return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis); }

    private static BlockState slab(Block b, SlabType t) { return b.defaultBlockState().setValue(SlabBlock.TYPE, t); }

    private static BlockState stairs(Block b, Direction facing, Half half) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(StairBlock.FACING) ? s.setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half) : s;
    }

    /** A wall or fence that runs along the bridge without gaps. */
    private static BlockState wall(Block b, At a) {
        BlockState s = b.defaultBlockState();
        if (!a.square) return Block.updateFromNeighbourShapes(s, a.level, new BlockPos(a.x, a.y + 1, a.z));
        boolean x = a.along == Direction.Axis.X;
        if (s.hasProperty(BlockStateProperties.EAST_WALL)) {
            var low = net.minecraft.world.level.block.state.properties.WallSide.LOW;
            s = x ? s.setValue(BlockStateProperties.EAST_WALL, low).setValue(BlockStateProperties.WEST_WALL, low) : s.setValue(BlockStateProperties.NORTH_WALL, low).setValue(BlockStateProperties.SOUTH_WALL, low);
            return s.setValue(BlockStateProperties.UP, a.s % 4 == 0);
        }
        if (s.hasProperty(BlockStateProperties.EAST)) s = x ? s.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true) : s.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true);
        return s;
    }

    private static BlockState gold() { return io.github.iixtapout.rebuildrome.core.RRRegistries.GILDED_STONE.get().defaultBlockState(); }

    /** A figure that looks towards the road; without the mod it comes from, a lantern. */
    private static BlockState statue(At a, Stone m) {
        Block b = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("supplementaries", "statue")).orElse(null);
        if (b == null) return Blocks.LANTERN.defaultBlockState();
        BlockState s = b.defaultBlockState();
        return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, a.lat <= 1 ? a.along == Direction.Axis.X ? Direction.EAST : Direction.SOUTH : a.out.getOpposite()) : s;
    }
}
