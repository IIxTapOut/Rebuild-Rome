package io.github.iixtapout.rebuildrome.military;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Spawns a settlement's soldiers: culture unit roles (min tier), equipped with the role's loadout
 * (Epic Knights / Antique Legacy items), assigned to the settlement's faction.
 */
public final class Garrison {
    private Garrison() {}

    public static List<Mob> spawn(ServerLevel level, BlockPos around, CultureDefinition culture, int tier,
                                  String factionId, int count, long seed) {
        List<CultureDefinition.UnitRole> roles = culture.unitRoles().stream()
                .filter(r -> r.minTier() <= tier && !r.role().equals("cavalry")) // cavalry needs horses (later)
                .toList();
        List<Mob> out = new ArrayList<>();
        if (roles.isEmpty()) return out;
        Random rnd = new Random(seed);
        for (int i = 0; i < count; i++) {
            CultureDefinition.UnitRole role = roles.get(i % roles.size());
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(role.entity()).orElse(null);
            if (type == null) {
                RebuildRome.LOGGER.warn("Unknown soldier entity {}", role.entity());
                continue;
            }
            double angle = (Math.PI * 2 * i) / count;
            BlockPos pos = around.offset((int) Math.round(Math.cos(angle) * 4), 0, (int) Math.round(Math.sin(angle) * 4));
            Entity e = type.spawn(level, pos, MobSpawnType.STRUCTURE);
            if (!(e instanceof Mob mob)) continue;
            equip(mob, role.loadout());
            mob.setPersistenceRequired();
            mob.setCustomName(net.minecraft.network.chat.Component.translatable("rebuildrome.unit." + role.id()));
            if (factionId != null) Integrations.factions().assignToFaction(mob, factionId);
            out.add(mob);
        }
        return out;
    }

    public static void equip(Mob mob, List<ResourceLocation> loadout) {
        for (ResourceLocation id : loadout) {
            var item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isEmpty()) {
                RebuildRome.LOGGER.debug("Loadout item missing: {}", id);
                continue;
            }
            ItemStack stack = new ItemStack(item.get());
            EquipmentSlot slot = mob.getEquipmentSlotForItem(stack);
            if (slot == EquipmentSlot.MAINHAND && !mob.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) slot = EquipmentSlot.OFFHAND;
            mob.setItemSlot(slot, stack);
            mob.setDropChance(slot, 0.08f);
        }
    }
}
