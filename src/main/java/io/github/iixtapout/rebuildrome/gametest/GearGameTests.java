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

    /** Every horse armour of the cultures is real horse armour and wears a painted caparison, in every variant. */
    @GameTest(template = "empty_small")
    public static void horses_wear_the_colours_of_their_people(GameTestHelper helper) {
        int n = 0;
        for (var c : io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.all().values())
            for (var role : c.unitRoles()) {
                if (!role.mounted() || role.horse().isBlank()) continue;
                for (int i = 0; i < 3; i++) {
                    ItemStack armor = UnitOutfitter.stack(io.github.iixtapout.rebuildrome.military.gear.GearSpec.choose(role.horse(), i));
                    helper.assertTrue(armor.getItem() instanceof net.minecraft.world.item.AnimalArmorItem, role.id() + ": no horse armour: " + armor);
                    helper.assertTrue(armor.has(net.minecraft.core.component.DataComponents.BASE_COLOR)
                            && armor.has(net.minecraft.core.component.DataComponents.BANNER_PATTERNS), role.id() + ": caparison not painted");
                    n++;
                }
            }
        helper.assertTrue(n >= 21, "only " + n + " horse armours checked");
        // no emblem that nobody can paint, on shields and caparisons alike
        var patterns = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN);
        for (var c : io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.all().values())
            for (var role : c.unitRoles())
                for (String text : java.util.stream.Stream.of(role.loadout(), role.variants().stream().flatMap(java.util.List::stream).toList(), java.util.List.of(role.horse()))
                        .flatMap(java.util.List::stream).filter(t -> t.contains("@")).toList())
                    for (int i = 0; i < 1 + text.chars().filter(x -> x == '|').count(); i++)
                        for (var e : io.github.iixtapout.rebuildrome.military.gear.GearSpec.parse(io.github.iixtapout.rebuildrome.military.gear.GearSpec.choose(text, i)).emblems())
                            helper.assertTrue(patterns.containsKey(ResourceLocation.parse(e.pattern())), role.id() + ": unknown emblem " + e.pattern());
        helper.succeed();
    }

    /** Ancient gear turns up in vanilla dungeon chests and bandit camps (loot modifiers, tools/gen_loot.py). */
    @GameTest(template = "empty_small")
    public static void ancient_gear_in_loot(GameTestHelper helper) {
        var level = helper.getLevel();
        int found = 0, foundCamp = 0;
        for (String id : new String[]{"minecraft:chests/simple_dungeon", "rebuildrome:chests/bandit_camp"}) {
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, ResourceLocation.parse(id));
            var table = level.getServer().reloadableRegistries().getLootTable(key);
            for (int i = 0; i < 40; i++) {
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, helper.absoluteVec(net.minecraft.world.phys.Vec3.ZERO))
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                for (ItemStack st : table.getRandomItems(params))
                    if (BuiltInRegistries.ITEM.getKey(st.getItem()).getNamespace().equals("antiquelegacy")) {
                        if (id.startsWith("minecraft")) found++; else foundCamp++;
                    }
            }
        }
        RebuildRome.LOGGER.info("[GameTest] ancient gear in 40 dungeon chests: {}, in 40 bandit camps: {}", found, foundCamp);
        helper.assertTrue(found >= 4, "dungeon chests: " + found);
        helper.assertTrue(foundCamp >= 10, "bandit camps: " + foundCamp);
        helper.succeed();
    }
}
