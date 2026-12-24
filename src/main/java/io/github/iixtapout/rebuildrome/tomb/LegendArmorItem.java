package io.github.iixtapout.rebuildrome.tomb;

import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/** Armour of the old heroes with a shape of its own (client/legend/LegendArmorModel, pictures from tools/legends.py). */
public final class LegendArmorItem extends ArmorItem {
    private final ResourceLocation texture;

    public LegendArmorItem(String id, Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
        texture = ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "textures/models/armor/legend/" + id + ".png");
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) { return texture; }
}
