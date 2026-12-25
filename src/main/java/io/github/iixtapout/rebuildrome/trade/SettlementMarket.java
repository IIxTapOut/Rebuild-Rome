package io.github.iixtapout.rebuildrome.trade;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;

import java.util.Optional;
import java.util.UUID;

/**
 * A merchant on every settlement's agora (a vanilla wandering trader that stays put and never leaves). Its goods come
 * from the culture's market lots; prices follow the player's diplomatic status (trade agreement −15 %, alliance −25 %;
 * no trade at war or when hostile). Every trade improves the reputation a little.
 */
public final class SettlementMarket {
    public static final String KEY = "rebuildrome_trader";
    private static final String STOCK_DAY = "rebuildrome_stock_day";

    private SettlementMarket() {}

    public static Optional<WanderingTrader> spawnTrader(ServerLevel level, SettlementState s, BlockPos at) {
        WanderingTrader t = EntityType.WANDERING_TRADER.spawn(level, at, MobSpawnType.STRUCTURE);
        if (t == null) return Optional.empty();
        t.setNoAi(true);
        t.setDespawnDelay(0);           // 0 = never leaves
        t.setPersistenceRequired();
        t.setCustomName(Component.translatable("rebuildrome.trader.name", s.name()));
        t.setCustomNameVisible(true);
        t.getPersistentData().putUUID(KEY, s.id());
        t.getOffers().clear();
        return Optional.of(t);
    }

    /** Offers for a culture at a price factor (selling: price × factor; buying from the player: price ÷ factor). */
    public static MerchantOffers offers(CultureDefinition culture, double factor, int tier) {
        MerchantOffers o = new MerchantOffers();
        int deals = MarketRules.dealsPerDay(tier);
        for (var lot : culture.marketSell()) {
            var item = BuiltInRegistries.ITEM.getOptional(lot.item());
            if (item.isEmpty()) continue;
            int price = MarketRules.price(lot.price(), factor);
            o.add(new MerchantOffer(new ItemCost(RRRegistries.DENARIUS.get(), price), new ItemStack(item.get(), lot.count()), deals, 0, 0f));
        }
        for (var lot : culture.marketBuy()) {
            var item = BuiltInRegistries.ITEM.getOptional(lot.item());
            if (item.isEmpty()) continue;
            int pay = MarketRules.pay(lot.price(), factor);
            o.add(new MerchantOffer(new ItemCost(item.get(), lot.count()), new ItemStack(RRRegistries.DENARIUS.get(), pay), deals, 0, 0f));
        }
        return o;
    }

    private static Optional<SettlementState> settlementOf(WanderingTrader t) {
        if (!t.getPersistentData().hasUUID(KEY) || !(t.level() instanceof ServerLevel level)) return Optional.empty();
        UUID id = t.getPersistentData().getUUID(KEY);
        return SettlementManager.get(level).get(id);
    }

    /** Before the trade screen opens: refresh offers for this player's status, refuse at war or when hostile. */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof WanderingTrader t) || !(event.getEntity() instanceof ServerPlayer player)) return;
        var s = settlementOf(t);
        if (s.isEmpty()) return;
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.get().culture()));
        if (culture.isEmpty()) return;
        if (io.github.iixtapout.rebuildrome.quest.QuestService.tryDeliver(player, s.get())) {   // hand in a delivery request
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        var rel = DiplomacyService.relation(player, s.get());
        double factor = DiplomacyRules.priceFactor(rel);
        boolean own = DiplomacyService.playerFaction(player).map(f -> f.equals(s.get().factionId())).orElse(false);
        if (own) factor = 0.75; // own province: best prices
        int tradeBonus = io.github.iixtapout.rebuildrome.monument.MonumentService.bestBonus(player, io.github.iixtapout.rebuildrome.monument.Bonus.TRADE_BONUS);
        if (factor > 0 && tradeBonus > 0) factor *= (100 - tradeBonus) / 100.0;   // macellum, harbour, forum …
        factor *= 1 - Math.min(0.25, io.github.iixtapout.rebuildrome.skill.SkillService.value(player, "trade_price"));
        if (factor <= 0) {
            player.displayClientMessage(Component.translatable("rebuildrome.trader.refuses." + rel.status().name().toLowerCase(), s.get().name())
                    .withStyle(ChatFormatting.RED), true);
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        if (io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s.get())) factor *= io.github.iixtapout.rebuildrome.rome.affairs.AffairService.prices(player.serverLevel());      // a lost grain ship, robbers on the roads
        restock(t, offers(culture.get(), factor, s.get().tier()), DiplomacyService.day(player.serverLevel()));
    }

    /** New prices; what was already traded today stays traded. */
    public static void restock(WanderingTrader t, MerchantOffers fresh, long day) {
        MerchantOffers old = t.getOffers();
        if (t.getPersistentData().getLong(STOCK_DAY) == day && old.size() == fresh.size())
            for (int i = 0; i < old.size(); i++)
                for (int n = Math.min(old.get(i).getUses(), fresh.get(i).getMaxUses()); n > 0; n--) fresh.get(i).increaseUses();
        t.getPersistentData().putLong(STOCK_DAY, day);
        old.clear();
        old.addAll(fresh);
    }

    public static void onTrade(TradeWithVillagerEvent event) {
        if (!(event.getAbstractVillager() instanceof WanderingTrader t) || !(event.getEntity() instanceof ServerPlayer player)) return;
        settlementOf(t).ifPresent(s -> {
            DiplomacyService.onTrade(player, s);
            io.github.iixtapout.rebuildrome.skill.Deeds.count(player, "trades");
        });
    }
}
