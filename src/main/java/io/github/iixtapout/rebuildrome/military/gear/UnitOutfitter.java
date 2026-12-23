package io.github.iixtapout.rebuildrome.military.gear;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.List;
import java.util.Random;

/**
 * Dresses soldiers: gear specs (dyed pieces, crests, cloaks), one random variant per soldier so a unit never looks
 * like a row of clones, elite attributes, and the unit tag the counter system reads. See docs/systeme/militaer.md.
 */
public final class UnitOutfitter {
    private UnitOutfitter() {}

    /** Persistent tag on every soldier: {id, type (infantry/archer/…), elite}. */
    public static final String UNIT_KEY = "rebuildrome_unit";
    private static final float DROP_CHANCE = 0.06f;

    public static void outfit(Mob mob, CultureDefinition.UnitRole role, long seed) {
        Random rnd = new Random(seed);
        int paint = new Random(seed * 31 + 7).nextInt(1000);           // which painting of the shield
        equip(mob, role.loadout().stream().map(s -> GearSpec.choose(s, paint)).toList());
        if (!role.variants().isEmpty())
            equip(mob, role.variants().get(rnd.nextInt(role.variants().size())).stream().map(s -> GearSpec.choose(s, paint)).toList());
        for (var e : role.attributes().entrySet()) {
            var attr = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse(e.getKey()));
            if (attr.isEmpty()) continue;
            AttributeInstance inst = mob.getAttribute(attr.get());
            if (inst == null) continue;
            inst.setBaseValue(e.getValue());
            if (e.getKey().endsWith("max_health")) mob.setHealth(mob.getMaxHealth());
        }
        CompoundTag t = new CompoundTag();
        t.putString("id", role.id());
        t.putString("type", role.role());
        for (var c : io.github.iixtapout.rebuildrome.culture.CultureRegistry.INSTANCE.all().entrySet())
            if (c.getValue().unitRoles().contains(role)) { t.putString("culture", c.getKey().toString()); break; }
        t.putBoolean("elite", role.elite());
        if (role.officer() > 0) t.putBoolean("officer", true);
        if (!role.ability().isEmpty()) {
            t.putString("ability", role.ability());
            t.putInt("ammo", role.ammo());
            t.putInt("maxAmmo", role.ammo());
        }
        mob.getPersistentData().put(UNIT_KEY, t);
        if (t.contains("culture")) io.github.iixtapout.rebuildrome.people.People.set(mob, io.github.iixtapout.rebuildrome.people.People.look(t.getString("culture")));
    }

    /** Puts every piece into its slot (armour by type, shield to the off hand, the first weapon to the main hand). */
    public static void equip(Mob mob, List<String> specs) {
        boolean mainSet = false;
        for (String spec : specs) {
            ItemStack stack = stack(spec);
            if (stack.isEmpty()) continue;
            EquipmentSlot slot = mob.getEquipmentSlotForItem(stack);
            if (slot == EquipmentSlot.MAINHAND) {
                if (mainSet) slot = EquipmentSlot.OFFHAND;
                mainSet = true;
            }
            mob.setItemSlot(slot, stack);
            mob.setDropChance(slot, DROP_CHANCE);
        }
    }

    /** Builds one piece: item, dye, decorations. Empty if the item does not exist. */
    public static ItemStack stack(String spec) {
        GearSpec g;
        try {
            g = GearSpec.parse(spec);
        } catch (RuntimeException ex) {
            RebuildRome.LOGGER.warn("Bad gear spec '{}': {}", spec, ex.toString());
            return ItemStack.EMPTY;
        }
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(g.item()));
        if (item.isEmpty()) {
            RebuildRome.LOGGER.debug("Gear item missing: {}", g.item());
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item.get());
        if (g.color() != null) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(g.color(), false));
        if (g.shieldColor() != null) paint(stack, g);
        for (GearSpec.Deco d : g.decorations()) {
            var deco = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(d.item()));
            if (deco.isEmpty()) continue;
            ItemStack ds = new ItemStack(deco.get());
            if (d.color() != null) ds.set(DataComponents.DYED_COLOR, new DyedItemColor(d.color(), false));
            if (!Integrations.gear().decorate(stack, ds))
                RebuildRome.LOGGER.debug("Decoration {} does not fit {}", d.item(), g.item());
        }
        return stack;
    }

    /** Paints a shield like a banner on a vanilla shield: base colour and emblems (the shield mods draw both). */
    private static void paint(ItemStack stack, GearSpec g) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        stack.set(DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.byName(g.shieldColor(), net.minecraft.world.item.DyeColor.RED));
        var patterns = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN);
        var layers = new net.minecraft.world.level.block.entity.BannerPatternLayers.Builder();
        for (GearSpec.Emblem e : g.emblems()) {
            var p = patterns.getHolder(ResourceLocation.parse(e.pattern()));
            if (p.isEmpty()) { RebuildRome.LOGGER.warn("Unknown shield emblem {}", e.pattern()); continue; }
            layers.add(p.get(), net.minecraft.world.item.DyeColor.byName(e.color(), net.minecraft.world.item.DyeColor.WHITE));
        }
        stack.set(DataComponents.BANNER_PATTERNS, layers.build());
        stack.set(DataComponents.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
    }

    /** The unit type of a soldier ("infantry", "cavalry", …) or null for non-soldiers. */
    public static String type(net.minecraft.world.entity.Entity e) {
        var t = e.getPersistentData().getCompound(UNIT_KEY);
        return t.contains("type") ? t.getString("type") : null;
    }
}
