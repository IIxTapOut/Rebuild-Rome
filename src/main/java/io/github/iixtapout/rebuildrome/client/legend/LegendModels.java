package io.github.iixtapout.rebuildrome.client.legend;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.tomb.Legend;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * Legendary weapons are ordinary weapons of other mods underneath, so that they fight like them; to the eye they are pieces of their own:
 * whoever carries the mark of a legend is drawn with {@code models/item/legend/<id>.json}.
 */
public final class LegendModels {
    private LegendModels() {}

    /** Legend → the items that may carry it (armour: from before 24.12.2026, when it got items of its own). */
    private static final Map<String, String> OF = Map.ofEntries(Map.entry("gladius_romuli", "antiquelegacy:iron_gladius"), Map.entry("spatha_brenni", "antiquelegacy:iron_celtic_sword"),
            Map.entry("harpe_persei", "antiquelegacy:iron_sica"), Map.entry("hasta_achillis", "antiquelegacy:iron_doru"), Map.entry("rhomphaia_zalmoxis", "antiquelegacy:iron_rhomphaia"),
            Map.entry("ancile", "antiquelegacy:bronze_republic_scutum"), Map.entry("arcus_ulixis", "minecraft:bow"), Map.entry("galea_plutonis", "antiquelegacy:bronze_phrygian_helmet"),
            Map.entry("cassis_ateae", "antiquelegacy:kuban_helmet"), Map.entry("leonis_pellis", "antiquelegacy:linothorax"), Map.entry("talaria", "antiquelegacy:sandals"));

    private static ModelResourceLocation model(String legend) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "item/legend/" + legend));
    }

    public static void register(ModelEvent.RegisterAdditional e) { OF.keySet().forEach(id -> e.register(model(id))); }

    public static void baked(ModelEvent.ModifyBakingResult e) {
        Map<String, BakedModel> own = new HashMap<>();
        OF.keySet().forEach(id -> { BakedModel m = e.getModels().get(model(id)); if (m != null) own.put(id, m); });
        for (String item : new HashSet<>(OF.values()))
            e.getModels().computeIfPresent(ModelResourceLocation.inventory(ResourceLocation.parse(item)), (k, plain) -> new Marked(plain, own));
    }

    private static final class Marked extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        Marked(BakedModel plain, Map<String, BakedModel> own) {
            super(plain);
            overrides = new ItemOverrides() {
                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level, LivingEntity holder, int seed) {
                    String id = Legend.of(stack);
                    BakedModel m = id == null ? null : own.get(id);
                    if (m == null) m = plain;
                    return m.getOverrides().resolve(m, stack, level, holder, seed);
                }
            };
        }

        @Override public ItemOverrides getOverrides() { return overrides; }
    }
}
