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

    /** Streets of Carthage: worn slabs of limestone and terracotta between sandstone kerbs. */
    public static final RoadStyle PUNIC = new RoadStyle("punic", 1.5, 2.5, 3.5,
            new Block[]{Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.GRANITE, Blocks.SANDSTONE},
            new Block[]{Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SANDSTONE_SLAB, Blocks.GRANITE_SLAB},
            new Block[]{Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE},
            new Block[]{Blocks.CUT_SANDSTONE_SLAB, Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.CUT_SANDSTONE_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.COARSE_DIRT},
            Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE_WALL, Blocks.SANDSTONE,
            Blocks.CUT_SANDSTONE, Blocks.SANDSTONE_WALL, 300, Blocks.SANDSTONE_WALL);

    /** Tracks of the steppe people between their felt houses and timber walls. */
    public static final RoadStyle SCYTHIAN = new RoadStyle("scythian", 1.5, 2.5, 3.5,
            new Block[]{Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.PACKED_MUD},
            new Block[]{Blocks.SPRUCE_SLAB, Blocks.ANDESITE_SLAB},
            new Block[]{Blocks.ANDESITE, Blocks.COARSE_DIRT, Blocks.COBBLESTONE, Blocks.COARSE_DIRT},
            new Block[]{Blocks.ANDESITE_SLAB, Blocks.COBBLESTONE_SLAB, Blocks.ANDESITE_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.COARSE_DIRT},
            Blocks.COARSE_DIRT, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PLANKS,
            Blocks.ANDESITE, Blocks.DARK_OAK_FENCE, 300, Blocks.DARK_OAK_FENCE);

    /** Paved streets of the Dacian mountain city: andesite blocks between kerbs. */
    public static final RoadStyle THRACIAN = new RoadStyle("thracian", 1.5, 2.5, 3.5,
            new Block[]{Blocks.POLISHED_ANDESITE, Blocks.ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.ANDESITE},
            new Block[]{Blocks.POLISHED_ANDESITE_SLAB, Blocks.ANDESITE_SLAB},
            new Block[]{Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS},
            new Block[]{Blocks.STONE_BRICK_SLAB, Blocks.POLISHED_ANDESITE_SLAB},
            new Block[]{Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.GRAVEL},
            Blocks.ANDESITE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PLANKS,
            Blocks.POLISHED_ANDESITE, Blocks.ANDESITE_WALL, 300, Blocks.ANDESITE_WALL);

    /** Streets of the Illyrian rock cities: slabs and rubble of travertine. */
    public static final RoadStyle ILLYRIAN = new RoadStyle("illyrian", 1.5, 2.5, 3.5,
            new Block[]{own("travertine_tiles", Blocks.SMOOTH_SANDSTONE), own("travertine", Blocks.SANDSTONE), own("polished_travertine", Blocks.SMOOTH_SANDSTONE), own("travertine", Blocks.SANDSTONE)},
            new Block[]{own("travertine_tile_slab", Blocks.SMOOTH_SANDSTONE_SLAB), own("travertine_slab", Blocks.SANDSTONE_SLAB)},
            new Block[]{own("cobbled_travertine", Blocks.COBBLESTONE), own("travertine_bricks", Blocks.CUT_SANDSTONE), own("cobbled_travertine", Blocks.COBBLESTONE)},
            new Block[]{own("cobbled_travertine_slab", Blocks.COBBLESTONE_SLAB), own("travertine_brick_slab", Blocks.CUT_SANDSTONE_SLAB)},
            new Block[]{Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.GRAVEL},
            Blocks.COBBLESTONE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PLANKS,
            own("travertine_bricks", Blocks.CUT_SANDSTONE), own("travertine_brick_wall", Blocks.SANDSTONE_WALL), 300, own("travertine_brick_wall", Blocks.SANDSTONE_WALL));

    /** Ways between the halls of a Germanic king: trodden earth and planks over the wet. */
    public static final RoadStyle GERMANIC = new RoadStyle("germanic", 1.5, 2.5, 3.5,
            new Block[]{Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.DIRT_PATH, Blocks.SPRUCE_PLANKS, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.DIRT_PATH},
            new Block[]{Blocks.SPRUCE_SLAB, Blocks.SPRUCE_SLAB, Blocks.DARK_OAK_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.MOSSY_COBBLESTONE, Blocks.COARSE_DIRT, Blocks.PODZOL},
            new Block[]{Blocks.SPRUCE_SLAB, Blocks.COBBLESTONE_SLAB, Blocks.SPRUCE_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.PODZOL, Blocks.COARSE_DIRT},
            Blocks.COARSE_DIRT, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PLANKS,
            Blocks.COBBLESTONE, Blocks.SPRUCE_FENCE, 300, Blocks.SPRUCE_FENCE);

    /** Streets of a Gallic oppidum: trodden earth and gravel, edged with rubble. */
    public static final RoadStyle GALLIC = new RoadStyle("gallic", 1.5, 2.5, 3.5,
            new Block[]{Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.DIRT_PATH},
            new Block[]{Blocks.COBBLESTONE_SLAB, Blocks.ANDESITE_SLAB, Blocks.COBBLESTONE_SLAB},
            new Block[]{Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE},
            new Block[]{Blocks.COBBLESTONE_SLAB, Blocks.ANDESITE_SLAB, Blocks.COBBLESTONE_SLAB},
            new Block[]{Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.COARSE_DIRT},
            Blocks.COBBLESTONE, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_FENCE, Blocks.OAK_PLANKS,
            Blocks.COBBLESTONE, Blocks.OAK_FENCE, 300, Blocks.OAK_FENCE);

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
            case "punic" -> PUNIC;
            case "gallic" -> GALLIC;
            case "germanic" -> GERMANIC;
            case "scythian" -> SCYTHIAN;
            case "thracian" -> THRACIAN;
            case "illyrian" -> ILLYRIAN;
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

    /** A block of Nature's Spirit, or the vanilla one that comes closest. */
    public static Block own(String id, Block otherwise) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("natures_spirit", id)).orElse(otherwise);
    }
}
