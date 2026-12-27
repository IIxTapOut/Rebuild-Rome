package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.road.RoadStyle;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a planned city is made of, by people: paving, steps, masonry of terraces and footings, the square, the pieces of the
 * wall and the plants of its gardens. The plan itself is the same for all.
 *
 * @param road     paving, kerb, tracks and lantern posts of the streets
 * @param step     stairs where a street climbs, {@code threshold} before the doors
 * @param masonry  courses of terrace walls and footings, the first most often
 * @param parapet  wall block along a street above a terrace
 * @param border   edge of the market square, {@code joint} its grid, {@code field} the two kinds of its fields
 * @param pieces   folder of the wall pieces below {@code blueprints/} (murus, turris, turris_angularis, turris_angularis_interna, porta)
 * @param soil     cover of bare rock between the houses
 * @param palms    date palms and tamarisks in the gardens instead of cypresses and olives
 * @param rich     no wild corner is left inside the walls: pavements, lawns and clipped hedges (Rome)
 */
public record CityStyle(RoadStyle road, Block step, Block threshold, List<Block> masonry, Block parapet, Block border, Block joint, Block[] field,
                        String pieces, Block soil, boolean palms, boolean rich) {

    private CityStyle(RoadStyle road, Block step, Block threshold, List<Block> masonry, Block parapet, Block border, Block joint, Block[] field, String pieces, Block soil, boolean palms) {
        this(road, step, threshold, masonry, parapet, border, joint, field, pieces, soil, palms, false);
    }

    public static final CityStyle ROMAN = new CityStyle(RoadStyle.ROMAN, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.POLISHED_ANDESITE,
            List.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS), Blocks.STONE_BRICK_WALL,
            Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, new Block[]{Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE}, "rebuildrome/roma/walls", Blocks.GRASS_BLOCK, false);

    /** Rome herself: pavements of travertine, lawns that are green in every land. */
    public static final CityStyle ROME = new CityStyle(ROMAN.road, ROMAN.step, ROMAN.threshold, ROMAN.masonry, ROMAN.parapet, own("travertine_tiles", Blocks.SMOOTH_SANDSTONE), own("polished_travertine", Blocks.CUT_SANDSTONE),
            new Block[]{own("polished_travertine", Blocks.SMOOTH_SANDSTONE), own("travertine_tiles", Blocks.CUT_SANDSTONE)}, ROMAN.pieces, Blocks.MOSS_BLOCK, false, true);

    public static final CityStyle EGYPTIAN = new CityStyle(RoadStyle.EGYPTIAN, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE,
            List.of(Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE), Blocks.SANDSTONE_WALL,
            Blocks.CUT_SANDSTONE, own("blue_kaolin", Blocks.LAPIS_BLOCK), new Block[]{Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE}, "rebuildrome/egypt/walls", Blocks.SAND, true);

    public static final CityStyle GREEK = new CityStyle(RoadStyle.GREEK, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.SMOOTH_QUARTZ,
            List.of(Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE), Blocks.DIORITE_WALL,
            Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_BLOCK, new Block[]{Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE}, "rebuildrome/greece/walls", Blocks.GRASS_BLOCK, false);

    public static final CityStyle PUNIC = new CityStyle(RoadStyle.PUNIC, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE,
            List.of(Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE), Blocks.SANDSTONE_WALL,
            Blocks.CUT_SANDSTONE, own("purple_kaolin", Blocks.PURPLE_TERRACOTTA), new Block[]{Blocks.SMOOTH_SANDSTONE, Blocks.TERRACOTTA}, "rebuildrome/carthage/walls", Blocks.GRASS_BLOCK, true);

    public static final CityStyle GALLIC = new CityStyle(RoadStyle.GALLIC, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE,
            List.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STRIPPED_OAK_LOG), Blocks.COBBLESTONE_WALL,
            Blocks.COBBLESTONE, Blocks.GRAVEL, new Block[]{Blocks.DIRT_PATH, Blocks.COARSE_DIRT}, "rebuildrome/gallia/walls", Blocks.GRASS_BLOCK, false);

    public static final CityStyle GERMANIC = new CityStyle(RoadStyle.GERMANIC, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS,
            List.of(Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_LOG, Blocks.COBBLESTONE), Blocks.SPRUCE_FENCE,
            Blocks.COBBLESTONE, Blocks.COARSE_DIRT, new Block[]{Blocks.DIRT_PATH, Blocks.COARSE_DIRT}, "rebuildrome/germania/walls", Blocks.GRASS_BLOCK, false);

    public static final CityStyle SCYTHIAN = new CityStyle(RoadStyle.SCYTHIAN, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS,
            List.of(Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_LOG, Blocks.ANDESITE), Blocks.DARK_OAK_FENCE,
            Blocks.ANDESITE, Blocks.COARSE_DIRT, new Block[]{Blocks.DIRT_PATH, Blocks.PACKED_MUD}, "rebuildrome/scythia/walls", Blocks.GRASS_BLOCK, false);

    public static final CityStyle THRACIAN = new CityStyle(RoadStyle.THRACIAN, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.POLISHED_ANDESITE,
            List.of(Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.ANDESITE), Blocks.ANDESITE_WALL,
            Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, new Block[]{Blocks.ANDESITE, Blocks.GRAVEL}, "rebuildrome/thracia/walls", Blocks.GRASS_BLOCK, false);

    public static final CityStyle ILLYRIAN = new CityStyle(RoadStyle.ILLYRIAN, own("travertine_brick_stairs", Blocks.SMOOTH_SANDSTONE_STAIRS), own("travertine_bricks", Blocks.CUT_SANDSTONE),
            List.of(own("cobbled_travertine", Blocks.COBBLESTONE), own("travertine_bricks", Blocks.CUT_SANDSTONE), own("travertine", Blocks.SANDSTONE)), own("travertine_brick_wall", Blocks.SANDSTONE_WALL),
            own("travertine_bricks", Blocks.CUT_SANDSTONE), own("polished_travertine", Blocks.SMOOTH_SANDSTONE), new Block[]{own("travertine", Blocks.SANDSTONE), Blocks.GRAVEL}, "rebuildrome/illyria/walls", Blocks.GRASS_BLOCK, false);

    private static final Map<String, CityStyle> ALL = Map.of("egyptian", EGYPTIAN, "greek", GREEK, "carthaginian", PUNIC, "gallic", GALLIC, "germanic", GERMANIC,
            "scythian", SCYTHIAN, "thracian", THRACIAN, "illyrian", ILLYRIAN, "rome", ROME);

    public static CityStyle of(String people) {
        CityStyle chosen = CityCatalog.INSTANCE.style(people);
        return chosen != null ? chosen : named(people);
    }

    static CityStyle named(String name) { return ALL.getOrDefault(name, ROMAN); }

    /** The same without a wild corner. */
    CityStyle tended() { return rich ? this : new CityStyle(road, step, threshold, masonry, parapet, border, joint, field, pieces, soil, palms, true); }

    private static Block own(String id, Block otherwise) { return RoadStyle.own(id, otherwise); }

    /** Every block the works of this people lay: columns of the city that show one of them are its own. */
    Set<Block> blocks() {
        Set<Block> s = new HashSet<>(masonry);
        s.addAll(List.of(step, threshold, border, joint, field[0], field[1]));
        for (Block[] of : new Block[][]{road.paveBlocks(), road.curbBlocks(), road.shoulderBlocks()}) s.addAll(List.of(of));
        return s;
    }

    /** A stone of a terrace wall or a footing. */
    net.minecraft.world.level.block.state.BlockState masonry(int x, int y, int z) {
        int h = Math.floorMod((x * 73856093) ^ (y * 19349663) ^ (z * 83492791), 13);
        return masonry.get(h == 0 ? 1 : h == 1 ? 2 : 0).defaultBlockState();
    }
}
