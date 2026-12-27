package io.github.iixtapout.rebuildrome.town;

import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** What a building costs, counted from its blueprint; for an upgrade only what differs from the level before. */
public final class BuildCost {
    private BuildCost() {}

    private static final Map<String, TownRules.Cost> KNOWN = new java.util.concurrent.ConcurrentHashMap<>();
    /** Earth, plants and other things that come with the place. */
    private static final Set<String> FREE = Set.of("grass_block", "dirt", "coarse_dirt", "podzol", "dirt_path", "farmland", "water", "rooted_dirt", "moss_block", "moss_carpet", "snow", "mud", "ice");
    /** Pieces of finer things one coin pays for. */
    private static final int PER_COIN = 24;

    static void clear() { KNOWN.clear(); }

    /**
     * @param path blueprint below {@code blueprints/}, without {@code .blueprint}
     * @param from the level that stands there now, or null
     */
    public static TownRules.Cost of(String path, String from) {
        return KNOWN.computeIfAbsent(path + "|" + from, k -> {
            Blueprint b = BlueprintLocator.load(path + ".blueprint").orElse(null);
            Blueprint old = from == null ? null : BlueprintLocator.load(from + ".blueprint").orElse(null);
            return b == null ? TownRules.Cost.FREE : count(b, old);
        });
    }

    private static TownRules.Cost count(Blueprint b, Blueprint old) {
        if (old != null && (old.sizeX() != b.sizeX() || old.sizeZ() != b.sizeZ())) old = null;
        Map<Integer, String> texture = new HashMap<>();                       // parts of Domum Ornamentum are what they are cut from
        for (CompoundTag te : b.tileEntities()) {
            CompoundTag t = te.getCompound("textureData");
            for (String k : t.getAllKeys()) {
                if (!t.contains(k, Tag.TAG_STRING)) continue;
                texture.put((te.getShort("y") * b.sizeZ() + te.getShort("z")) * b.sizeX() + te.getShort("x"), t.getString(k));
                break;
            }
        }
        double[] stuff = new double[4];
        int fine = 0, blocks = 0;
        for (int y = 0; y < b.sizeY(); y++) for (int z = 0; z < b.sizeZ(); z++) for (int x = 0; x < b.sizeX(); x++) {
            String id = b.blockId(x, y, z);
            if (BlueprintPlacer.classify(id) != BlueprintPlacer.Kind.NORMAL || id.endsWith(":air")) continue;
            if (old != null && y < old.sizeY() && old.blockId(x, y, z).equals(id)) continue;
            String real = texture.getOrDefault((y * b.sizeZ() + z) * b.sizeX() + x, id);
            String name = real.substring(real.indexOf(':') + 1);
            if (FREE.contains(name) || name.contains("leaves") || name.contains("grass") || name.contains("flower") && !name.contains("pot") || name.contains("fern") || name.contains("vine")) continue;
            blocks++;
            Stuff s = kind(real, name);
            double part = id.startsWith("domum_ornamentum:") || name.endsWith("_slab") ? 0.5 : 1;
            if (s == null) fine++;
            else stuff[s.ordinal()] += part;
        }
        TownRules.Cost raw = new TownRules.Cost((int) stuff[0], (int) stuff[1], (int) stuff[2], (int) stuff[3], (int) Math.ceil(fine / (double) PER_COIN), blocks);
        return raw.times(TownRules.SHARE, null);
    }

    /** By what the goods list says, otherwise by its name; null = something finer that is paid for. */
    static Stuff kind(String id, String name) {
        Materials.Worth w = Materials.INSTANCE.of(id);
        if (w != null) return w.stuff();
        if (name.contains("glass") || name.contains("lantern") || name.contains("torch") || name.contains("carpet") || name.contains("wool") || name.contains("banner") || name.contains("candle")
                || name.contains("sconce") || name.contains("chain") || name.contains("bars") || name.contains("bed") || name.contains("pot") || name.contains("copper") || name.contains("gold")
                || name.contains("gilded") || name.contains("iron")) return null;
        if (name.contains("marble") || name.contains("quartz") || name.contains("calcite") || name.contains("chalk") || name.contains("diorite")) return Stuff.MARBLE;
        if (name.contains("terracotta") || name.contains("mud") || name.contains("clay") || name.contains("kaolin") || name.contains("concrete") || name.contains("shingle")
                || name.endsWith("bricks") && !name.contains("stone") && !name.contains("tuff") && !name.contains("travertine") || name.startsWith("brick")) return Stuff.BRICK;
        if (name.contains("planks") || name.contains("log") || name.contains("wood") || name.contains("fence") || name.contains("trapdoor") || name.contains("door") || name.contains("barrel")
                || name.contains("chest") || name.contains("oak") || name.contains("spruce") || name.contains("birch") || name.contains("cypress") || name.contains("ladder") || name.contains("table")
                || name.contains("loom") || name.contains("shelf") || name.contains("rack")) return Stuff.WOOD;
        if (name.contains("stone") || name.contains("andesite") || name.contains("granite") || name.contains("tuff") || name.contains("travertine") || name.contains("gravel") || name.contains("sand")
                || name.contains("cobble") || name.contains("deepslate") || name.contains("basalt") || name.contains("porphyr")) return Stuff.STONE;
        return null;
    }
}
