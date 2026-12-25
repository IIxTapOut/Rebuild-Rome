package io.github.iixtapout.rebuildrome.industry;

import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Map;

/**
 * Resource buildings (Roma pack, industry/) bring building material all day long into the city's storehouse, which has room
 * for each kind of good of its own and keeps the MineColonies warehouse filled. See docs/systeme/rohstoffe.md.
 */
public final class IndustryService {
    private IndustryService() {}

    public static final String STOREHOUSE = "industry/horreum";
    private static final int EVERY = 200;

    public static int count(ServerLevel level, int colony, String blueprint) {
        return (int) MonumentState.get(level).built(colony).stream().filter(s -> s.path().equals(blueprint)).count();
    }

    public static int capacity(ServerLevel level, int colony) { return IndustryRules.capacity(count(level, colony, STOREHOUSE)); }

    private static Item item(String id) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR); }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 90) return;
        for (ServerLevel level : event.getServer().getAllLevels())
            for (var c : Integrations.colonies().colonies(level)) {
                produce(level, c.id());
                refill(level, c);
                Workshop.serve(level, c);
            }
    }

    /** Counts what was brought in since the last time. */
    public static void produce(ServerLevel level, int colony) {
        IndustryState st = IndustryState.get(level);
        IndustryState.Store s = st.of(colony);
        long now = level.getDayTime();
        long since = s.until == IndustryState.NEVER ? now : s.until;
        s.until = now;
        int tier = EmpireState.get(level).tierOrder(colony), room = capacity(level, colony);
        double more = io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.yield(io.github.iixtapout.rebuildrome.rome.experts.ExpertService.level(level, colony, io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft.STEWARD))
                + io.github.iixtapout.rebuildrome.rome.places.Boons.best(level, colony, "industry");
        for (Industry i : Industry.Registry.INSTANCE.all()) {
            int n = count(level, colony, i.blueprint());
            if (n == 0) continue;
            i.products().forEach((id, base) -> {
                if (item(id) == Items.AIR) return;                                  // from a mod that is not there
                double in = IndustryRules.produced(IndustryRules.perDay(base, n, tier, RRConfig.INDUSTRY_FACTOR.get() * more), since, now);
                double have = s.goods.getOrDefault(id, 0.0);
                if (in > 0 && have < room) s.goods.put(id, Math.min(room, have + in));
            });
        }
        st.setDirty();
    }

    /** Brings over what runs short in the warehouse; returns how many pieces. */
    public static int refill(ServerLevel level, ColonyAccess.ColonyInfo c) {
        IndustryState st = IndustryState.get(level);
        IndustryState.Store s = st.of(c.id());
        int warehouse = c.stats().level("warehouse"), moved = 0;
        if (warehouse == 0 || s.goods.isEmpty() || !level.hasChunkAt(c.center())) return 0;
        for (Map.Entry<String, Double> g : s.goods.entrySet()) {
            Item item = item(g.getKey());
            if (g.getValue() < 1 || item == Items.AIR) continue;
            int want = IndustryRules.refill(warehouse, Integrations.colonies().countInStorage(level, c.id(), item), g.getValue());
            while (want > 0) {
                int n = Math.min(want, item.getDefaultMaxStackSize()), in = Integrations.colonies().putInStorage(level, c.id(), new ItemStack(item, n));
                g.setValue(g.getValue() - in);
                moved += in;
                want -= n;
                if (in < n) break;                                                  // full
            }
        }
        if (moved > 0) st.setDirty();
        return moved;
    }

    /** How much more of a good finds room. */
    public static int room(ServerLevel level, int colony, String id) {
        return (int) Math.max(0, capacity(level, colony) - Math.ceil(IndustryState.get(level).of(colony).goods.getOrDefault(id, 0.0)));
    }

    /** Puts goods into the storehouse (bought or won); returns how many found room. */
    public static int store(ServerLevel level, int colony, String id, int count) {
        int n = item(id) == Items.AIR ? 0 : Math.min(count, room(level, colony, id));
        if (n > 0) {
            IndustryState.get(level).of(colony).goods.merge(id, (double) n, Double::sum);
            IndustryState.get(level).setDirty();
        }
        return n;
    }

    /** The player takes goods out of the storehouse himself. */
    public static int take(ServerPlayer p, int colony, String id, int count) {
        ServerLevel level = p.serverLevel();
        IndustryState.Store s = IndustryState.get(level).of(colony);
        Item item = item(id);
        int left = (int) Math.min(count, Math.floor(s.goods.getOrDefault(id, 0.0))), taken = 0;
        if (item == Items.AIR) return 0;
        while (left > 0) {
            ItemStack stack = new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize()));
            int n = stack.getCount();
            p.getInventory().add(stack);
            int in = n - stack.getCount();
            taken += in;
            left -= n;
            if (in < n) break;                                                      // his pockets are full
        }
        if (taken > 0) {
            s.goods.merge(id, (double) -taken, Double::sum);
            IndustryState.get(level).setDirty();
        } else p.displayClientMessage(Component.translatable("rebuildrome.industry.nothing").withStyle(ChatFormatting.RED), true);
        return taken;
    }

    /** Content of the page "works" at the recruitment board. */
    public static CompoundTag menu(ServerLevel level, ColonyAccess.ColonyInfo c) {
        IndustryState.Store s = IndustryState.get(level).of(c.id());
        int tier = EmpireState.get(level).tierOrder(c.id());
        ListTag list = new ListTag();
        for (Industry i : Industry.Registry.INSTANCE.all()) {
            int n = count(level, c.id(), i.blueprint());
            CompoundTag t = new CompoundTag();
            t.putString("id", i.id());
            t.putString("icon", i.icon());
            t.putInt("count", n);
            ListTag goods = new ListTag();
            i.products().forEach((id, base) -> {
                if (item(id) == Items.AIR) return;
                CompoundTag g = new CompoundTag();
                g.putString("id", id);
                g.putInt("stock", (int) Math.floor(s.goods.getOrDefault(id, 0.0)));
                g.putInt("day", (int) Math.round(IndustryRules.perDay(base, Math.max(1, n), tier, RRConfig.INDUSTRY_FACTOR.get())));
                goods.add(g);
            });
            t.put("goods", goods);
            list.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("works", list);
        out.putInt("capacity", capacity(level, c.id()));
        out.putInt("storehouses", count(level, c.id(), STOREHOUSE));
        out.putInt("colony", c.id());
        out.putBoolean("market", io.github.iixtapout.rebuildrome.trade.market.CityMarket.site(level, c.id()).isPresent());
        out.putInt("keep", IndustryRules.keep(c.stats().level("warehouse")));
        return out;
    }
}
