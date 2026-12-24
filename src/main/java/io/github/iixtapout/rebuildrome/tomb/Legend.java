package io.github.iixtapout.rebuildrome.tomb;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A legendary weapon or piece of armour, from {@code data/<ns>/rebuildrome/legends/*.json}. There is only one of each
 * in a world. Texts: {@code rebuildrome.legend.<id>}, {@code ….story} and {@code ….power}.
 *
 * @param item       gear spec as for soldiers (item, dye, decorations)
 * @param tombs      kinds of tombs it belongs to
 * @param power      what it can do, see {@link LegendPowers}; empty if attributes and enchantments are all
 * @param attributes additions to the attributes of the item ({@code "+3"} style numbers; ids ending in {@code %} multiply)
 */
public record Legend(String id, String item, List<String> tombs, String power, Map<String, Double> attributes, Map<String, Integer> enchantments) {
    public static final String KEY = "rebuildrome_legend";

    private record Data(String item, List<String> tombs, String power, Map<String, Double> attributes, Map<String, Integer> enchantments) {
        static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("item").forGetter(Data::item),
                Codec.STRING.listOf().fieldOf("tombs").forGetter(Data::tombs),
                Codec.STRING.optionalFieldOf("power", "").forGetter(Data::power),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("attributes", Map.of()).forGetter(Data::attributes),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("enchantments", Map.of()).forGetter(Data::enchantments)
        ).apply(i, Data::new));
    }

    /** The finished piece with name, story and powers. */
    public ItemStack stack(HolderLookup.Provider registries) {
        ItemStack s = UnitOutfitter.stack(item);
        if (s.isEmpty()) return s;
        s.set(DataComponents.CUSTOM_NAME, Component.translatable("rebuildrome.legend." + id).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.translatable("rebuildrome.legend." + id + ".story").withStyle(st -> st.withItalic(true).withColor(ChatFormatting.GRAY)));
        lore.add(Component.translatable("rebuildrome.legend." + id + ".power").withStyle(st -> st.withItalic(false).withColor(0xE0A93A)));
        s.set(DataComponents.LORE, new ItemLore(lore));
        s.set(DataComponents.RARITY, Rarity.EPIC);
        s.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);                  // the violet shimmer would drown their own colours
        s.set(DataComponents.FIRE_RESISTANT, net.minecraft.util.Unit.INSTANCE);
        CompoundTag t = new CompoundTag();
        t.putString(KEY, id);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        EquipmentSlot slot = slot(s);
        var mods = s.getAttributeModifiers();
        for (var b : bonuses()) mods = mods.withModifierAdded(b.attribute(), b.modifier(), EquipmentSlotGroup.bySlot(slot));
        s.set(DataComponents.ATTRIBUTE_MODIFIERS, mods);
        if (!enchantments.isEmpty()) {
            var all = registries.lookupOrThrow(Registries.ENCHANTMENT);
            var m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            enchantments.forEach((k, v) -> all.get(ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(k))).ifPresent(h -> m.set(h, v)));
            s.set(DataComponents.ENCHANTMENTS, m.toImmutable());
        }
        return s;
    }

    private static EquipmentSlot slot(ItemStack s) {
        return s.getEquipmentSlot() != null ? s.getEquipmentSlot() : s.getItem() instanceof net.minecraft.world.item.Equipable e ? e.getEquipmentSlot() : EquipmentSlot.MAINHAND;
    }

    private record AttributeBonus(Holder<Attribute> attribute, AttributeModifier modifier) {}

    private List<AttributeBonus> bonuses() {
        List<AttributeBonus> l = new ArrayList<>();
        for (var e : attributes.entrySet()) {
            boolean share = e.getKey().endsWith("%");
            var attr = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse(share ? e.getKey().substring(0, e.getKey().length() - 1) : e.getKey()));
            if (attr.isEmpty()) { RebuildRome.LOGGER.warn("Legend {}: no attribute {}", id, e.getKey()); continue; }
            l.add(new AttributeBonus(attr.get(), new AttributeModifier(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "legend/" + id + "/" + attr.get().getRegisteredName().replaceAll(".*[:.]", "")), e.getValue(),
                    share ? AttributeModifier.Operation.ADD_MULTIPLIED_BASE : AttributeModifier.Operation.ADD_VALUE)));
        }
        return l;
    }

    /**
     * Epic Knights writes the attributes of two-handed weapons anew whenever the other hand is filled or emptied, even while
     * the weapon only lies in the bag. What the legend adds comes back here; on an untouched piece it is there already and stays single.
     */
    public static void onModifiers(ItemAttributeModifierEvent event) {
        String id = of(event.getItemStack());
        Legend l = id == null ? null : Registry.INSTANCE.all().get(id);
        if (l == null) return;
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot(event.getItemStack()));
        for (var b : l.bonuses()) event.addModifier(b.attribute(), b.modifier(), group);
    }

    /** Which legend this is, null for ordinary things. */
    public static String of(ItemStack s) {
        if (s.isEmpty()) return null;
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        if (d == null || !d.contains(KEY)) return null;
        return d.copyTag().getString(KEY);
    }

    /** The power of what is worn or held there, empty if none. */
    public static String power(LivingEntity e, EquipmentSlot slot) {
        String id = of(e.getItemBySlot(slot));
        Legend l = id == null ? null : Registry.INSTANCE.all().get(id);
        return l == null ? "" : l.power;
    }

    public static final class Registry extends SimpleJsonResourceReloadListener {
        public static final Registry INSTANCE = new Registry();
        private Map<String, Legend> all = Map.of();

        private Registry() { super(new Gson(), "rebuildrome/legends"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, Legend> m = new TreeMap<>();
            files.forEach((id, json) -> Data.CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(err -> RebuildRome.LOGGER.error("Invalid legend {}: {}", id, err))
                    .ifPresent(d -> m.put(id.getPath(), new Legend(id.getPath(), d.item, d.tombs, d.power, d.attributes, d.enchantments))));
            all = java.util.Collections.unmodifiableMap(m);
        }

        public Map<String, Legend> all() { return all; }
    }
}
