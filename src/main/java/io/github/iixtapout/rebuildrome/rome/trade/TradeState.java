package io.github.iixtapout.rebuildrome.rome.trade;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The prices of Rome, and what every player has in his rooms at the Tiber (stored with the overworld). */
public final class TradeState extends SavedData {
    private static final String NAME = "rebuildrome_trade";

    /** One ware on the market: see {@link TradeRules}. */
    public static final class Quote {
        public double mood, want, glut;
        /** The price in the evening of the last days, the newest at the end. */
        public final List<Float> past = new ArrayList<>();
    }

    /** Somebody needs so many loads by a certain day; {@code until} −1 = only an offer, then {@code days} counts. */
    public static final class Order {
        public final int id, loads, reward, regard, days;
        public final String customer, ware;
        public long until = -1;

        public Order(int id, String customer, String ware, int loads, int reward, int regard, int days) {
            this.id = id; this.customer = customer; this.ware = ware; this.loads = loads; this.reward = reward; this.regard = regard; this.days = days;
        }

        public boolean taken() { return until >= 0; }
    }

    public static final class House {
        /** Rooms rented: index into {@link TradeRules#ROOM}. */
        public int rooms;
        /** Loads that lie there. */
        public final Map<String, Integer> goods = new LinkedHashMap<>();
        public final List<Order> orders = new ArrayList<>();
        /** Denarii from sales while he was away. */
        public int till;
        /** All he has ever earned here, and customers served. */
        public long earned;
        public int served, last;
        public long offers = Long.MIN_VALUE / 2;

        public int stock(String ware) { return goods.getOrDefault(ware, 0); }
        public int full() { return goods.values().stream().mapToInt(Integer::intValue).sum(); }
        public int free() { return Math.max(0, TradeRules.ROOM[rooms] - full()); }
        /** One load more. */
        public void store(String ware) { add(ware, 1); }
        void add(String ware, int loads) { goods.merge(ware, loads, Integer::sum); if (goods.get(ware) <= 0) goods.remove(ware); }
    }

    private final Map<String, Quote> quotes = new HashMap<>();
    private final Map<UUID, House> houses = new HashMap<>();
    long day = -1;

    public static TradeState get(ServerLevel any) {
        return any.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(TradeState::new, TradeState::load, null), NAME);
    }

    public Quote quote(String ware) { return quotes.computeIfAbsent(ware, k -> new Quote()); }
    public House house(UUID player) { return houses.computeIfAbsent(player, k -> new House()); }
    public Map<UUID, House> houses() { return houses; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag q = new CompoundTag();
        quotes.forEach((id, x) -> {
            CompoundTag t = new CompoundTag();
            t.putDouble("mood", x.mood);
            t.putDouble("want", x.want);
            t.putDouble("glut", x.glut);
            t.putIntArray("past", x.past.stream().mapToInt(f -> Math.round(f * 100)).toArray());
            q.put(id, t);
        });
        tag.put("quotes", q);
        tag.putLong("day", day);
        CompoundTag h = new CompoundTag();
        houses.forEach((id, x) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("rooms", x.rooms);
            CompoundTag g = new CompoundTag();
            x.goods.forEach(g::putInt);
            t.put("goods", g);
            t.putInt("till", x.till);
            t.putLong("earned", x.earned);
            t.putInt("served", x.served);
            t.putInt("last", x.last);
            t.putLong("offers", x.offers);
            ListTag l = new ListTag();
            for (Order o : x.orders) {
                CompoundTag c = new CompoundTag();
                c.putInt("id", o.id);
                c.putString("customer", o.customer);
                c.putString("ware", o.ware);
                c.putInt("loads", o.loads);
                c.putInt("reward", o.reward);
                c.putInt("regard", o.regard);
                c.putInt("days", o.days);
                c.putLong("until", o.until);
                l.add(c);
            }
            t.put("orders", l);
            h.put(id.toString(), t);
        });
        tag.put("houses", h);
        return tag;
    }

    public static TradeState load(CompoundTag tag, HolderLookup.Provider registries) {
        TradeState s = new TradeState();
        CompoundTag q = tag.getCompound("quotes");
        for (String id : q.getAllKeys()) {
            CompoundTag t = q.getCompound(id);
            Quote x = s.quote(id);
            x.mood = t.getDouble("mood");
            x.want = t.getDouble("want");
            x.glut = t.getDouble("glut");
            for (int v : t.getIntArray("past")) x.past.add(v / 100f);
        }
        s.day = tag.getLong("day");
        CompoundTag h = tag.getCompound("houses");
        for (String id : h.getAllKeys()) {
            CompoundTag t = h.getCompound(id);
            House x = s.house(UUID.fromString(id));
            x.rooms = Math.clamp(t.getInt("rooms"), 0, TradeRules.ROOM.length - 1);
            CompoundTag g = t.getCompound("goods");
            for (String w : g.getAllKeys()) if (g.getInt(w) > 0) x.goods.put(w, g.getInt(w));
            x.till = t.getInt("till");
            x.earned = t.getLong("earned");
            x.served = t.getInt("served");
            x.last = t.getInt("last");
            x.offers = t.getLong("offers");
            for (Tag e : t.getList("orders", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) e;
                Order o = new Order(c.getInt("id"), c.getString("customer"), c.getString("ware"), c.getInt("loads"), c.getInt("reward"), c.getInt("regard"), c.getInt("days"));
                o.until = c.getLong("until");
                x.orders.add(o);
            }
        }
        return s;
    }
}
