package io.github.iixtapout.rebuildrome.road;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Look of a road per culture. Romans: a real via – dark basalt paving ("selce"), andesite curbs, gravel shoulders,
 * stone bridges and milestones. Greeks: a narrower stone road. Gauls and Germanic tribes: earthen tracks with
 * wooden bridges. All surface blocks count as paths for Via Romana (names contain basalt/polished/path/…).
 *
 * @param pave   half width of the paving (lateral distance from the centre line)
 * @param curb   half width up to the outer edge of the curb (= pave when there is none)
 * @param shoulder half width up to the outer edge of the shoulder
 * @param lanternPost two of these carry a lantern beside the road every {@link #LANTERN_EVERY} blocks
 */
public record RoadStyle(String id, double pave, double curb, double shoulder,
                        Block[] paveBlocks, Block[] paveSlabs, Block[] curbBlocks, Block[] curbSlabs, Block[] shoulderBlocks,
                        Block filler, Block deck, Block parapet, Block pillar, Block milestone, Block milestoneTop,
                        int milestoneEvery, Block lanternPost) {

    /** Lanterns every this many blocks, sides alternating (so each side has one every 32). */
    public static final int LANTERN_EVERY = 16;

    public static final RoadStyle ROMAN = new RoadStyle("roman", 1.5, 2.5, 3.5,
            new Block[]{Blocks.POLISHED_BASALT, Blocks.POLISHED_BASALT, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT,
                    Blocks.POLISHED_BASALT, Blocks.BASALT, Blocks.POLISHED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE},
            new Block[]{Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.COBBLED_DEEPSLATE_SLAB},
            new Block[]{Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.ANDESITE},
            new Block[]{Blocks.POLISHED_ANDESITE_SLAB, Blocks.POLISHED_ANDESITE_SLAB, Blocks.ANDESITE_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.GRAVEL, Blocks.DIRT_PATH, Blocks.ROOTED_DIRT},
            Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_WALL, Blocks.STONE_BRICKS,
            Blocks.POLISHED_ANDESITE, Blocks.ANDESITE_WALL, 250, Blocks.ANDESITE_WALL);

    public static final RoadStyle GREEK = new RoadStyle("greek", 1.5, 1.5, 2.5,
            new Block[]{Blocks.ANDESITE, Blocks.STONE, Blocks.COBBLESTONE, Blocks.POLISHED_ANDESITE, Blocks.TUFF, Blocks.ANDESITE},
            new Block[]{Blocks.ANDESITE_SLAB, Blocks.STONE_SLAB, Blocks.COBBLESTONE_SLAB},
            new Block[]{Blocks.ANDESITE},
            new Block[]{Blocks.ANDESITE_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.COARSE_DIRT},
            Blocks.COBBLESTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE_WALL, Blocks.SMOOTH_SANDSTONE,
            Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE_WALL, 300, Blocks.SANDSTONE_WALL);

    /** Streets of an Egyptian city: packed mud between sandstone kerbs, outside the gates a sandy track. */
    public static final RoadStyle EGYPTIAN = new RoadStyle("egyptian", 1.5, 2.5, 3.5,
            new Block[]{Blocks.PACKED_MUD, Blocks.PACKED_MUD, Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.SMOOTH_SANDSTONE, Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.PACKED_MUD},
            new Block[]{Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICK_SLAB, Blocks.SMOOTH_SANDSTONE_SLAB},
            new Block[]{Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE},
            new Block[]{Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.CUT_SANDSTONE_SLAB, Blocks.SMOOTH_SANDSTONE_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.COARSE_DIRT},
            Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE_WALL, Blocks.SANDSTONE,
            Blocks.CUT_SANDSTONE, Blocks.SANDSTONE_WALL, 300, Blocks.SANDSTONE_WALL);

    public static final RoadStyle TRACK = new RoadStyle("track", 1.0, 1.0, 2.0,
            new Block[]{Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.GRAVEL},
            new Block[]{},
            new Block[]{Blocks.DIRT_PATH},
            new Block[]{},
            new Block[]{Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK},
            Blocks.DIRT, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_LOG,
            Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE_WALL, 400, Blocks.SPRUCE_FENCE);

    public static RoadStyle forCulture(String culture) {
        if (culture == null) return ROMAN;
        return switch (culture) {
            case "roman" -> ROMAN;
            case "greek" -> GREEK;
            default -> TRACK;
        };
    }

    public static RoadStyle byId(String id) {
        return switch (id) {
            case "greek" -> GREEK;
            case "egyptian" -> EGYPTIAN;
            case "track" -> TRACK;
            default -> ROMAN;
        };
    }

    /** Rank for "which end builds the road": the more developed style lays the whole road. */
    public int rank() {
        return switch (id) {
            case "roman" -> 3;
            case "greek" -> 2;
            default -> 1;
        };
    }
}
