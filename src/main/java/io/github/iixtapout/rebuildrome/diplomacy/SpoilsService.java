package io.github.iixtapout.rebuildrome.diplomacy;

import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.Comparator;

/** Hands out what war brings in: treasury and goods of a conquered town, purses of the fallen. Numbers: {@link WarSpoils}. */
public final class SpoilsService {
    private SpoilsService() {}

    /** The treasury goes to the conqueror, the town's goods to the storehouse of his nearest city. Returns the denarii. */
    public static int plunder(ServerLevel level, SettlementState s, ServerPlayer by) {
        int coins = Pace.reward(WarSpoils.treasury(s.rank()));
        for (int left = coins; left > 0; left -= 64)
            by.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left)));
        MutableComponent goods = Component.empty();
        var city = Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), by))
                .min(Comparator.comparingDouble(c -> c.center().distSqr(by.blockPosition())));
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath("rebuildrome", s.culture()));
        int kinds = 0;
        if (city.isPresent() && culture.isPresent()) for (var lot : culture.get().marketSell()) {
            var item = BuiltInRegistries.ITEM.getOptional(lot.item());
            if (item.isEmpty() || lot.count() < 2) continue;                                  // arms and single pieces stay with their owners
            int n = IndustryService.store(level, city.get().id(), lot.item().toString(), lot.count() * WarSpoils.lots(s.tier()));
            if (n > 0) goods.append(kinds++ == 0 ? "" : ", ").append(n + " ").append(item.get().getDescription());
        }
        by.sendSystemMessage(Component.translatable("rebuildrome.spoils.treasury", coins).withStyle(ChatFormatting.GOLD));
        if (kinds > 0) by.sendSystemMessage(Component.translatable("rebuildrome.spoils.goods", goods).withStyle(ChatFormatting.GOLD));
        return coins;
    }

    /** Soldiers who fall against the player or his men leave their pay behind. */
    public static void onDrops(LivingDropsEvent event) {
        var dead = event.getEntity();
        if (!dead.getPersistentData().contains(UnitOutfitter.UNIT_KEY) || dead.getPersistentData().contains(io.github.iixtapout.rebuildrome.bandits.BanditService.TAG)) return;
        ServerPlayer victor = SkillService.victor(dead, event.getSource());
        double worth = victor == null ? 0 : SkillService.worth(dead, victor);
        if (worth <= 0) return;
        event.getDrops().add(new ItemEntity(dead.level(), dead.getX(), dead.getY(), dead.getZ(),
                new ItemStack(RRRegistries.DENARIUS.get(), Pace.reward(WarSpoils.purse(worth, dead.getRandom().nextDouble())))));
    }
}
