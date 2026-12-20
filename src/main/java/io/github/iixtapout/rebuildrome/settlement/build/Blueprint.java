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

    private Blueprint(String name, int sx, int sy, int sz, List<CompoundTag> palette, short[] blocks,
                      List<CompoundTag> tileEntities, int groundLevel) {
        this.name = name;
        this.sizeX = sx;
        this.sizeY = sy;
        this.sizeZ = sz;
        this.palette = palette;
        this.blocks = blocks;
        this.tileEntities = tileEntities;
        this.groundLevel = groundLevel;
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
        return new Blueprint(name, sx, sy, sz, palette, blocks, tes, ground);
    }

    public String name() { return name; }
    public int sizeX() { return sizeX; }
    public int sizeY() { return sizeY; }
    public int sizeZ() { return sizeZ; }
    public int groundLevel() { return groundLevel; }
    public List<CompoundTag> palette() { return palette; }
    public List<CompoundTag> tileEntities() { return tileEntities; }

    /** Palette index at a relative position. */
    public int paletteIndex(int x, int y, int z) {
        return blocks[(y * sizeZ + z) * sizeX + x] & 0xFFFF;
    }

    public String blockId(int x, int y, int z) {
        return palette.get(paletteIndex(x, y, z)).getString("Name");
    }
}
