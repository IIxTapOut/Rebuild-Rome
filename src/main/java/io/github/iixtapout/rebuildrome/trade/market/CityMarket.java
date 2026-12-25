package io.github.iixtapout.rebuildrome.trade.market;

import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.Bonus;
import io.github.iixtapout.rebuildrome.monument.MonumentService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Optional;

/**
 * The market of the player's own city (Roma building civic/mercatus): a merchant sells building material and more for denarii.
 * The goods go to the state storehouse, from where the warehouse is filled, or into the buyer's pocket. The merchant stands
 * behind the lectern of the building. See docs/systeme/markt.md.
 */
public final class CityMarket {
    private CityMarket() {}

    public static final String BUILDING = "civic/mercatus", KEY = "rebuildrome_mercator";
    private static final int EVERY = 200;

    public static Optional<BlockPos> site(ServerLevel level, int colony) {
        return MonumentState.get(level).built(colony).stream().filter(s -> s.path().equals(BUILDING)).map(MonumentState.Site::pos).findFirst();
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR); }

    private static Optional<ColonyAccess.ColonyInfo> colony(ServerPlayer p, int id) {
        ServerLevel level = p.serverLevel();
        return Integrations.colonies().colonies(level).stream().filter(c -> c.id() == id && Integrations.colonies().isMember(level, id, p)).findFirst();
    }

    // ------------------------------------------------------------------ the merchant

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 130) return;
        for (ServerLevel level : event.getServer().getAllLevels())
            for (var c : Integrations.colonies().colonies(level)) site(level, c.id()).ifPresent(at -> { if (level.isLoaded(at)) merchant(level, c.id(), at); });
    }

    /** The merchant of this market; comes back if he is missing. */
    public static Optional<WanderingTrader> merchant(ServerLevel level, int colony, BlockPos site) {
        var there = level.getEntitiesOfClass(WanderingTrader.class, new AABB(site).inflate(40), t -> t.isAlive() && t.getPersistentData().contains(KEY) && t.getPersistentData().getInt(KEY) == colony);
        if (!there.isEmpty()) return Optional.of(there.getFirst());
        for (BlockPos p : BlockPos.betweenClosed(site.offset(-28, -2, -28), site.offset(28, 4, 28))) {
            var s = level.getBlockState(p);
            if (!s.is(Blocks.LECTERN)) continue;
            var side = s.getValue(LecternBlock.FACING);                                      // where the reader stands: behind the counter
            BlockPos at = p.relative(side);
            WanderingTrader t = EntityType.WANDERING_TRADER.spawn(level, at.immutable(), MobSpawnType.STRUCTURE);
            if (t == null) return Optional.empty();
            t.setNoAi(true);
            t.setInvulnerable(true);
            t.setDespawnDelay(0);
            t.setPersistenceRequired();
            t.setCustomName(Component.translatable("rebuildrome.market.merchant"));
            t.setCustomNameVisible(true);
            t.getPersistentData().putInt(KEY, colony);
            t.getOffers().clear();
            float yaw = side.getOpposite().toYRot();
            t.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
            t.setYHeadRot(yaw);
            t.setYBodyRot(yaw);
            return Optional.of(t);
        }
        return Optional.empty();
    }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof WanderingTrader t) || !(event.getEntity() instanceof ServerPlayer p) || !t.getPersistentData().contains(KEY)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        int id = t.getPersistentData().getInt(KEY);
        if (site(p.serverLevel(), id).isEmpty()) t.discard();                                // the market was torn down
        else if (!open(p, id)) p.displayClientMessage(Component.translatable("rebuildrome.recruit.not_member").withStyle(ChatFormatting.RED), true);
    }

    // ------------------------------------------------------------------ buying

    private static int denarii(ServerPlayer p, int colony) {
        return p.getInventory().countItem(RRRegistries.DENARIUS.get()) + Integrations.colonies().countInStorage(p.serverLevel(), colony, RRRegistries.DENARIUS.get());
    }

    public static double factor(ServerPlayer p, int colony) {
        return CityMarketRules.factor(MonumentService.bonus(p.serverLevel(), colony, Bonus.TRADE_BONUS), SkillService.value(p, "trade_price"), RRConfig.PRICE_FACTOR.get());
    }

    /** Room for more of this in his pockets. */
    private static int pocket(ServerPlayer p, Item item) {
        int n = 0, max = item.getDefaultMaxStackSize();
        for (ItemStack s : p.getInventory().items) n += s.isEmpty() ? max : ItemStack.isSameItemSameComponents(s, new ItemStack(item)) ? max - s.getCount() : 0;
        return n;
    }

    /** Buys so many lots; returns the pieces delivered. */
    public static int buy(ServerPlayer p, int colony, String group, int index, int wanted, boolean toPocket) {
        ServerLevel level = p.serverLevel();
        var g = MarketGroup.Registry.INSTANCE.all().stream().filter(x -> x.id().equals(group)).findFirst();
        if (colony(p, colony).isEmpty() || site(level, colony).isEmpty() || g.isEmpty() || index < 0 || index >= g.get().lots().size()) return 0;
        var lot = g.get().lots().get(index);
        Item item = item(lot.item());
        if (item == Items.AIR || Math.max(0, EmpireState.get(level).tierOrder(colony)) < lot.tier()) return 0;
        boolean own = toPocket || g.get().pocket();
        int room = own ? pocket(p, item) : IndustryService.room(level, colony, lot.item());
        double factor = factor(p, colony);
        int lots = CityMarketRules.lots(wanted, lot.price(), factor, denarii(p, colony), lot.count(), room);
        if (lots == 0) {
            p.displayClientMessage(Component.translatable(room < lot.count() ? "rebuildrome.market.full" : "rebuildrome.market.poor").withStyle(ChatFormatting.RED), true);
            return 0;
        }
        int left = CityMarketRules.cost(lot.price(), lots, factor), n = lots * lot.count();
        var coin = RRRegistries.DENARIUS.get();
        left -= p.getInventory().clearOrCountMatchingItems(s -> s.is(coin), Math.min(left, p.getInventory().countItem(coin)), p.inventoryMenu.getCraftSlots());
        if (left > 0) Integrations.colonies().takeFromStorage(level, colony, coin, left);
        if (own) for (int k = n; k > 0; k -= item.getDefaultMaxStackSize()) p.getInventory().placeItemBackInInventory(new ItemStack(item, Math.min(k, item.getDefaultMaxStackSize())));
        else IndustryService.store(level, colony, lot.item(), n);
        return n;
    }

    /** Opens (or refreshes) the market for a member of the colony. */
    public static boolean open(ServerPlayer p, int colony) {
        var c = colony(p, colony);
        if (c.isEmpty() || site(p.serverLevel(), colony).isEmpty()) return false;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new MarketNetwork.Menu(menu(p, c.get())));
        return true;
    }

    public static CompoundTag menu(ServerPlayer p, ColonyAccess.ColonyInfo c) {
        ServerLevel level = p.serverLevel();
        var goods = IndustryState.get(level).of(c.id()).goods;
        CompoundTag t = new CompoundTag();
        t.putInt("colony", c.id());
        t.putString("name", c.name());
        t.putInt("denarii", denarii(p, c.id()));
        t.putBoolean("rome", io.github.iixtapout.rebuildrome.rome.trade.TradeService.on(p.server.overworld()));
        t.putDouble("factor", factor(p, c.id()));
        t.putInt("off", (int) Math.round(100 - 100 * factor(p, c.id()) / RRConfig.PRICE_FACTOR.get()));
        t.putInt("tier", Math.max(0, EmpireState.get(level).tierOrder(c.id())));
        t.putInt("capacity", IndustryService.capacity(level, c.id()));
        t.put("groups", groups(goods));
        return t;
    }

    /** All counters with their goods; {@code stock} = what lies in the storehouse. */
    public static ListTag groups(java.util.Map<String, Double> goods) {
        ListTag groups = new ListTag();
        for (MarketGroup g : MarketGroup.Registry.INSTANCE.all()) {
            CompoundTag gt = new CompoundTag();
            gt.putString("id", g.id());
            gt.putString("icon", g.icon());
            gt.putBoolean("pocket", g.pocket());
            ListTag lots = new ListTag();
            for (int i = 0; i < g.lots().size(); i++) {
                var l = g.lots().get(i);
                if (item(l.item()) == Items.AIR) continue;                                  // from a mod that is not there
                CompoundTag o = new CompoundTag();
                o.putInt("index", i);
                o.putString("item", l.item());
                o.putInt("count", l.count());
                o.putInt("price", l.price());
                o.putInt("tier", l.tier());
                o.putString("needs", io.github.iixtapout.rebuildrome.empire.CityTierRegistry.INSTANCE.byOrder(l.tier()).map(x -> x.translationKey()).orElse(""));
                o.putInt("stock", (int) Math.floor(goods.getOrDefault(l.item(), 0.0)));
                lots.add(o);
            }
            gt.put("lots", lots);
            groups.add(gt);
        }
        return groups;
    }
}
