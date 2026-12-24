package io.github.iixtapout.rebuildrome.settlement.build;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only view of a Structurize ".blueprint" file (the format used by all MineColonies style packs).
 * We read the documented file format ourselves instead of using Structurize internals, so AI settlements
 * can reuse every installed style pack without creating colonies.
 *
 * Layout: palette of block-state tags, block indices packed as two shorts per int (order y → z → x),
 * tile entities with relative x/y/z, optional_data.structurize.primary_offset = anchor; ground level is the
 * layer directly below the anchor.
 */
public final class Blueprint {
    private final String name;
    private final int sizeX, sizeY, sizeZ;
    private final List<CompoundTag> palette;
    private final short[] blocks;
    private final List<CompoundTag> tileEntities;
    private final int groundLevel;
    private final int[] anchor;
    private final List<int[]> spots = new ArrayList<>();

    private Blueprint(String name, int sx, int sy, int sz, List<CompoundTag> palette, short[] blocks,
                      List<CompoundTag> tileEntities, int groundLevel, int[] anchor) {
        this.name = name;
        this.sizeX = sx;
        this.sizeY = sy;
        this.sizeZ = sz;
        this.palette = palette;
        this.blocks = blocks;
        this.tileEntities = tileEntities;
        this.groundLevel = groundLevel;
        this.anchor = anchor;
    }

    public static Blueprint read(String name, InputStream in) throws IOException {
        CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        return fromTag(name, tag);
    }

    public static Blueprint fromTag(String name, CompoundTag tag) {
        int sx = tag.getShort("size_x"), sy = tag.getShort("size_y"), sz = tag.getShort("size_z");

        List<CompoundTag> palette = new ArrayList<>();
        ListTag pal = tag.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < pal.size(); i++) palette.add(pal.getCompound(i));

        int[] packed = tag.getIntArray("blocks");
        short[] blocks = new short[sx * sy * sz];
        for (int i = 0; i < blocks.length; i++) {
            int word = packed[i / 2];
            blocks[i] = (short) ((i % 2 == 0) ? (word >> 16) : word);
        }

        List<CompoundTag> tes = new ArrayList<>();
        ListTag teList = tag.getList("tile_entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < teList.size(); i++) tes.add(teList.getCompound(i));

        int ground = 0;
        CompoundTag opt = tag.getCompound("optional_data").getCompound("structurize");
        if (opt.contains("primary_offset")) {
            ground = Math.max(0, opt.getCompound("primary_offset").getInt("y") - 1);
        }
        CompoundTag at = opt.getCompound("primary_offset");
        int[] anchor = opt.contains("primary_offset") ? new int[]{at.getInt("x"), at.getInt("y"), at.getInt("z")} : new int[]{sx / 2, 0, sz / 2};
        Blueprint b = new Blueprint(name, sx, sy, sz, palette, blocks, tes, ground, anchor);
        for (Tag t : tag.getCompound("optional_data").getCompound("rebuildrome").getList("spots", Tag.TAG_INT_ARRAY))
            if (((net.minecraft.nbt.IntArrayTag) t).getAsIntArray() instanceof int[] a && a.length == 5) b.spots.add(a);
        return b;
    }

    /** Places for the townspeople: {kind, x, y, z, yaw} (tools/roma/squares.py, life/Spot). */
    public List<int[]> spots() { return spots; }

    public String name() { return name; }
    public int sizeX() { return sizeX; }
    public int sizeY() { return sizeY; }
    public int sizeZ() { return sizeZ; }
    public int groundLevel() { return groundLevel; }
    /** The block Structurize puts at the position of a build order: {x, y, z}. */
    public int[] anchor() { return anchor; }
    public List<CompoundTag> palette() { return palette; }
    public List<CompoundTag> tileEntities() { return tileEntities; }

    /** Changes whenever the building is redrawn: hash over size and block ids. */
    public int print() {
        int h = 31 * (31 * sizeX + sizeY) + sizeZ;
        int[] ids = palette.stream().mapToInt(t -> t.getString("Name").hashCode()).toArray();
        for (short b : blocks) h = 31 * h + ids[b & 0xFFFF];
        return h;
    }

    /** Palette index at a relative position. */
    public int paletteIndex(int x, int y, int z) {
        return blocks[(y * sizeZ + z) * sizeX + x] & 0xFFFF;
    }

    /**
     * Packs whose buildings all show their front to the south (portico, gate, open workshop). Their doors do not tell: smithies and
     * halls have none, and the door nearest to the edge is often the one into the back yard.
     */
    private static final List<String> FRONT_SOUTH = List.of("rebuildrome/", "minecolonies/ancientathens/");

    private boolean southFront() { return FRONT_SOUTH.stream().anyMatch(name::startsWith); }

    /**
     * Main entrance: the door closest to the footprint edge (to the front, if that is known) on the two layers above ground level, as
     * {x, y, z, side} with side 0 north, 1 east, 2 south, 3 west; null if the blueprint has no door there.
     */
    public int[] entrance() {
        int[] best = null;
        int bestDist = Integer.MAX_VALUE;
        boolean south = southFront();
        for (int y = groundLevel + 1; y <= Math.min(sizeY - 1, groundLevel + 2); y++)
            for (int z = 0; z < sizeZ; z++)
                for (int x = 0; x < sizeX; x++) {
                    String id = blockId(x, y, z);
                    if (!id.contains("door") || id.contains("trapdoor")) continue;
                    int[] dist = {z, sizeX - 1 - x, sizeZ - 1 - z, x};
                    for (int s = 0; s < 4; s++)
                        if (dist[s] < bestDist && (!south || s == 2)) { bestDist = dist[s]; best = new int[]{x, y, z, s}; }
                }
        return best;
    }

    /** The side people come in from, -1 if nothing tells. */
    public int entranceSide() {
        if (southFront()) return 2;
        int[] e = entrance();
        return e == null ? -1 : e[3];
    }

    public String blockId(int x, int y, int z) {
        return palette.get(paletteIndex(x, y, z)).getString("Name");
    }
}
