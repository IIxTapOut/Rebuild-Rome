package io.github.iixtapout.rebuildrome.settlement.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * Which blueprints a culture's settlements use (data/rebuildrome/rebuildrome/blueprint_pools/<culture>.json).
 * Paths are relative to {@code style}; leveled entries exist as path1..path5.blueprint.
 */
public record BlueprintPool(String style, List<Entry> landmarks, List<Entry> buildings, List<Entry> fillers,
                            Optional<String> plazaCenter, List<String> plazaDecor,
                            List<ResourceLocation> roadBlocks, List<ResourceLocation> plazaBlocks) {

    public record Entry(String path, String role, int weight, int minTier, boolean leveled) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("path").forGetter(Entry::path),
                Codec.STRING.optionalFieldOf("role", "residential").forGetter(Entry::role),
                Codec.INT.optionalFieldOf("weight", 1).forGetter(Entry::weight),
                Codec.INT.optionalFieldOf("min_tier", 1).forGetter(Entry::minTier),
                Codec.BOOL.optionalFieldOf("leveled", true).forGetter(Entry::leveled)
        ).apply(i, Entry::new));

        /** Full blueprint path for a level (ignored for unleveled entries). */
        public String file(String style, int level) {
            return style + "/" + path + (leveled ? String.valueOf(level) : "") + ".blueprint";
        }
    }

    public static final Codec<BlueprintPool> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("style").forGetter(BlueprintPool::style),
            Entry.CODEC.listOf().optionalFieldOf("landmarks", List.of()).forGetter(BlueprintPool::landmarks),
            Entry.CODEC.listOf().fieldOf("buildings").forGetter(BlueprintPool::buildings),
            Entry.CODEC.listOf().optionalFieldOf("fillers", List.of()).forGetter(BlueprintPool::fillers),
            Codec.STRING.optionalFieldOf("plaza_center").forGetter(BlueprintPool::plazaCenter),
            Codec.STRING.listOf().optionalFieldOf("plaza_decor", List.of()).forGetter(BlueprintPool::plazaDecor),
            ResourceLocation.CODEC.listOf().optionalFieldOf("road_blocks", List.of()).forGetter(BlueprintPool::roadBlocks),
            ResourceLocation.CODEC.listOf().optionalFieldOf("plaza_blocks", List.of()).forGetter(BlueprintPool::plazaBlocks)
    ).apply(i, BlueprintPool::new));
}
