package io.github.iixtapout.rebuildrome.town;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.monument.HouseRules;
import io.github.iixtapout.rebuildrome.monument.HouseState;
import io.github.iixtapout.rebuildrome.monument.MonumentRegistry;
import io.github.iixtapout.rebuildrome.monument.MonumentRules;
import io.github.iixtapout.rebuildrome.monument.MonumentService;
import io.github.iixtapout.rebuildrome.monument.MonumentState;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.town.TownState.House;
import io.github.iixtapout.rebuildrome.town.TownState.Site;
import io.github.iixtapout.rebuildrome.town.TownState.Town;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The player's town: teams raise what he orders, people move into the houses and pay taxes (docs/systeme/stadt.md). Nobody has to be supplied:
 * a building is paid when it is ordered, from the storehouse, and what is missing there with coins.
 */
public final class TownService {
    private TownService() {}

    static final List<Consumer<ColonyAccess.BuildingFinished>> FINISHED = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static final String COIN = "rebuildrome:denarius";

    // ------------------------------------------------------------------ the teams

    public static void onServerTick(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        if (tick % 2 != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (TownState.get(level).towns().isEmpty()) continue;
            for (Town t : TownState.get(level).towns()) {
                build(level, t, 0.1);
                if (tick % 40 == 0) live(level, t, 2);
            }
        }
    }

    /** So many teams work at the same time, the oldest orders first. */
    public static int crews(Town t) {
        int more = 0;
        for (House h : t.houses) more += TownBuilding.at(h.kind().crews(), h.level);
        return TownRules.crews(more);
    }

    public static double speed(Town t) {
        int yard = 0;
        for (House h : t.houses) if (h.kind().yard()) yard = Math.max(yard, h.level);
        return TownRules.speed(yard) * (1 + t.lessons) * RRConfig.BUILD_SPEED.get();
    }

    /** Lets the teams work for so many seconds. */
    public static void build(ServerLevel level, Town t, double seconds) {
        if (t.sites.isEmpty()) return;
        int teams = crews(t);
        for (Site s : List.copyOf(t.sites)) {
            if (teams-- <= 0) break;
            if (level.getGameTime() % 40 < 2) CityService.keepLoaded(level, s.house.low.getX(), s.house.low.getZ(), s.house.high.getX() - s.house.low.getX() + 1, s.house.high.getZ() - s.house.low.getZ() + 1);
            if (!Construction.loaded(level, s.house)) continue;
            clear(level, t, s);
            if (s.rough) {
                if (s.earth == null) s.earth = io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.submitUrgent(level, io.github.iixtapout.rebuildrome.city.FreeBuild.ground(level, t, s.house));
                if (!s.earth.isDone()) continue;
                s.rough = false;
            }
            if (s.work == null) s.work = Construction.of(level, s);
            if (s.work == null) {                                             // the blueprint is gone: money back
                cancel(level, t, s.house.anchor, null);
                continue;
            }
            s.done = Math.min(s.needs, s.done + seconds);
            if (s.work.step(level, s)) finish(level, t, s);
        }
        TownState.get(level).setDirty();
    }

    /** Before the first stone: orchards and beds make way. */
    private static void clear(ServerLevel level, Town t, Site s) {
        if (!s.cleared && s.cursor == 0 && !s.upgrade()) io.github.iixtapout.rebuildrome.city.LotGreen.clearFor(level, t, s.house);
        s.cleared = true;
    }

    /** Debug, tests and the creative mode: everything ordered stands at once. */
    public static void finishAll(ServerLevel level, Town t) {
        for (int n = 0; n < 4000 && !t.sites.isEmpty(); n++) for (Site s : List.copyOf(t.sites)) {
            clear(level, t, s);
            if (s.work == null) s.work = Construction.of(level, s);
            s.done = s.needs;
            if (s.work == null) t.sites.remove(s);
            else if (s.work.step(level, s)) finish(level, t, s);
        }
    }

    private static void finish(ServerLevel level, Town t, Site s) {
        t.sites.remove(s);
        boolean fresh = s.house.level == 0;
        s.house.level = s.level;
        if (fresh) t.houses.add(s.house);
        t.include(s.house.low.getX() - 16, s.house.low.getZ() - 16, s.house.high.getX() + 16, s.house.high.getZ() + 16);
        TownState.get(level).setDirty();
        stands(level, t, s.house, true);
        FINISHED.forEach(l -> l.accept(new ColonyAccess.BuildingFinished(level, t.id, s.house.anchor, s.house.low, s.house.high, s.house.level)));
        for (ServerPlayer p : members(level, t)) {
            p.displayClientMessage(Component.translatable(s.level > 1 ? "rebuildrome.town.raised" : "rebuildrome.town.built", Component.translatable(io.github.iixtapout.rebuildrome.city.CityOrders.name(s.house.path)), s.level).withStyle(ChatFormatting.GOLD), false);
            if (p.blockPosition().distSqr(s.house.anchor) < 64 * 64) level.playSound(null, s.house.anchor, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.4f, 1.1f);
        }
        RebuildRome.LOGGER.info("[Town] {}: {} level {} at {}", t.name, s.house.path, s.house.level, s.house.anchor.toShortString());
    }

    /** Tells monuments and town houses that a building stands (or stands higher). */
    static void stands(ServerLevel level, Town t, House h, boolean tell) {
        if (HouseRules.parse(h.path + h.level) != null) HouseState.get(level).put(t.id, new HouseState.Entry(h.anchor, h.path, h.level, 0, "Roma", h.turns));
        String path = h.leveled ? h.path + h.level : h.path;
        if (MonumentRules.definitionFor(path, MonumentRegistry.INSTANCE.all()).isPresent()) MonumentService.stands(level, t.id, t.name, new MonumentState.Site(path, h.anchor), tell);
    }

    // ------------------------------------------------------------------ the people

    /** Every other second: people come and go, taxes in the morning, goods of the shops. */
    public static void live(ServerLevel level, Town t, double seconds) {
        double before = t.people;
        t.people = TownRules.move(t.people, TownRules.room(homes(t), mood(level, t)), seconds * RRConfig.BUILD_SPEED.get());
        if ((int) before != (int) t.people) TownState.get(level).setDirty();
        long day = level.getDayTime() / 24000L;
        if (t.taxed == day) return;
        if (t.taxed >= 0 && day > t.taxed) taxes(level, t);
        t.taxed = day;
        TownState.get(level).setDirty();
    }

    static void taxes(ServerLevel level, Town t) {
        int coins = tax(level, t);
        if (coins > 0) {
            IndustryState.get(level).of(t.id).goods.merge(COIN, (double) coins, Double::sum);
            for (ServerPlayer p : members(level, t)) p.sendSystemMessage(Component.translatable("rebuildrome.town.taxes", coins, t.name).withStyle(ChatFormatting.GRAY));
        }
        for (House h : t.houses) h.kind().goods().forEach((item, by) -> IndustryService.store(level, t.id, item, TownBuilding.at(by, h.level)));
        IndustryState.get(level).setDirty();
    }

    public static int tax(ServerLevel level, Town t) {
        int percent = 0;
        for (House h : t.houses) percent += TownBuilding.at(h.kind().tax(), h.level);
        return TownRules.tax(t.people, mood(level, t), percent, RRConfig.REWARD_FACTOR.get());
    }

    public static int homes(Town t) {
        int n = 0;
        for (House h : t.houses) n += TownBuilding.at(h.kind().homes(), h.level);
        return n;
    }

    /** Each kind of building counts once, with its best one: ten taverns make nobody happier than one. */
    public static int mood(ServerLevel level, Town t) {
        Map<String, Integer> best = new java.util.HashMap<>();
        for (House h : t.houses) best.merge(h.path, TownBuilding.at(h.kind().mood(), h.level), Math::max);
        return TownRules.mood(best.values().stream().mapToInt(Integer::intValue).sum(), t.festive >= level.getDayTime() / 24000L ? 15 : 0);
    }

    // ------------------------------------------------------------------ orders

    /** Why something cannot be ordered, or that it can. */
    public enum Answer { ORDERED, BUSY, HIGHEST, TIER, POOR, BLOCKED }

    /** What an order would take from the storehouse, and what the merchants want for the rest. */
    public record Offer(TownRules.Cost cost, int coins, int seconds, boolean enough) {}

    /** Highest level a building may have in a town of this tier: one more than the tier asks for. */
    public static int highest(ServerLevel level, Town t, House h) {
        if (!h.leveled) return 1;
        int top = 0;
        while (top < HouseRules.MAX_LEVEL && BlueprintLocator.exists(h.blueprint(top + 1) + ".blueprint")) top++;
        return top;
    }

    public static int allowed(ServerLevel level, Town t) { return io.github.iixtapout.rebuildrome.city.GrowthRules.allowed(io.github.iixtapout.rebuildrome.empire.EmpireState.get(level).tierOrder(t.id)); }

    public static Offer offer(ServerLevel level, Town t, ServerPlayer p, House h, int to) {
        TownRules.Cost raw = BuildCost.of(h.blueprint(to), h.level > 0 && h.leveled ? h.blueprint(h.level) : null);
        int[] saved = new int[Stuff.values().length];
        for (House o : t.houses) for (Stuff s : Stuff.values()) {
            var l = o.kind().saves().get(s.name().toLowerCase(java.util.Locale.ROOT));
            if (l != null) saved[s.ordinal()] = Math.max(saved[s.ordinal()], TownBuilding.at(l, o.level));
        }
        double share = io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.goods(io.github.iixtapout.rebuildrome.rome.experts.ExpertService.level(level, t.id, io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft.ARCHITECT));
        TownRules.Cost cost = raw.times(RRConfig.BUILD_COST.get() * share, saved);
        int coins = missing(level, t, cost), seconds = TownRules.seconds(cost.blocks(), speed(t));
        return new Offer(cost, coins, seconds, coins <= purse(level, t, p));
    }

    /** Orders a new building. */
    public static Answer order(ServerLevel level, Town t, ServerPlayer p, House h, boolean free) {
        if (t.site(h.anchor) != null) return Answer.BUSY;
        if (!BlueprintLocator.exists(h.blueprint(1) + ".blueprint")) return Answer.BLOCKED;
        return start(level, t, p, h, 1, free);
    }

    /** Orders the next level of a building. */
    public static Answer upgrade(ServerLevel level, Town t, ServerPlayer p, BlockPos at) {
        House h = t.at(at);
        if (h == null) return Answer.BLOCKED;
        if (t.site(at) != null) return Answer.BUSY;
        if (!h.leveled || h.level >= highest(level, t, h)) return Answer.HIGHEST;
        if (h.level >= allowed(level, t)) return Answer.TIER;
        return start(level, t, p, h, h.level + 1, false);
    }

    private static Answer start(ServerLevel level, Town t, ServerPlayer p, House h, int to, boolean free) {
        Site s;
        boolean creative = p != null && p.isCreative();
        Offer o = offer(level, t, p, h, to);
        if (free || creative) s = new Site(h, to, free ? Math.min(25, o.seconds()) : Math.min(8, o.seconds()));
        else {
            if (!o.enough()) return Answer.POOR;
            s = new Site(h, to, o.seconds());
            s.paid = o.cost();
            s.bought = o.coins() - o.cost().coins();
            pay(level, t, p, o);
        }
        t.sites.add(s);
        TownState.get(level).setDirty();
        return Answer.ORDERED;
    }

    /** Gives a building site up: what was not used comes back; a new building disappears, a house keeps the level it had. */
    public static boolean cancel(ServerLevel level, Town t, BlockPos at, ServerPlayer p) {
        Site s = t.site(at);
        if (s == null) return false;
        t.sites.remove(s);
        double back = TownRules.refund(s.done / Math.max(1, s.needs));
        for (Stuff k : Stuff.values()) give(level, t, k, (int) (s.paid.of(k) * back));
        int coins = (int) (s.paid.coins() * back);
        if (coins > 0) IndustryState.get(level).of(t.id).goods.merge(COIN, (double) coins, Double::sum);
        if (s.cursor > 0) {
            if (s.upgrade()) BlueprintLocator.load(s.house.blueprint(s.house.level) + ".blueprint").ifPresent(b -> io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.submit(level,
                    io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.blueprint(Construction.place(level, b, s.house))));
            else io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.submit(level, io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.clearBox(s.house.low.above(), new BlockPos(s.house.high.getX(), s.house.low.getY() + 40, s.house.high.getZ())));
        }
        TownState.get(level).setDirty();
        IndustryState.get(level).setDirty();
        return true;
    }

    /** Takes a building down for good. */
    public static boolean demolish(ServerLevel level, Town t, BlockPos at) {
        House h = t.at(at);
        if (h == null || h.role().equals("townhall")) return false;
        if (t.site(at) != null) cancel(level, t, at, null);
        t.houses.remove(h);
        TownRules.Cost c = BuildCost.of(h.blueprint(h.level), null).times(0.5 * RRConfig.BUILD_COST.get(), null);
        for (Stuff k : Stuff.values()) give(level, t, k, c.of(k));
        HouseState.get(level).remove(t.id, at);
        MonumentState.get(level).removeBuilt(t.id, new MonumentState.Site(h.leveled ? h.path + h.level : h.path, at));
        io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.submit(level, io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue.clearBox(h.low.above(), new BlockPos(h.high.getX(), h.low.getY() + 45, h.high.getZ())));
        TownState.get(level).setDirty();
        return true;
    }

    // ------------------------------------------------------------------ storehouse and purse

    /** Pieces of a building material in the storehouse. */
    public static int stock(ServerLevel level, Town t, Stuff s) {
        double n = 0;
        for (var e : IndustryState.get(level).of(t.id).goods.entrySet()) {
            Materials.Worth w = Materials.INSTANCE.of(e.getKey());
            if (w != null && w.stuff() == s) n += Math.floor(e.getValue()) * w.value();
        }
        return (int) n;
    }

    /** Takes building material out, from what there is most of; returns how many pieces. */
    static int take(ServerLevel level, Town t, Stuff s, int pieces) {
        var goods = IndustryState.get(level).of(t.id).goods;
        double left = pieces;
        List<Map.Entry<String, Double>> of = new ArrayList<>();
        for (var e : goods.entrySet()) if (Materials.INSTANCE.of(e.getKey()) instanceof Materials.Worth w && w.stuff() == s) of.add(e);
        of.sort(Comparator.comparingDouble(e -> -e.getValue() * Materials.INSTANCE.of(e.getKey()).value()));
        for (var e : of) {
            if (left <= 0) break;
            double worth = Materials.INSTANCE.of(e.getKey()).value(), n = Math.min(Math.floor(e.getValue()), Math.ceil(left / worth));
            e.setValue(e.getValue() - n);
            left -= n * worth;
        }
        IndustryState.get(level).setDirty();
        return (int) Math.min(pieces, pieces - left);
    }

    private static final Map<Stuff, String> BACK = Map.of(Stuff.WOOD, "minecraft:spruce_planks", Stuff.STONE, "minecraft:stone_bricks", Stuff.BRICK, "minecraft:bricks", Stuff.MARBLE, "rebuildrome:marble");

    /** Puts building material in, as planks, hewn stone, bricks or marble. */
    public static void give(ServerLevel level, Town t, Stuff s, int pieces) {
        if (pieces <= 0) return;
        IndustryState.get(level).of(t.id).goods.merge(BACK.get(s), (double) pieces, Double::sum);
        IndustryState.get(level).setDirty();
    }

    /** Puts coins into the town's chest. */
    public static void coin(ServerLevel level, Town t, int coins) {
        IndustryState.get(level).of(t.id).goods.merge(COIN, (double) coins, Double::sum);
        IndustryState.get(level).setDirty();
    }

    /** Coins of the town and in the player's pocket. */
    public static int purse(ServerLevel level, Town t, ServerPlayer p) {
        return coins(level, t) + (p == null ? 0 : p.getInventory().countItem(RRRegistries.DENARIUS.get()));
    }

    public static int coins(ServerLevel level, Town t) { return (int) Math.floor(IndustryState.get(level).of(t.id).goods.getOrDefault(COIN, 0.0)); }

    private static void pay(ServerLevel level, Town t, ServerPlayer p, Offer o) {
        for (Stuff s : Stuff.values()) take(level, t, s, Math.min(o.cost().of(s), stock(level, t, s)));
        int own = Math.min(coins(level, t), o.coins());
        IndustryState.get(level).of(t.id).goods.merge(COIN, (double) -own, Double::sum);
        if (p != null && o.coins() > own) io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService.takeFromPlayer(p, RRRegistries.DENARIUS.get(), o.coins() - own);
        IndustryState.get(level).setDirty();
    }

    /** Coins for what of this price is not in the storehouse. */
    public static int missing(ServerLevel level, Town t, TownRules.Cost cost) {
        int coins = cost.coins();
        for (Stuff s : Stuff.values()) coins += TownRules.buy(s, cost.of(s) - stock(level, t, s));
        return coins;
    }

    /** Pays for something that is no building; false = too little. */
    public static boolean buy(ServerLevel level, Town t, ServerPlayer p, TownRules.Cost cost) {
        Offer o = new Offer(cost, missing(level, t, cost), 0, true);
        if (o.coins() > purse(level, t, p)) return false;
        pay(level, t, p, o);
        return true;
    }

    /** The coins of the town go into the player's pocket, a purse at a time. */
    public static void payOut(ServerPlayer p, Town t) {
        int n = Math.min(coins(p.serverLevel(), t), 256);
        while (n > 0) {
            var s = new net.minecraft.world.item.ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, n));
            int all = s.getCount();
            p.getInventory().add(s);
            int in = all - s.getCount();
            IndustryState.get(p.serverLevel()).of(t.id).goods.merge(COIN, (double) -in, Double::sum);
            n -= all;
            if (in < all) break;
        }
        IndustryState.get(p.serverLevel()).setDirty();
    }

    /** All building material and coins the player carries go into the storehouse; returns the number of stacks. */
    public static int unload(ServerPlayer p, Town t, boolean purse) {
        ServerLevel level = p.serverLevel();
        int n = 0;
        var inv = p.getInventory();
        for (int k = 0; k < inv.items.size(); k++) {
            var s = inv.items.get(k);
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
            if (s.isEmpty() || !s.getComponentsPatch().isEmpty() || (id.equals(COIN) ? !purse : purse || Materials.INSTANCE.of(id) == null)) continue;
            if (id.equals(COIN)) IndustryState.get(level).of(t.id).goods.merge(id, (double) s.getCount(), Double::sum);
            else {
                int in = IndustryService.store(level, t.id, id, s.getCount());
                if (in == 0) continue;
                s.shrink(in);
                n++;
                continue;
            }
            inv.items.set(k, net.minecraft.world.item.ItemStack.EMPTY);
            n++;
        }
        IndustryState.get(level).setDirty();
        return n;
    }

    // ------------------------------------------------------------------ helpers

    public static List<ServerPlayer> members(ServerLevel level, Town t) {
        return level.getServer().getPlayerList().getPlayers().stream().filter(p -> member(t, p)).toList();
    }

    public static boolean member(Town t, net.minecraft.world.entity.player.Player p) { return p.getUUID().equals(t.owner) || t.friends.contains(p.getUUID()); }

    /** The town the player is in, or his own one. */
    public static Town townOf(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        var all = TownState.get(level).towns();
        return all.stream().filter(t -> member(t, p) && t.contains(p.blockPosition())).findFirst()
                .orElseGet(() -> all.stream().filter(t -> member(t, p)).min(Comparator.comparingDouble(t -> t.center.distSqr(p.blockPosition()))).orElse(null));
    }

    /** Translation key of a building's name. */
    public static String name(String path) { return "rebuildrome.building." + path.replace('/', '.'); }
}
