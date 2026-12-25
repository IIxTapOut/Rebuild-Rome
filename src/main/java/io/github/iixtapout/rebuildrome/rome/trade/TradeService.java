package io.github.iixtapout.rebuildrome.rome.trade;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.trade.TradeState.House;
import io.github.iixtapout.rebuildrome.rome.trade.TradeState.Order;
import io.github.iixtapout.rebuildrome.rome.trade.TradeState.Quote;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanRules;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanService;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * The trading house at the Tiber (docs/systeme/handelshaus.md): what a load is worth in Rome today, rooms for one's own goods, trains of mules
 * between Rome and one's own city, and customers who need something by a certain day. The mistress of the house is {@link Figure#AURELIA}.
 */
public final class TradeService {
    private TradeService() {}

    private static final int AT_ONCE = 2;

    public static boolean on(ServerLevel level) { return RRConfig.ROME_TRADE.get() > 0 && CapitalService.rome(level) != null && !Ware.Registry.INSTANCE.all().isEmpty(); }

    public static House house(ServerPlayer p) { return TradeState.get(p.serverLevel()).house(p.getUUID()); }

    /** What everything here is worth more or less by the settings; follows the prices of the own market, or one could carry goods in a circle. */
    static double factor() { return RRConfig.ROME_TRADE.get() * RRConfig.PRICE_FACTOR.get(); }

    private static double spread(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        return TradeRules.spread(RomeDays.today(level) == Calendar.Event.MARKET, FigureService.on(level) && FigureService.regard(p, Figure.AURELIA) >= FigureRules.FRIEND);
    }

    private static Optional<SettlementState> rome(ServerLevel level) { return SettlementManager.get(level).all().stream().filter(SenateService::isRome).findFirst(); }

    /** The cities of a player, the nearest to Rome first. */
    private static List<ColonyAccess.ColonyInfo> cities(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        return Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), p)).toList();
    }

    /** One trades where one's goods are: in Rome, or by letter from one's own city. */
    private static boolean near(ServerPlayer p) {
        if (SenateService.inRome(p) || p.getAbilities().instabuild) return true;
        var c = Integrations.colonies().colonyAt(p.serverLevel(), p.blockPosition());
        return p.level() == p.server.overworld() && c.isPresent() && Integrations.colonies().isMember(p.serverLevel(), c.get().id(), p);
    }

    // ------------------------------------------------------------------ the prices

    /** Why something is wanted at the moment, and how much. */
    private record Cause(double by, Component why) {}

    private static final double SCARCE = 0.55;

    /** Every five days a ware runs short for three days; the two days before, one hears of it in the taverns. */
    private static final int ROUND = 5, WARNING = 2;

    private static Ware scarce(ServerLevel level, long day) {
        var all = Ware.Registry.INSTANCE.all().stream().sorted(java.util.Comparator.comparing(Ware::id)).toList();
        return all.isEmpty() ? null : all.get(new Random(level.getSeed() * 71 + Math.floorDiv(day, (long) ROUND) * 15485863L).nextInt(all.size()));
    }

    /** What will run short soon, null if nobody has heard of anything. */
    public static Ware rumoured(ServerLevel level, long day) { return Math.floorMod(day, (long) ROUND) < WARNING ? scarce(level, day) : null; }

    /** Days until then. */
    public static int until(long day) { return Math.max(1, WARNING - (int) Math.floorMod(day, (long) ROUND)); }

    public static Component name(Ware w) { return t("ware." + w.id()); }

    private static List<Cause> causes(ServerLevel level, Ware w) {
        List<Cause> out = new ArrayList<>();
        long today = DiplomacyService.day(level);
        if (Math.floorMod(today, (long) ROUND) >= WARNING && w == scarce(level, today)) out.add(new Cause(SCARCE, t("why.scarce")));
        var rome = rome(level);
        DiplomacyState ds = DiplomacyState.get(level);
        List<String> ours = new ArrayList<>();
        rome.map(SettlementState::factionId).ifPresent(ours::add);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) DiplomacyService.playerFaction(p).ifPresent(ours::add);
        boolean war = false;
        for (SettlementState s : SettlementManager.get(level).all()) {
            if (s.factionId() == null || ours.stream().noneMatch(o -> !o.equals(s.factionId()) && ds.relation(o, s.factionId()).war())) continue;
            war = true;
            if (w.peoples().contains(s.culture()) && out.isEmpty()) out.add(new Cause(TradeRules.WAR, t("why.war", Component.translatable("rebuildrome.music.people." + s.culture()))));
        }
        if (war && w.tag().equals("war")) out.add(new Cause(TradeRules.NEED * 0.7, t("why.legions")));
        double affair = AffairService.prices(level) - 1;
        if (affair != 0 && (w.tag().equals("food") || w.tag().equals("feast"))) out.add(new Cause(affair * (w.tag().equals("food") ? 1.6 : 0.6), t(affair > 0 ? "why.short" : "why.plenty")));
        for (int d = 0; d < 2; d++) {
            Calendar.Event e = d == 0 ? RomeDays.today(level) : RomeDays.tomorrow(level);
            if ((e == Calendar.Event.GAMES || e == Calendar.Event.RACES) && w.tag().equals("feast")) { out.add(new Cause(TradeRules.NEED, t("why.feast"))); break; }
            if (e == Calendar.Event.FORUM && w.tag().equals("temple")) { out.add(new Cause(TradeRules.NEED, t("why.temple"))); break; }
        }
        return out;
    }

    /** Evening comes: the market eats up what was sold, moods change, and the clerks write down the price. */
    static void turn(ServerLevel level, Random rnd, boolean quiet) {
        TradeState st = TradeState.get(level);
        for (Ware w : Ware.Registry.INSTANCE.all()) {
            Quote q = st.quote(w.id());
            q.mood = TradeRules.mood(q.mood, w.swing(), rnd.nextGaussian());
            q.want = TradeRules.want(q.want, quiet ? 0 : causes(level, w).stream().mapToDouble(Cause::by).sum());
            q.glut = TradeRules.glut(q.glut);
            q.past.add((float) TradeRules.price(w.base(), q.mood, q.want, q.glut));
            while (q.past.size() > TradeRules.DAYS) q.past.removeFirst();
        }
        st.setDirty();
    }

    /** The books of the last days, if there are none yet. */
    private static void books(ServerLevel level) {
        TradeState st = TradeState.get(level);
        if (Ware.Registry.INSTANCE.all().stream().allMatch(w -> !st.quote(w.id()).past.isEmpty())) return;
        Random r = new Random(level.getSeed() ^ 0x7ade);
        for (int d = 0; d < TradeRules.DAYS; d++) turn(level, r, true);
    }

    public static void onNewDay(ServerLevel level, long day) {
        if (!on(level)) return;
        TradeState st = TradeState.get(level);
        books(level);
        if (st.day != day) { st.day = day; turn(level, new Random(level.getSeed() ^ day * 6151), false); }
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (!st.houses().containsKey(p.getUUID())) continue;
            House h = house(p);
            for (Order o : List.copyOf(h.orders)) if (o.taken()) {
                if (day > o.until) {
                    h.orders.remove(o);
                    Figure f = Figure.of(o.customer);
                    if (f != null && FigureService.on(level)) FigureService.remember(p, f, -7, "late", "#" + ware(o).getDescriptionId());
                    tell(p, t("order.late", customer(o), o.loads, ware(o).getDescription()).withStyle(ChatFormatting.RED));
                } else if (day == o.until) tell(p, t("order.today", customer(o), o.loads, ware(o).getDescription()).withStyle(ChatFormatting.YELLOW).append(" ").append(button()));
            }
            if (day - h.offers >= 2) offers(p, h, day, new Random(level.getSeed() ^ day * 911 ^ p.getUUID().getMostSignificantBits()));
            st.setDirty();
        }
    }

    // ------------------------------------------------------------------ customers

    private static final Map<String, List<String>> CUSTOMERS = new LinkedHashMap<>();
    static {
        CUSTOMERS.put("annona", List.of("wheat", "wheat", "fish"));
        CUSTOMERS.put("syrus", List.of("honey", "grapes", "fish"));
        CUSTOMERS.put("varro", List.of("iron", "leather", "copper"));
        CUSTOMERS.put("cornelia", List.of("wax", "honey"));
        CUSTOMERS.put("apollonios", List.of("marble", "timber", "copper"));
        CUSTOMERS.put("livilla", List.of("purple", "papyrus", "furs"));
        CUSTOMERS.put("rullus", List.of("papyrus", "purple", "wool"));
        CUSTOMERS.put("brocchus", List.of("leather", "iron", "fish"));
        CUSTOMERS.put("aurelia", List.of("wool", "furs", "honey", "copper"));
    }

    private static void offers(ServerPlayer p, House h, long day, Random r) {
        ServerLevel level = p.server.overworld();
        h.orders.removeIf(o -> !o.taken());
        h.offers = day;
        boolean people = FigureService.on(level);
        List<String> who = new ArrayList<>(CUSTOMERS.keySet());
        who.removeIf(c -> !c.equals("annona") && !people || h.orders.stream().anyMatch(o -> o.customer.equals(c)) || people && Figure.of(c) != null && Figure.of(c) == FigureService.guest(p).rival);
        int most = 3 + (people && FigureService.regard(p, Figure.AURELIA) >= FigureRules.FRIEND ? 1 : 0);
        for (int k = 0; k < most && !who.isEmpty(); k++) {
            String c = who.remove(r.nextInt(who.size()));
            List<Ware> can = CUSTOMERS.get(c).stream().map(Ware.Registry.INSTANCE::of).filter(java.util.Objects::nonNull).toList();
            if (can.isEmpty()) continue;
            Ware w = can.get(r.nextInt(can.size()));
            int loads = Math.min(TradeRules.ROOM[h.rooms], 2 + r.nextInt(3 + 2 * h.rooms));
            h.orders.add(new Order(++h.last, c, w.id(), loads, Math.max(1, (int) Math.round(TradeRules.reward(w.base(), loads, r.nextDouble()) * factor())), 4 + loads / 2, TradeRules.days(loads, r.nextDouble())));
        }
    }

    private static Item ware(Order o) { Ware w = Ware.Registry.INSTANCE.of(o.ware); return w == null ? net.minecraft.world.item.Items.AIR : w.thing(); }

    private static Component customer(Order o) { Figure f = Figure.of(o.customer); return f != null ? Component.translatable(f.key("short")) : t("customer." + o.customer); }

    private static boolean deliver(ServerPlayer p, House h, Order o) {
        ServerLevel level = p.server.overworld();
        if (!o.taken() || h.stock(o.ware) < o.loads) return false;
        h.add(o.ware, -o.loads);
        h.orders.remove(o);
        h.served++;
        pay(p, h, o.reward);
        Figure f = Figure.of(o.customer);
        if (f != null && FigureService.on(level)) FigureService.remember(p, f, o.regard, "delivered", "#" + ware(o).getDescriptionId());
        if (o.customer.equals("annona")) SenateService.seen(p, SenateRules.Party.POPULARES, 4);
        io.github.iixtapout.rebuildrome.skill.Deeds.count(p, "trades", 2);
        tell(p, t("order.done", customer(o), o.reward).withStyle(ChatFormatting.GOLD));
        return true;
    }

    // ------------------------------------------------------------------ selling and buying

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    private static void pay(ServerPlayer p, House h, int denarii) {
        h.earned += denarii;
        give(p, RRRegistries.DENARIUS.get(), denarii);
    }

    private static void give(ServerPlayer p, Item item, int n) { for (int k = n, m = item.getDefaultMaxStackSize(); k > 0; k -= m) p.getInventory().placeItemBackInInventory(new ItemStack(item, Math.min(k, m))); }

    private static void take(ServerPlayer p, Item item, int n) { p.getInventory().clearOrCountMatchingItems(s -> s.is(item), n, p.inventoryMenu.getCraftSlots()); }

    /** Sells so many loads out of his rooms, or out of his pockets when he stands in Rome; returns the denarii. */
    public static int sell(ServerPlayer p, Ware w, int loads, boolean pocket) {
        House h = house(p);
        boolean here = SenateService.inRome(p);
        int n = Math.min(loads, pocket ? here ? p.getInventory().countItem(w.thing()) / w.pack() : 0 : h.stock(w.id()));
        if (n <= 0) return 0;
        Quote q = TradeState.get(p.serverLevel()).quote(w.id());
        int denarii = TradeRules.sale(w.base(), q.mood, q.want, q.glut, n, factor());
        if (pocket) take(p, w.thing(), n * w.pack()); else h.add(w.id(), -n);
        q.glut += n * TradeRules.PER_LOAD;
        pay(p, h, denarii);
        io.github.iixtapout.rebuildrome.skill.Deeds.count(p, "trades");
        TradeState.get(p.serverLevel()).setDirty();
        return denarii;
    }

    /** Buys so many loads for his rooms; returns how many he got. */
    public static int buy(ServerPlayer p, Ware w, int loads) {
        House h = house(p);
        Quote q = TradeState.get(p.serverLevel()).quote(w.id());
        int n = Math.min(loads, h.free());
        boolean free = p.getAbilities().instabuild;
        while (n > 0 && !free && TradeRules.purchase(w.base(), q.mood, q.want, q.glut, n, spread(p), factor()) > coins(p)) n--;
        if (n <= 0) {
            p.displayClientMessage(t(h.free() == 0 ? "full" : "poor").withStyle(ChatFormatting.RED), true);
            return 0;
        }
        if (!free) take(p, RRRegistries.DENARIUS.get(), TradeRules.purchase(w.base(), q.mood, q.want, q.glut, n, spread(p), factor()));
        q.glut -= n * TradeRules.PER_LOAD;
        h.add(w.id(), n);
        TradeState.get(p.serverLevel()).setDirty();
        return n;
    }

    // ------------------------------------------------------------------ trains of mules

    /** Loads of a ware that lie in the storehouses of a city. */
    private static int home(ServerLevel level, int colony, Ware w) {
        double own = Math.floor(IndustryState.get(level).of(colony).goods.getOrDefault(w.item(), 0.0));
        return (int) (own + Integrations.colonies().countInStorage(level, colony, w.thing())) / w.pack();
    }

    private static void load(ServerLevel level, int colony, Ware w, int loads) {
        Integrations.colonies().wake(level, colony);
        int left = loads * w.pack();
        var goods = IndustryState.get(level).of(colony).goods;
        int own = Math.min(left, (int) Math.floor(goods.getOrDefault(w.item(), 0.0)));
        if (own > 0) { goods.merge(w.item(), (double) -own, Double::sum); IndustryState.get(level).setDirty(); }
        if (left > own) Integrations.colonies().takeFromStorage(level, colony, w.thing(), left - own);
    }

    /** Camps of robbers so near to the way that they see every train. */
    static int camps(ServerLevel level, BlockPos a, BlockPos b) {
        return (int) BanditState.get(level).camps().stream().filter(c -> !c.cleared && CaravanRules.distanceToRoute(a.getX(), a.getZ(), b.getX(), b.getZ(), c.center.getX(), c.center.getZ()) < 100).count();
    }

    /** Sends goods from his city to Rome or back; returns the train. */
    public static Optional<CaravanState.Caravan> send(ServerPlayer p, int colony, boolean toRome, int guards, Map<String, Integer> cargo) {
        ServerLevel level = p.server.overworld();
        var rome = rome(level);
        var city = cities(p).stream().filter(c -> c.id() == colony).findFirst();
        House h = house(p);
        if (toRome) Integrations.colonies().wake(level, colony);
        Map<String, Integer> real = new LinkedHashMap<>();
        cargo.forEach((id, n) -> {
            Ware w = Ware.Registry.INSTANCE.of(id);
            if (w != null && n > 0 && city.isPresent()) real.put(id, Math.min(n, toRome ? home(level, colony, w) : h.stock(id)));
        });
        real.values().removeIf(n -> n <= 0);
        int loads = real.values().stream().mapToInt(Integer::intValue).sum();
        if (rome.isEmpty() || city.isEmpty() || loads == 0 || loads > TradeRules.WAGON * TradeRules.WAGONS || guards < 0 || guards > TradeRules.GUARDS || trains(level, p).size() >= 3) return Optional.empty();
        BlockPos a = city.get().center(), b = rome.get().center();
        int cost = freight(loads, a, b, guards);
        if (!p.getAbilities().instabuild && coins(p) < cost) {
            p.displayClientMessage(t("poor").withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        if (!p.getAbilities().instabuild) take(p, RRRegistries.DENARIUS.get(), cost);
        real.forEach((id, n) -> { if (toRome) load(level, colony, Ware.Registry.INSTANCE.of(id), n); else h.add(id, -n); });
        TradeState.get(level).setDirty();
        var c = CaravanService.freight(level, rome.get(), colony, a, toRome, p.getUUID(), real, guards, time(p, level, rome.get(), colony, a));
        tell(p, t(toRome ? "train.off" : "train.off.home", loads, city.get().name(), hours(c.end - c.start)).withStyle(ChatFormatting.GREEN));
        return Optional.of(c);
    }

    private static int freight(int loads, BlockPos a, BlockPos b, int guards) { return Math.max(1, (int) Math.round(TradeRules.freight(loads, Math.sqrt(a.distSqr(b)), guards) * RRConfig.PRICE_FACTOR.get())); }

    /** Messengers from his own office ride ahead and have fresh mules ready. */
    private static boolean swift(ServerPlayer p) { return io.github.iixtapout.rebuildrome.rome.desk.DeskService.level(p) >= 2; }

    private static long time(ServerPlayer p, ServerLevel level, SettlementState rome, int colony, BlockPos city) { return (long) (CaravanService.time(level, rome, colony, city) * (swift(p) ? 0.75 : 1)); }

    /** For the office: trains on the way, orders taken, days until the first of them is due (−1 = none). */
    public static int[] summary(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        var taken = house(p).orders.stream().filter(Order::taken).toList();
        return new int[]{trains(level, p).size(), taken.size(), taken.isEmpty() ? -1 : (int) taken.stream().mapToLong(o -> o.until - DiplomacyService.day(level)).min().getAsLong()};
    }

    private static int hours(long ticks) { return (int) Math.max(1, Math.round(ticks / 1000.0)); }

    private static List<CaravanState.Caravan> trains(ServerLevel level, ServerPlayer p) { return CaravanState.get(level).caravans().stream().filter(c -> p.getUUID().equals(c.owner)).toList(); }

    /** One of these trains has reached its goal. */
    public static void arrived(ServerLevel level, CaravanState.Caravan c) {
        TradeState st = TradeState.get(level);
        House h = st.house(c.owner);
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(c.owner);
        int in = 0, over = 0, denarii = 0;
        for (var e : c.cargo.entrySet()) {
            Ware w = Ware.Registry.INSTANCE.of(e.getKey());
            if (w == null) continue;
            if (c.toRome) {
                int n = Math.min(e.getValue(), h.free()), rest = e.getValue() - n;
                if (n > 0) h.add(w.id(), n);
                if (rest > 0) {                                                             // no room: the clerk sells it on the spot
                    Quote q = st.quote(w.id());
                    denarii += TradeRules.sale(w.base(), q.mood, q.want, q.glut, rest, factor());
                    q.glut += rest * TradeRules.PER_LOAD;
                }
                in += n;
                over += rest;
            } else {
                int n = e.getValue() * w.pack(), room = IndustryService.store(level, c.toColony, w.item(), n);
                if (n > room) IndustryState.get(level).of(c.toColony).goods.merge(w.item(), (double) (n - room), Double::sum);      // paid for: piled up in front of the storehouse if need be
                in += e.getValue();
            }
        }
        h.till += denarii;
        st.setDirty();
        RebuildRome.LOGGER.info("[Trade] train of {} loads has arrived, {} sold for {}", in + over, over, denarii);
        if (p != null) {
            MutableComponent m = t(c.toRome ? "train.in" : "train.in.home", in);
            if (over > 0) m.append(" ").append(t("train.over", over, denarii));
            tell(p, m.withStyle(ChatFormatting.GREEN).append(" ").append(button()));
        }
    }

    public static void robbed(ServerLevel level, CaravanState.Caravan c) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(c.owner);
        long now = level.getGameTime();
        if (p != null) tell(p, t("train.robbed", c.cargo.values().stream().mapToInt(Integer::intValue).sum(), (int) c.x(now), (int) c.z(now)).withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------------ the page

    /** Everything a player does there comes in as {@code trade …}. */
    public static boolean act(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return false;
        if (!near(p)) { p.displayClientMessage(t("far").withStyle(ChatFormatting.RED), true); return false; }
        books(level);
        House h = house(p);
        long day = DiplomacyService.day(level);
        if (h.offers < 0 || day - h.offers >= 2) offers(p, h, day, new Random(level.getSeed() ^ day * 911 ^ p.getUUID().getMostSignificantBits()));
        String what = a.length > 1 ? a[1] : "";
        Ware w = a.length > 2 ? Ware.Registry.INSTANCE.of(a[2]) : null;
        int n = a.length > 3 && a[3].matches("\\d{1,3}") ? Integer.parseInt(a[3]) : 0;
        switch (what) {
            case "sell" -> { if (w != null) sell(p, w, n, a.length > 4 && a[4].equals("pocket")); }
            case "buy" -> { if (w != null) buy(p, w, n); }
            case "stow" -> {
                if (w != null && SenateService.inRome(p)) {
                    int k = Math.min(Math.min(n, h.free()), p.getInventory().countItem(w.thing()) / w.pack());
                    if (k > 0) { take(p, w.thing(), k * w.pack()); h.add(w.id(), k); }
                }
            }
            case "take" -> {
                if (w != null && SenateService.inRome(p)) {
                    int k = Math.min(n, h.stock(w.id()));
                    if (k > 0) { h.add(w.id(), -k); give(p, w.thing(), k * w.pack()); }
                }
            }
            case "room" -> {
                int next = h.rooms + 1;
                if (next < TradeRules.ROOM.length) {
                    int cost = price(TradeRules.ROOM_PRICE[next]);
                    if (p.getAbilities().instabuild || coins(p) >= cost) { if (!p.getAbilities().instabuild) take(p, RRRegistries.DENARIUS.get(), cost); h.rooms = next; }
                }
            }
            case "accept" -> h.orders.stream().filter(o -> !o.taken() && a[2].equals("" + o.id)).findFirst().ifPresent(o -> { if (h.orders.stream().filter(Order::taken).count() < AT_ONCE) o.until = day + o.days; });
            case "deliver" -> h.orders.stream().filter(o -> a[2].equals("" + o.id)).findFirst().ifPresent(o -> deliver(p, h, o));
            case "send" -> {                                                                // send <home|rome> <city> <guards> wheat:3,iron:2
                Map<String, Integer> cargo = new LinkedHashMap<>();
                for (String s : a[5].split(",")) { String[] x = s.split(":"); cargo.put(x[0], Math.clamp(Integer.parseInt(x[1]), 0, 99)); }
                send(p, Integer.parseInt(a[3]), a[2].equals("rome"), Integer.parseInt(a[4]), cargo);
            }
            default -> {}
        }
        if (h.till > 0) {                                                                   // what the clerk has taken in meanwhile
            tell(p, t("till", h.till).withStyle(ChatFormatting.GOLD));
            pay(p, h, h.till);
            h.till = 0;
        }
        TradeState.get(level).setDirty();
        return RomeNetwork.page(p, "trade", page(p, h, day));
    }

    private static int price(int n) { return Math.max(1, (int) Math.round(n * RRConfig.PRICE_FACTOR.get())); }

    static CompoundTag page(ServerPlayer p, House h, long day) {
        ServerLevel level = p.server.overworld();
        TradeState st = TradeState.get(level);
        boolean here = SenateService.inRome(p);
        var cities = cities(p);
        var city = Integrations.colonies().colonyAt(p.serverLevel(), p.blockPosition()).filter(c -> cities.stream().anyMatch(x -> x.id() == c.id())).or(() -> cities.stream().findFirst());
        CompoundTag t = new CompoundTag();
        t.putBoolean("here", here);
        t.putInt("denarii", coins(p));
        t.putInt("rooms", h.rooms);
        t.putInt("full", h.full());
        t.putInt("space", TradeRules.ROOM[h.rooms]);
        if (h.rooms + 1 < TradeRules.ROOM.length) t.putInt("more", price(TradeRules.ROOM_PRICE[h.rooms + 1]));
        t.putDouble("factor", factor());
        t.putDouble("spread", spread(p));
        t.putBoolean("market", RomeDays.today(level) == Calendar.Event.MARKET);
        t.putLong("earned", h.earned);
        t.putInt("served", h.served);
        city.ifPresent(x -> Integrations.colonies().wake(level, x.id()));
        ListTag wares = new ListTag();
        for (Ware w : Ware.Registry.INSTANCE.all()) {
            Quote q = st.quote(w.id());
            CompoundTag c = new CompoundTag();
            c.putString("id", w.id());
            c.putString("item", w.item());
            c.putInt("pack", w.pack());
            c.putDouble("base", w.base());
            c.putDouble("mood", q.mood);
            c.putDouble("want", q.want);
            c.putDouble("glut", q.glut);
            c.putIntArray("past", q.past.stream().mapToInt(f -> Math.round(f * 100)).toArray());
            c.putInt("stock", h.stock(w.id()));
            c.putInt("pocket", p.getInventory().countItem(w.thing()) / w.pack());
            city.ifPresent(x -> c.putInt("home", home(level, x.id(), w)));
            ListTag why = new ListTag();
            for (Cause x : causes(level, w)) why.add(net.minecraft.nbt.StringTag.valueOf(json(p, x.why)));
            if (q.glut > 0.16) why.add(net.minecraft.nbt.StringTag.valueOf(json(p, t("why.glut"))));
            if (why.isEmpty() && Math.abs(q.mood) > 0.14) why.add(net.minecraft.nbt.StringTag.valueOf(json(p, t(q.mood > 0 ? "why.up" : "why.down"))));
            c.put("why", why);
            wares.add(c);
        }
        t.put("wares", wares);
        var rome = rome(level);
        t.putBoolean("fast", swift(p));
        if (city.isPresent() && rome.isPresent()) {
            BlockPos a = city.get().center(), b = rome.get().center();
            t.putInt("city", city.get().id());
            t.putString("cityName", city.get().name());
            t.putDouble("distance", Math.sqrt(a.distSqr(b)));
            t.putInt("camps", camps(level, a, b));
            t.putInt("hours", hours(time(p, level, rome.get(), city.get().id(), a)));
            t.putDouble("price", RRConfig.PRICE_FACTOR.get());
        }
        ListTag trains = new ListTag();
        long now = level.getGameTime();
        for (var x : trains(level, p)) {
            CompoundTag c = new CompoundTag();
            c.putBoolean("rome", x.toRome);
            c.putInt("loads", x.cargo.values().stream().mapToInt(Integer::intValue).sum());
            c.putDouble("way", CaravanRules.progress(x.start, x.end, now));
            c.putInt("hours", hours(x.end - now));
            c.putInt("guards", x.guards);
            trains.add(c);
        }
        t.put("trains", trains);
        ListTag orders = new ListTag();
        for (Order o : h.orders) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", o.id);
            c.putString("customer", o.customer);
            c.putString("name", json(p, customer(o)));
            c.putString("ware", o.ware);
            c.putInt("loads", o.loads);
            c.putInt("reward", o.reward);
            c.putInt("regard", o.regard);
            c.putInt("days", o.taken() ? (int) (o.until - day) : o.days);
            c.putBoolean("taken", o.taken());
            orders.add(c);
        }
        t.put("orders", orders);
        t.putBoolean("busy", h.orders.stream().filter(Order::taken).count() >= AT_ONCE);
        return t;
    }

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.server.registryAccess()); }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.trade." + key, args); }

    static MutableComponent button() { return t("open").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rom handel"))); }

    private static void tell(ServerPlayer p, Component c) { p.sendSystemMessage(c); }
}
