package io.github.iixtapout.rebuildrome.diplomacy.province;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Tax;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Watch;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.Work;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceState.Province;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.rome.affairs.Affair;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.trade.TradeService;
import io.github.iixtapout.rebuildrome.rome.trade.TradeState;
import io.github.iixtapout.rebuildrome.rome.trade.Ware;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Conquered towns and how they are governed (docs/systeme/provinzen.md): taxes, soldiers, a governor out of the senate, Roman buildings; unrest that ends
 * in a revolt, or years of peace that make Romans of them.
 */
public final class ProvinceService {
    private ProvinceService() {}

    public static boolean on() { return RRConfig.PROVINCES.get(); }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.province." + key, args); }

    // ------------------------------------------------------------------ whose they are

    /** The towns of a realm of players; Rome itself is no province. */
    public static List<SettlementState> of(ServerLevel level, String faction) {
        return SettlementManager.get(level).all().stream().filter(s -> faction != null && faction.equals(s.factionId()) && !SenateService.isRome(s)).sorted(Comparator.comparingInt(SettlementState::rank).reversed().thenComparing(SettlementState::name)).toList();
    }

    static List<SettlementState> mine(ServerPlayer p) { return of(p.server.overworld(), DiplomacyService.playerFaction(p).orElse(null)); }

    /** How it is governed; a town that was conquered before all this existed has calmed down by now. */
    public static Province province(ServerLevel level, SettlementState s) {
        ProvinceState st = ProvinceState.get(level);
        Province v = st.known(s.id());
        if (v == null) {
            v = st.of(s.id());
            v.unrest = 30;
            v.conquered = DiplomacyService.day(level);
            st.setDirty();
        }
        return v;
    }

    /** Called when a town falls, before it changes hands. */
    public static void conquered(ServerLevel level, SettlementState s, String old) {
        ProvinceState st = ProvinceState.get(level);
        Province v = st.known(s.id());
        double loyal = v == null ? 0 : v.loyalty / 2;                                          // it has been Roman before
        String former = v != null && !v.former.isEmpty() ? v.former : old == null ? "" : old;
        st.remove(s.id());
        v = st.of(s.id());
        v.former = former;
        v.loyalty = loyal;
        v.conquered = DiplomacyService.day(level);
        st.setDirty();
    }

    /** Somebody governs a province and is not in Rome. */
    public static boolean away(ServerLevel level, Figure f) { return on() && f != null && ProvinceState.get(level).all().values().stream().anyMatch(v -> v.governor == f); }

    /** Where he is, for his page. */
    public static String where(ServerLevel level, Figure f) {
        for (var e : ProvinceState.get(level).all().entrySet()) if (e.getValue().governor == f) return SettlementManager.get(level).get(e.getKey()).map(SettlementState::name).orElse("");
        return "";
    }

    /** Votes of the towns that have become Roman. */
    public static int votes(ServerPlayer p) {
        if (!on()) return 0;
        ServerLevel level = p.server.overworld();
        long n = mine(p).stream().filter(s -> province(level, s).loyalty >= ProvinceRules.CIVITAS).count();
        return (int) Math.min(ProvinceRules.CITIZENS_MOST, n) * ProvinceRules.CITIZENS_VOTES;
    }

    /** More men stand in a town with Roman soldiers. */
    public static double men(ServerLevel level, SettlementState s) {
        Province v = on() ? ProvinceState.get(level).known(s.id()) : null;
        return v == null ? 1 : v.watch.men;
    }

    // ------------------------------------------------------------------ the day

    private static double far(ServerLevel level, SettlementState s, String faction) {
        double best = Double.MAX_VALUE;
        var rome = CapitalService.rome(level);
        if (rome != null) best = Math.sqrt(rome.site.distSqr(s.center()));
        for (ServerPlayer p : members(level, faction)) for (ColonyAccess.ColonyInfo c : colonies(p)) best = Math.min(best, Math.sqrt(c.center().distSqr(s.center())));
        return best == Double.MAX_VALUE ? 1000 : best;
    }

    private static List<ServerPlayer> members(ServerLevel level, String faction) {
        return level.getServer().getPlayerList().getPlayers().stream().filter(p -> faction.equals(DiplomacyState.get(level).playerFaction(p.getUUID()))).toList();
    }

    private static List<ColonyAccess.ColonyInfo> colonies(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        return Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), p)).toList();
    }

    private static int wars(ServerLevel level, String faction) {
        DiplomacyState ds = DiplomacyState.get(level);
        return (int) SettlementManager.get(level).all().stream().map(SettlementState::factionId).filter(f -> f != null && !f.equals(faction)).distinct().filter(f -> ds.relation(faction, f).war()).count();
    }

    static double heading(ServerLevel level, SettlementState s, Province v, String faction) {
        return ProvinceRules.heading(v.tax, v.watch, v.governor, v.works, v.loyalty, far(level, s, faction), wars(level, faction), RRConfig.PROVINCE_UNREST.get());
    }

    static int income(SettlementState s, Province v) { return ProvinceRules.income(s.rank(), v.tax, v.governor, v.works, v.loyalty); }

    /** One day in all towns of a realm whose people are there. */
    public static void onNewDay(ServerLevel level, String faction, Random rnd) {
        List<ServerPlayer> people = members(level, faction);
        for (SettlementState s : of(level, faction)) day(level, s, faction, people, rnd.nextDouble() * 2 - 1, rnd.nextDouble(), rnd.nextDouble(), rnd);
        ProvinceState.get(level).setDirty();
    }

    /** @param luck of the day, {@code anger} decides about a revolt, {@code arms} whether the soldiers keep it down */
    public static void day(ServerLevel level, SettlementState s, String faction, List<? extends ServerPlayer> people, double luck, double anger, double arms, Random rnd) {
        Province v = province(level, s);
        long today = DiplomacyService.day(level);
        for (Work w : List.copyOf(v.building.keySet())) if (today >= v.building.get(w)) {
            v.building.remove(w);
            v.works.add(w);
            tell(people, t("built", t("work." + w.id()), s.name()).withStyle(ChatFormatting.GOLD));
        }
        double before = v.unrest;
        v.unrest = ProvinceRules.next(v.unrest, heading(level, s, v, faction), luck);
        boolean roman = v.loyalty >= ProvinceRules.CIVITAS;
        v.loyalty = ProvinceRules.loyal(v.loyalty, v.unrest, v.governor, v.works);
        if (!roman && v.loyalty >= ProvinceRules.CIVITAS) {
            tell(people, t("civitas", s.name()).withStyle(ChatFormatting.GOLD));
            DiplomacyState.get(level).addChronicle(today, "rebuildrome.chronicle.civitas", s.name());
        }
        taxes(level, s, v, faction, people);
        if (v.governor != null && today > v.since && (today - v.since) % ProvinceRules.TERM == 0) for (ServerPlayer p : people) {
            boolean rival = v.governor == FigureService.rival(p);
            FigureService.like(p, v.governor, rival ? 3 : 5);
            if (rival) FigureService.weaken(p, -4);                                             // a province makes a man rich
        }
        if (v.unrest >= ProvinceRules.REVOLT && RRConfig.PROVINCE_UNREST.get() > 0 && anger < ProvinceRules.revolt(v.unrest)) {
            if (arms < ProvinceRules.held(v.watch, v.works)) {
                v.unrest -= 25;
                v.loyalty = Math.max(0, v.loyalty - 10);
                tell(people, t("held", s.name()).withStyle(ChatFormatting.GOLD));
            } else breakAway(level, s, faction, people);
            return;
        }
        if (v.unrest >= ProvinceRules.WARNING && (before < ProvinceRules.WARNING || today - v.told >= 4)) {
            v.told = today;
            tell(people, t("angry", s.name(), Math.round(v.unrest)).withStyle(ChatFormatting.RED));
            for (ServerPlayer p : people) AffairService.province(p, Affair.UPRISING, s);
        } else if (v.governor == Figure.CORVUS && today - v.since >= 4 && rnd.nextDouble() < 0.1) for (ServerPlayer p : people) AffairService.province(p, Affair.EXTORTION, s);
        else if (v.loyalty >= 35 && v.unrest < 40 && rnd.nextDouble() < 0.06) for (ServerPlayer p : people) AffairService.province(p, Affair.DELEGATION, s);
    }

    private static void tell(List<? extends ServerPlayer> people, Component c) { people.forEach(p -> p.sendSystemMessage(c)); }

    private static void taxes(ServerLevel level, SettlementState s, Province v, String faction, List<? extends ServerPlayer> people) {
        DiplomacyState ds = DiplomacyState.get(level);
        int net = income(s, v) - ProvinceRules.pay(v.watch, v.governor, v.works);
        if (net < 0 && ds.tribute(faction) < -net) {
            v.watch = Watch.values()[Math.max(0, v.watch.ordinal() - 1)];
            tell(people, t("unpaid", s.name()).withStyle(ChatFormatting.RED));
            return;
        }
        ServerPlayer p = people.isEmpty() ? null : people.getFirst();
        List<Ware> goods = v.kind && net > 0 && p != null && TradeService.on(level) ? wares(s) : List.of();
        if (goods.isEmpty()) { ds.addTribute(faction, net); return; }
        // goods are worth a little more than the coins, as nobody has to turn them into money first
        v.rest += net * 1.15;
        var house = TradeState.get(level).house(p.getUUID());
        for (int k = 0; k < 12; k++) {
            Ware w = goods.get(k % goods.size());
            double price = Math.max(1, w.base() * RRConfig.PRICE_FACTOR.get());
            if (v.rest < price || house.free() <= 0) break;
            v.rest -= price;
            house.store(w.id());
        }
        if (house.free() <= 0 && v.rest >= 1) { ds.addTribute(faction, (int) v.rest); v.rest -= (int) v.rest; }
        TradeState.get(level).setDirty();
    }

    /** What the people of the town are known for. */
    static List<Ware> wares(SettlementState s) { return Ware.Registry.INSTANCE.all().stream().filter(w -> w.peoples().contains(s.culture())).toList(); }

    /** They drive the Romans out: the town belongs to its old realm again and is at war with the player. */
    public static void breakAway(ServerLevel level, SettlementState s, String faction, List<? extends ServerPlayer> people) {
        ProvinceState st = ProvinceState.get(level);
        Province v = province(level, s);
        String back = !v.former.isEmpty() && Integrations.factions().factionExists(v.former) ? v.former : Integrations.factions().createAiFaction(s.name(), s.culture()).orElse(null);
        if (back == null) return;
        for (Mob m : Garrison.men(level, s.center(), s.id())) m.discard();                       // the guards go over to them
        s.setFactionId(back);
        s.setLastMuster(-1);
        SettlementManager.get(level).setDirty();
        Figure was = v.governor;
        v.governor = null;
        v.watch = Watch.NONE;
        v.unrest = 50;
        v.loyalty *= 0.5;
        st.setDirty();
        DiplomacyService.set(level, faction, back, DiplomacyState.get(level).relation(faction, back).withReputation(-70).withFlags(true, false, false));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.revolt", s.name());
        if (SettlementGrowthService.entitiesLoaded(level, s.center())) SettlementGrowthService.reinforce(level, s);
        tell(people, t("revolt", s.name()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        for (ServerPlayer p : people) {
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 1.5f, 0.7f);
            if (was != null) FigureService.like(p, was, -10);
            if (SenateService.on(level)) SenateService.member(p).standing(RRConfig.SENATE_LENIENT.get() ? -1 : -3);
        }
        RebuildRome.LOGGER.info("[Province] {} breaks away and goes back to {}", s.name(), back);
    }

    // ------------------------------------------------------------------ what affairs do

    /** {@code unrest}, {@code loyalty}: by so much; {@code mild}: only half the taxes; {@code recall}: the governor comes home. */
    public static void change(ServerLevel level, UUID town, String what, int by) {
        SettlementState s = town == null ? null : SettlementManager.get(level).get(town).orElse(null);
        if (s == null) return;
        Province v = province(level, s);
        switch (what) {
            case "unrest" -> v.unrest = Math.clamp(v.unrest + by, 0, 100);
            case "loyalty" -> { if (v.loyalty < ProvinceRules.CIVITAS) v.loyalty = Math.clamp(v.loyalty + by, 0, ProvinceRules.CIVITAS); }
            case "mild" -> v.tax = Tax.MILD;
            case "recall" -> v.governor = null;
            default -> throw new IllegalArgumentException(what);
        }
        ProvinceState.get(level).setDirty();
    }

    /** The player shows himself with his army in an angry town; also sets up buildings that were ordered while nobody was near. */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!on() || event.getServer().getTickCount() % 40 != 29) return;
        ServerLevel level = event.getServer().overworld();
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            if (p.level() != level) continue;
            String own = DiplomacyState.get(level).playerFaction(p.getUUID());
            SettlementState s = own == null ? null : SettlementManager.get(level).nearest(p.blockPosition(), 220).orElse(null);
            if (s == null || !own.equals(s.factionId()) || SenateService.isRome(s)) continue;
            ProvinceWorks.raise(level, s, province(level, s));
            if (!s.center().closerThan(p.blockPosition(), 70)) continue;
            long men = level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), m -> Integrations.units().isOwnedBy(m, p.getUUID())).size();
            if (men >= SHOW) AffairService.deed(p, "pacify");
        }
    }

    /** So many men are an army for them. */
    public static final int SHOW = 6;

    // ------------------------------------------------------------------ the page

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.server.registryAccess()); }

    private static int price(Work w) { return Math.max(1, Pace.price(w.price)); }

    private static double stock(ServerPlayer p, String item) {
        Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
        ServerLevel level = p.server.overworld();
        double n = p.getInventory().countItem(i);
        for (var c : colonies(p)) n += Math.floor(IndustryState.get(level).of(c.id()).goods.getOrDefault(item, 0.0)) + Integrations.colonies().countInStorage(level, c.id(), i);
        return n;
    }

    private static void use(ServerPlayer p, String item, int count) {
        Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
        ServerLevel level = p.server.overworld();
        int left = count;
        for (var c : colonies(p)) {
            var goods = IndustryState.get(level).of(c.id()).goods;
            int n = Math.min(left, (int) Math.floor(goods.getOrDefault(item, 0.0)));
            if (n > 0) { goods.merge(item, (double) -n, Double::sum); IndustryState.get(level).setDirty(); left -= n; }
            if (left > 0) left -= Integrations.colonies().takeFromStorage(level, c.id(), i, left);
        }
        if (left > 0) p.getInventory().clearOrCountMatchingItems(q -> q.is(i), left, p.inventoryMenu.getCraftSlots());
    }

    public static boolean open(ServerPlayer p, UUID pick) {
        if (!on()) return false;
        ServerLevel level = p.server.overworld();
        String own = DiplomacyService.playerFaction(p).orElse("");
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (SettlementState s : mine(p)) {
            Province v = province(level, s);
            CompoundTag c = new CompoundTag();
            c.putUUID("id", s.id());
            c.putString("name", s.name());
            c.putString("culture", s.culture());
            c.putInt("rank", s.rank());
            c.putBoolean("capital", s.capital());
            c.putInt("far", (int) Math.sqrt(s.center().distSqr(p.blockPosition())));
            c.putDouble("unrest", v.unrest);
            c.putDouble("heading", heading(level, s, v, own));
            c.putDouble("loyalty", v.loyalty);
            c.putInt("income", income(s, v));
            c.putInt("pay", ProvinceRules.pay(v.watch, v.governor, v.works));
            c.putString("tax", v.tax.id());
            c.putString("watch", v.watch.id());
            c.putString("governor", v.governor == null ? "" : v.governor.id());
            c.putBoolean("kind", v.kind);
            MutableComponent goods = Component.empty();
            for (Ware w : wares(s)) goods.append(goods.getSiblings().isEmpty() ? "" : ", ").append(TradeService.name(w));
            c.putString("goods", json(p, goods));
            c.putString("reasons", json(p, reasons(level, s, v, own)));
            ListTag works = new ListTag();
            for (Work w : Work.values()) {
                CompoundTag b = new CompoundTag();
                b.putString("id", w.id());
                b.putInt("price", price(w));
                b.putInt("days", w.days);
                b.putString("state", v.works.contains(w) ? "done" : v.building.containsKey(w) ? "building" : "");
                if (v.building.containsKey(w)) b.putInt("left", (int) Math.max(1, v.building.get(w) - DiplomacyService.day(level)));
                MutableComponent need = Component.empty();
                boolean have = p.getAbilities().instabuild || p.getInventory().countItem(RRRegistries.DENARIUS.get()) >= price(w);
                for (var e : w.goods.entrySet()) {
                    double n = stock(p, e.getKey());
                    have &= n >= e.getValue() || p.getAbilities().instabuild;
                    need.append(need.getSiblings().isEmpty() ? "" : ", ").append(e.getValue() + " ").append(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getKey()))).getHoverName()).append(" (" + (int) n + ")");
                }
                b.putString("need", json(p, need));
                b.putBoolean("have", have);
                works.add(b);
            }
            c.put("works", works);
            l.add(c);
        }
        t.put("provinces", l);
        ListTag men = new ListTag();
        if (FigureService.on(level) && SenateService.on(level)) for (Figure f : Figure.values()) if (ProvinceRules.governs(f)) {
            CompoundTag c = new CompoundTag();
            c.putString("id", f.id());
            c.putInt("regard", FigureService.regard(p, f));
            c.putString("in", away(level, f) ? where(level, f) : "");
            c.putBoolean("rival", f == FigureService.rival(p));
            c.putString("no", refuses(p, f));
            men.add(c);
        }
        t.put("men", men);
        t.putInt("tribute", DiplomacyState.get(level).tribute(own));
        t.putBoolean("trade", TradeService.on(level));
        t.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        if (pick != null) t.putUUID("pick", pick);
        return RomeNetwork.page(p, "provinces", t);
    }

    /** What drives the unrest up and down, line by line. */
    private static Component reasons(ServerLevel level, SettlementState s, Province v, String own) {
        MutableComponent c = t("why");
        List<Object[]> l = new ArrayList<>();
        l.add(new Object[]{t("why.foreign"), 30.0});
        l.add(new Object[]{t("why.tax." + v.tax.id()), v.tax.unrest});
        if (v.watch != Watch.NONE) l.add(new Object[]{t("watch." + v.watch.id()), v.watch.unrest});
        l.add(new Object[]{v.governor == null ? t("why.nobody") : Component.translatable(v.governor.key("short")), ProvinceRules.style(v.governor).unrest()});
        for (Work w : v.works) if (w.unrest != 0) l.add(new Object[]{t("work." + w.id()), w.unrest});
        l.add(new Object[]{t("why.far"), Math.min(12, far(level, s, own) / 200)});
        int wars = wars(level, own);
        if (wars > 0) l.add(new Object[]{t("why.wars"), Math.min(9.0, wars * 3)});
        if (v.loyalty >= 1) l.add(new Object[]{t("why.loyal"), -v.loyalty * 0.2 - (v.loyalty >= ProvinceRules.CIVITAS ? ProvinceRules.CITIZENS_CALM : 0)});
        for (Object[] x : l) {
            long n = Math.round((Double) x[1]);
            if (n != 0) c.append("\n").append(Component.literal((n > 0 ? "+" : "−") + Math.abs(n) + " ").withStyle(n > 0 ? ChatFormatting.RED : ChatFormatting.GREEN)).append((Component) x[0]);
        }
        return c;
    }

    /** Why a senator does not go; empty = he does. */
    static String refuses(ServerPlayer p, Figure f) {
        ServerLevel level = p.server.overworld();
        if (away(level, f)) return "away";
        boolean rival = f == FigureService.rival(p);
        if (SenateService.member(p).office < (rival ? 2 : 1) && !SenateService.member(p).emperor) return rival ? "office2" : "office";
        return !rival && FigureService.regard(p, f) < 10 ? "regard" : "";
    }

    /** {@code province [town]}, {@code province <town> tax|watch|governor|kind|build <what>}, {@code province collect}. */
    public static boolean act(ServerPlayer p, String[] a) {
        if (!on()) return false;
        ServerLevel level = p.server.overworld();
        if (a.length == 1) return open(p, null);
        if (a[1].equals("collect")) { DiplomacyService.collectTribute(p); return open(p, null); }
        UUID id = UUID.fromString(a[1]);
        SettlementState s = mine(p).stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (s == null || a.length == 2) return open(p, id);
        Province v = province(level, s);
        switch (a[2]) {
            case "tax" -> v.tax = Tax.of(a[3]);
            case "watch" -> v.watch = Watch.of(a[3]);
            case "kind" -> v.kind = !v.kind;
            case "governor" -> {
                Figure f = Figure.of(a[3]);
                if (f != null && !refuses(p, f).isEmpty() || f == null && v.governor == null) return false;
                if (v.governor != null) FigureService.like(p, v.governor, DiplomacyService.day(level) - v.since < 5 ? -6 : -2);
                v.governor = f;
                v.since = DiplomacyService.day(level);
                if (f != null) {
                    FigureService.remember(p, f, f == FigureService.rival(p) ? 6 : 10, "province", s.name());
                    p.sendSystemMessage(t("goes", Component.translatable(f.key("")), s.name()).withStyle(ChatFormatting.GOLD));
                }
            }
            case "build" -> {
                Work w = Work.of(a[3]);
                boolean free = p.getAbilities().instabuild;
                if (w == null || v.works.contains(w) || !v.building.isEmpty()) return false;
                if (!free && (p.getInventory().countItem(RRRegistries.DENARIUS.get()) < price(w) || w.goods.entrySet().stream().anyMatch(e -> stock(p, e.getKey()) < e.getValue()))) return false;
                if (!free) {
                    p.getInventory().clearOrCountMatchingItems(q -> q.is(RRRegistries.DENARIUS.get()), price(w), p.inventoryMenu.getCraftSlots());
                    w.goods.forEach((k, n) -> use(p, k, n));
                }
                v.building.put(w, DiplomacyService.day(level) + w.days);
                if (w == Work.ROAD) road(level, p, s);
                ProvinceWorks.raise(level, s, v);
                p.sendSystemMessage(t("begins", t("work." + w.id()), s.name(), w.days).withStyle(ChatFormatting.GOLD));
            }
            default -> { return false; }
        }
        ProvinceState.get(level).setDirty();
        return open(p, id);
    }

    /** A Roman road from his nearest city, if there is none yet. */
    private static void road(ServerLevel level, ServerPlayer p, SettlementState s) {
        var nodes = RoadService.nodes(level);
        var there = nodes.stream().filter(n -> n.center().equals(s.center())).findFirst();
        var here = nodes.stream().filter(n -> colonies(p).stream().anyMatch(c -> c.center().closerThan(n.center(), 40))).min(Comparator.comparingDouble(n -> n.center().distSqr(s.center())));
        if (there.isPresent() && here.isPresent()) RoadService.schedule(level, here.get(), there.get(), true);
    }

    /** What a day brings altogether, for the desk: {towns, denarii, highest unrest}. */
    public static int[] sum(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        int n = 0, money = 0, worst = 0;
        for (SettlementState s : mine(p)) {
            Province v = province(level, s);
            n++;
            money += income(s, v) - ProvinceRules.pay(v.watch, v.governor, v.works);
            worst = Math.max(worst, (int) Math.round(v.unrest));
        }
        return new int[]{n, money, worst};
    }
}
