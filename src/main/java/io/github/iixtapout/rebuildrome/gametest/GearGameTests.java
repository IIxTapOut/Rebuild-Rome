package io.github.iixtapout.rebuildrome.gametest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Balanced ancient gear (pack/config/antiquelegacy, tools/balance_gear.py) and decorated gear specs. */
@GameTestHolder(RebuildRome.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GearGameTests {

    private static double sum(ItemStack stack, Holder<Attribute> attr) {
        double[] v = {0};
        for (var e : stack.getItem().getDefaultAttributeModifiers().modifiers())
            if (e.attribute().value() == attr.value()) v[0] += e.modifier().amount();
        // some items only fill the component
        var comp = stack.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
        if (v[0] == 0 && comp != null) for (var e : comp.modifiers()) if (e.attribute().value() == attr.value()) v[0] += e.modifier().amount();
        return v[0];
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    @GameTest(template = "empty_small")
    public static void ancient_gear_is_worth_wearing(GameTestHelper helper) {
        double segmentata = sum(item("antiquelegacy:segmentata"), Attributes.ARMOR);
        double diamond = sum(new ItemStack(Items.DIAMOND_CHESTPLATE), Attributes.ARMOR);
        double toughSeg = sum(item("antiquelegacy:segmentata"), Attributes.ARMOR_TOUGHNESS);
        double gladius = sum(item("antiquelegacy:iron_gladius"), Attributes.ATTACK_DAMAGE);
        double diamondSword = sum(new ItemStack(Items.DIAMOND_SWORD), Attributes.ATTACK_DAMAGE);
        double gilded = sum(item("antiquelegacy:gilded_gallea"), Attributes.ARMOR_TOUGHNESS);
        RebuildRome.LOGGER.info("[GameTest] gear: segmentata {} (tough {}) vs diamond {}, gladius {} vs diamond sword {}, gilded galea tough {}",
                segmentata, toughSeg, diamond, gladius, diamondSword, gilded);
        helper.assertTrue(segmentata >= diamond, "segmentata weaker than diamond: " + segmentata);
        helper.assertTrue(toughSeg >= 2, "segmentata toughness " + toughSeg);
        helper.assertTrue(gladius >= diamondSword, "gladius weaker than a diamond sword: " + gladius);
        helper.assertTrue(gilded >= 3, "elite helmet toughness " + gilded);
        // a decorated helmet keeps its name and carries the crest
        ItemStack crest = UnitOutfitter.stack("antiquelegacy:gallea+antiquelegacy:roman_crest_decoration#B01818");
        helper.assertTrue(!crest.isEmpty() && crest.getComponents().keySet().stream()
                .anyMatch(t -> String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(t)).equals("magistuarmory:armor_decoration")), "crest missing");
        helper.assertTrue(!crest.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME), "decorated helmet got renamed");
        helper.succeed();
    }
}
