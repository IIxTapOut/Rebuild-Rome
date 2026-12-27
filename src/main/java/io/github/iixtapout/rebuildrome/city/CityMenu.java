package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.empire.CityTierRegistry;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.town.Stuff;
import io.github.iixtapout.rebuildrome.town.TownBuilding;
import io.github.iixtapout.rebuildrome.town.TownRules;
import io.github.iixtapout.rebuildrome.town.TownService;
import io.github.iixtapout.rebuildrome.town.TownState;
import io.github.iixtapout.rebuildrome.town.TownText;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** What the player sees and does at the groma: have the land surveyed, look at the plan, change it, accept it, build. */
public final class CityMenu {
    /** Radius of a small, middle and large city. */
    public static final int[] SIZES = {90, 120, 150};
    /** Pieces of stone for a block of curtain, a tower and a gatehouse. */
    private static final int STONE_WALL = 3, STONE_TOWER = 60, STONE_GATE = 150;
    /** What every player looks at: a lot ({@code "12"}), a house beside the plan ({@code "@<anchor>"}), the page for building freely ({@code "free"}) or nothing. */
    private static final Map<java.util.UUID, String> LOOKS = new java.util.HashMap<>();

    private CityMenu() {}

    /** The city a groma belongs to: its own, or the accepted one of the colony it stands in. */
    static CityState.City city(ServerLevel level, BlockPos groma) {
        CityState st = CityState.get(level);
        CityState.City c = st.at(groma);
        if (c != null) return c;
        return Integrations.colonies().colonyAt(level, groma).map(i -> st.of(i.id())).orElseGet(() ->
                st.cities().stream().filter(o -> o.opened >= 0 && o.contains(groma)).findFirst().orElse(null));
    }

    public static void open(ServerPlayer p, BlockPos groma) {
        CityState.City c = city(p.serverLevel(), groma);
        if (c != null) sendSheet(p, groma, c);
        send(p, groma, c, true);
    }

    /** From anywhere in the land of one's own town; false = he has none, or is too far away. */
    public static boolean openTown(ServerPlayer p) {
        LOOKS.remove(p.getUUID());
        TownState.Town t = TownService.townOf(p);
        CityState.City c = t == null ? null : CityState.get(p.serverLevel()).of(t.id);
        if (c == null) { p.displayClientMessage(Component.translatable("rebuildrome.town.none").withStyle(ChatFormatting.GRAY), true); return false; }
        open(p, c.groma);
        return true;
    }

    /** The barrels and chests of the storehouse are the town's store itself. */
    public static void onStorehouse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSecondaryUseActive() || !(p.serverLevel().getBlockEntity(e.getPos()) instanceof net.minecraft.world.Container)) return;
        for (TownState.Town t : TownState.get(p.serverLevel()).towns()) {
            if (!TownService.member(t, p) || !t.contains(e.getPos())) continue;
            for (TownState.House h : t.houses) if (h.path.equals(io.github.iixtapout.rebuildrome.industry.IndustryService.STOREHOUSE) && e.getPos().getX() >= h.low.getX() && e.getPos().getX() <= h.high.getX() && e.getPos().getZ() >= h.low.getZ() && e.getPos().getZ() <= h.high.getZ()) {
                CityState.City c = CityState.get(p.serverLevel()).of(t.id);
                if (c == null) return;
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                LOOKS.put(p.getUUID(), "store");
                open(p, c.groma);
                return;
            }
        }
    }

    /** A proposal goes with its groma, an accepted city stays. */
    static void gromaGone(ServerLevel level, BlockPos groma) {
        CityState st = CityState.get(level);
        CityState.City c = st.at(groma);
        if (c != null && c.opened < 0) st.remove(c);
    }

    // ------------------------------------------------------------------ orders of the player

    /**
     * {@code propose <size 0–2> <variant>}, {@code accept}, {@code look <n>} (−1 = none), {@code lot <n> close|open|build|swap|up|cancel|down},
     * {@code auto}, {@code wall}, {@code unload}, {@code coins in|out}, {@code name <text>}, {@code refresh}
     */
    static void run(ServerPlayer p, BlockPos groma, String command) {
        ServerLevel level = p.serverLevel();
        if (command.equals("town")) { openTown(p); return; }
        String[] a = command.split(" ");
        CityState.City c = city(level, groma);
        TownState.Town t = c == null ? null : CityOrders.town(level, c);
        if (t == null ? !level.isLoaded(groma) || p.distanceToSqr(groma.getCenter()) > 300 * 300 : !TownService.member(t, p)) {
            if (t != null) p.sendSystemMessage(Component.translatable("rebuildrome.city.not_yours").withStyle(ChatFormatting.RED));
            return;
        }
        try {
            switch (a[0]) {
                case "propose" -> {
                    if (c != null && c.opened >= 0) return;
                    if (io.github.iixtapout.rebuildrome.rome.RomeService.tooNear(level, groma)) { io.github.iixtapout.rebuildrome.rome.RomeService.refuse(p); return; }
                    int size = SIZES[Math.clamp(Integer.parseInt(a[1]), 0, 2)];
                    CityService.propose(level, groma, size, Math.max(0, Integer.parseInt(a[2])), -1, (d, made) -> {
                        ServerPlayer q = level.getServer().getPlayerList().getPlayer(p.getUUID());
                        if (q == null) return;
                        if (made == null) q.sendSystemMessage(Component.translatable("rebuildrome.city.no_room").withStyle(ChatFormatting.RED));
                        else sendSheet(q, groma, made);
                        send(q, groma, made, false);
                    });
                    c = null;
                }
                case "site" -> { if (c == null || c.opened < 0) CitySites.search(p, groma); }
                case "accept" -> { if (c != null && c.opened < 0) accept(p, c); }
                case "look" -> LOOKS.put(p.getUUID(), a[1]);
                case "at" -> { if (t != null) house(p, t, BlockPos.of(Long.parseLong(a[1])), a[2]); }
                case "free" -> {
                    if (t == null) return;
                    String why = FreeBuild.place(p, c, t, a[1], new BlockPos(Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4])), Integer.parseInt(a[5]));
                    if (why != null) p.displayClientMessage(Component.translatable(why).withStyle(ChatFormatting.RED), true);
                    else answer(p, TownService.Answer.ORDERED);
                }
                case "wall" -> { if (t != null && c.opened >= 0 && !c.working && !c.wall) wall(p, c, t); }
                case "auto" -> { if (t != null) { c.auto = !c.auto; CityState.get(level).setDirty(); } }
                case "lot" -> { if (t != null) lot(p, c, t, Integer.parseInt(a[1]), a[2]); else if (c != null) lot(p, c, null, Integer.parseInt(a[1]), a[2]); }
                case "unload" -> {
                    int n = t == null ? 0 : TownService.unload(p, t, false);
                    p.displayClientMessage(Component.translatable(n > 0 ? "rebuildrome.town.unloaded" : "rebuildrome.town.nothing_to_unload", n).withStyle(n > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
                }
                case "take" -> { if (t != null) io.github.iixtapout.rebuildrome.industry.IndustryService.take(p, t.id, a[1], Math.clamp(Integer.parseInt(a[2]), 1, 640)); }
                case "coins" -> { if (t != null) { if (a[1].equals("in")) TownService.unload(p, t, true); else TownService.payOut(p, t); } }
                case "name" -> {
                    String n = command.length() > 5 ? net.minecraft.util.StringUtil.filterText(command.substring(5).trim()) : "";
                    if (t != null && !n.isEmpty()) { t.name = n.substring(0, Math.min(28, n.length())); TownState.get(level).setDirty(); }
                }
                default -> { }
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            return;
        }
        send(p, groma, c, false);
    }

    /** Rings open with the city's tier; the first two at once, so that the start is no trickle. */
    static int allowed(ServerLevel level, CityState.City c) { return CityOrders.tier(level, c); }

    /** The proposal becomes the city: founds the town, claims the ground and lays out the first ring; the first houses follow by themselves. */
    public static void accept(ServerPlayer p, CityState.City c) {
        ServerLevel level = p.serverLevel();
        TownState st = TownState.get(level);
        BlockPos mid = new BlockPos(c.x0 + c.plan.cx, c.groma.getY(), c.z0 + c.plan.cz);
        if (st.towns().stream().anyMatch(t -> t.contains(mid))) { p.sendSystemMessage(Component.translatable("rebuildrome.city.has_plan").withStyle(ChatFormatting.RED)); return; }
        if (hall(c) < 0) { p.sendSystemMessage(Component.translatable("rebuildrome.city.no_hall").withStyle(ChatFormatting.RED)); return; }
        TownState.Town t = st.add(Component.translatable("rebuildrome.city.name", p.getGameProfile().getName()).getString(), p.getUUID(), mid, reach(c.plan) + 16);
        c.colony = t.id;
        CitySites.forget(p);
        c.started = false;
        for (Stuff s : Stuff.values()) TownService.give(level, t, s, STARTER[s.ordinal()]);
        TownService.coin(level, t, STARTER_COINS);
        CityService.carryOut(level, c, 0, false);
        io.github.iixtapout.rebuildrome.road.RoadService.throughGates(level, c);
        io.github.iixtapout.rebuildrome.road.RoadService.goRound(level, io.github.iixtapout.rebuildrome.road.RoadState.colonyNode(c.colony), (x, z) -> CityWalls.within(c, x, z, 14));
        p.sendSystemMessage(Component.translatable("rebuildrome.city.accepted").withStyle(ChatFormatting.GOLD));
    }

    /** What the consul sends along: wood, stone, brick, marble. */
    private static final int[] STARTER = {1200, 1500, 800, 0};
    private static final int STARTER_COINS = 300;

    /** Distance from the crossing to the outermost thing the plan needs land for. */
    private static int reach(io.github.iixtapout.rebuildrome.city.plan.CityPlan p) {
        int far = 0;
        for (Lot l : p.lots) {
            var r = l.rect();
            far = Math.max(far, Math.max(Math.max(p.cx - r.minX(), r.maxX() - p.cx), Math.max(p.cz - r.minZ(), r.maxZ() - p.cz)));
        }
        for (var t : p.wall.towers()) far = Math.max(far, Math.max(Math.abs(t.x() - p.cx), Math.abs(t.z() - p.cz)) + 8);
        return far;
    }

    /** The lot of the town hall, −1 if the ground left no room for one: then nothing can be founded here. */
    public static int hall(CityState.City c) {
        for (int i = 0; i < c.plan.lots.size(); i++) {
            var b = CityOrders.building(c, i);
            if (b != null && TownBuilding.Registry.INSTANCE.of(b.entry().path()).role().equals("townhall")) return i;
        }
        return -1;
    }

    /** What the wall costs. */
    static TownRules.Cost wallCost(CityState.City c) {
        WallPlan w = c.plan.wall;
        int stone = w.curtains().stream().mapToInt(WallPlan.Curtain::length).sum() * STONE_WALL + w.towers().size() * STONE_TOWER + w.gates().size() * STONE_GATE;
        return new TownRules.Cost(0, stone, 0, 0, 0, stone).times(io.github.iixtapout.rebuildrome.core.RRConfig.BUILD_COST.get(), null);
    }

    private static void wall(ServerPlayer p, CityState.City c, TownState.Town t) {
        ServerLevel level = p.serverLevel();
        if (!p.isCreative() && !TownService.buy(level, t, p, wallCost(c))) { p.sendSystemMessage(Component.translatable("rebuildrome.town.answer.poor").withStyle(ChatFormatting.RED)); return; }
        CityService.carryOut(level, c, c.opened, true);
        p.sendSystemMessage(Component.translatable("rebuildrome.city.wall_begun").withStyle(ChatFormatting.GOLD));
    }

    private static void lot(ServerPlayer p, CityState.City c, TownState.Town t, int i, String what) {
        if (i < 0 || i >= c.plan.lots.size()) return;
        ServerLevel level = p.serverLevel();
        CityState.Lot now = c.lot(i);
        CityCatalog.Building b = CityOrders.building(c, i);
        BlockPos at = b == null ? null : CityService.anchor(c, i, b);
        switch (what) {
            case "close" -> { if (now == CityState.Lot.OPEN) c.lots.put(i, CityState.Lot.CLOSED); }
            case "open" -> { if (now == CityState.Lot.CLOSED) c.lots.put(i, CityState.Lot.OPEN); }
            case "swap" -> { if (now == CityState.Lot.OPEN || now == CityState.Lot.CLOSED) swap(level, c, i); }
            case "build" -> {
                if (t == null || now != CityState.Lot.OPEN) return;
                if (c.plan.lots.get(i).opens() > c.opened) { p.sendSystemMessage(Component.translatable("rebuildrome.city.later").withStyle(ChatFormatting.GRAY)); return; }
                answer(p, CityOrders.order(level, c, i, p));
            }
            case "up" -> { if (t != null && at != null) answer(p, TownService.upgrade(level, t, p, at)); }
            case "cancel" -> { if (t != null && at != null) TownService.cancel(level, t, at, p); }
            case "down" -> { if (t != null && at != null && TownService.demolish(level, t, at)) c.lots.put(i, CityState.Lot.CLOSED); }
            default -> { }
        }
        CityOrders.update(level, c);
        CityState.get(level).setDirty();
    }

    /** The same for a house that stands on no lot. */
    private static void house(ServerPlayer p, TownState.Town t, BlockPos at, String what) {
        ServerLevel level = p.serverLevel();
        switch (what) {
            case "up" -> answer(p, TownService.upgrade(level, t, p, at));
            case "cancel" -> TownService.cancel(level, t, at, p);
            case "down" -> TownService.demolish(level, t, at);
            default -> { }
        }
    }

    private static void answer(ServerPlayer p, TownService.Answer a) {
        if (a != TownService.Answer.ORDERED) p.displayClientMessage(Component.translatable("rebuildrome.town.answer." + a.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.RED), true);
        else p.serverLevel().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.VILLAGER_WORK_MASON, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1f);
    }

    /** Next building that fits this lot: same way to the street, no larger. */
    private static void swap(ServerLevel level, CityState.City c, int i) {
        Lot l = c.plan.lots.get(i);
        if (i == 0) return;                                              // the forum stays
        var all = CityCatalog.INSTANCE.buildings().join().values().stream().filter(b -> b.people().equals(c.people)).toList();
        int front = l.side() % 2 == 0 ? l.site().sizeX() : l.site().sizeZ(), depth = l.side() % 2 == 0 ? l.site().sizeZ() : l.site().sizeX(), at = 0;
        for (int k = 0; k < all.size(); k++) if (all.get(k).entry().id().equals(l.wish().id())) at = k;
        for (int n = 1; n < all.size(); n++) {
            CityCatalog.Building b = all.get((at + n) % all.size());
            var w = CityCatalog.wish(b, l.wish().tier());
            if (w.site() == io.github.iixtapout.rebuildrome.city.plan.CityWish.Site.FORUM || w.site().outside() != l.wish().site().outside()) continue;
            if (w.front() > front || w.depth() > depth || w.front() * w.depth() < front * depth * 0.45) continue;
            List<Lot> lots = new ArrayList<>(c.plan.lots);
            lots.set(i, l.with(w));
            c.plan.lots = List.copyOf(lots);
            CityState.get(level).changed(c);
            return;
        }
    }

    // ------------------------------------------------------------------ what the client gets

    static void sendSheet(ServerPlayer p, BlockPos groma, CityState.City c) {
        try {
            PacketDistributor.sendToPlayer(p, new CityNetwork.Sheet(groma, c.x0, c.z0, CityState.pack(c.plan), c.ground));
        } catch (IOException e) {
            RebuildRome.LOGGER.error("City plan could not be sent", e);
        }
    }

    static void send(ServerPlayer p, BlockPos groma, CityState.City c, boolean open) {
        ServerLevel level = p.serverLevel();
        CompoundTag t = new CompoundTag();
        t.putLong("groma", groma.asLong());
        t.putBoolean("open", open);
        CityService.Draft d = CityService.draft(groma);
        t.putString("state", d != null ? "survey" : c == null ? "none" : c.opened < 0 ? "proposal" : "accepted");
        if (c == null || c.opened < 0) {
            SiteRules.Land land = CitySites.here(level, groma);
            t.putInt("land", land.grade());
            t.putInt("span", land.span());
            t.putBoolean("searching", CitySites.searching(p.getUUID()));
        }
        if (d != null) t.putDouble("progress", d.progress());
        if (c != null) {
            t.putInt("radius", c.radius);
            t.putInt("variant", c.variant);
            t.putInt("opened", c.opened);
            t.putBoolean("wall", c.wall);
            t.putBoolean("auto", c.auto);
            CityWorks w = CityService.works(c);
            t.putDouble("works", w != null ? w.progress() : c.working ? 0 : -1);
            int[] state = new int[c.plan.lots.size()];
            ListTag names = new ListTag(), icons = new ListTag();
            for (int i = 0; i < state.length; i++) {
                state[i] = c.lot(i).ordinal();
                names.add(net.minecraft.nbt.StringTag.valueOf(CityOrders.name(c.plan.lots.get(i).wish())));
                icons.add(net.minecraft.nbt.StringTag.valueOf(CityOrders.icon(c.plan.lots.get(i).wish())));
            }
            t.putIntArray("lots", state);
            t.put("names", names);
            t.put("icons", icons);
            TownState.Town town = CityOrders.town(level, c);
            if (town != null && CityCatalog.INSTANCE.buildings().isDone()) town(t, p, level, c, town);
        }
        PacketDistributor.sendToPlayer(p, new CityNetwork.Menu(t));
    }

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.registryAccess()); }

    private static ListTag lines(ServerPlayer p, List<Component> l) {
        ListTag out = new ListTag();
        l.forEach(c -> out.add(net.minecraft.nbt.StringTag.valueOf(json(p, c))));
        return out;
    }

    /** The town itself: people, purse, store, what every lot is up to, and the one that is looked at in detail. */
    private static void town(CompoundTag t, ServerPlayer p, ServerLevel level, CityState.City c, TownState.Town town) {
        int tier = CityOrders.tier(level, c), n = c.plan.lots.size();
        t.putString("town", town.name);
        t.putInt("tier", tier);
        t.putInt("people", (int) town.people);
        t.putInt("homes", TownService.homes(town));
        t.putInt("room", TownRules.room(TownService.homes(town), TownService.mood(level, town)));
        t.putInt("mood", TownService.mood(level, town));
        t.putInt("tax", TownService.tax(level, town));
        t.putInt("coins", TownService.coins(level, town));
        t.putInt("purse", TownService.purse(level, town, p));
        t.putInt("crews", TownService.crews(town));
        t.putInt("busy", Math.min(TownService.crews(town), town.sites.size()));
        int[] stock = new int[Stuff.values().length];
        for (Stuff s : Stuff.values()) stock[s.ordinal()] = TownService.stock(level, town, s);
        t.putIntArray("stock", stock);
        int[] levels = new int[n], done = new int[n];
        for (int i = 0; i < n; i++) {
            CityCatalog.Building b = CityOrders.building(c, i);
            if (b == null || b.entry().laid()) continue;
            BlockPos at = CityService.anchor(c, i, b);
            var h = town.at(at);
            var s = town.site(at);
            levels[i] = h == null ? 0 : h.leveled ? h.level : -1;
            done[i] = s == null ? -1 : (int) (100 * s.done / Math.max(1, s.needs));
        }
        t.putIntArray("levels", levels);
        t.putIntArray("done", done);
        // what comes next, and what the next tier asks for
        t.putIntArray("next", CityOrders.queue(c).stream().limit(4).mapToInt(Integer::intValue).toArray());
        ListTag goals = new ListTag();
        var stats = Integrations.colonies().colonies(level).stream().filter(x -> x.id() == town.id).findFirst().map(x -> CityTierService.stats(level, x)).orElse(null);
        CityTierRegistry.INSTANCE.all().stream().filter(x -> x.order() == tier + 1).findFirst().ifPresent(x -> {
            t.putString("goal", x.translationKey());
            if (stats == null) return;
            goal(goals, p, "people", stats.citizens(), x.minCitizens());
            goal(goals, p, "townhall", stats.townHallLevel(), x.minTownHall());
            goal(goals, p, "buildings", stats.buildingCount(), x.minBuildings());
            x.requiredBuildings().forEach((id, v) -> goal(goals, p, id, stats.level(id), v));
            goal(goals, p, "prestige", stats.prestige(), x.minPrestige());
        });
        t.put("goals", goals);
        TownRules.Cost wall = wallCost(c);
        t.putInt("wallStone", wall.stone());
        t.putInt("wallCoins", TownService.missing(level, town, wall));
        // houses beside the plan
        java.util.Set<BlockPos> lots = new java.util.HashSet<>();
        for (int i = 0; i < n; i++) if (CityOrders.building(c, i) instanceof CityCatalog.Building b) lots.add(CityService.anchor(c, i, b));
        ListTag extra = new ListTag();
        for (TownState.House h : town.houses) if (!lots.contains(h.anchor)) extra.add(extra(h, town.site(h.anchor)));
        for (TownState.Site s : town.sites) if (!s.upgrade() && !lots.contains(s.house.anchor)) extra.add(extra(s.house, s));
        t.put("extra", extra);
        String look = LOOKS.getOrDefault(p.getUUID(), "-1");
        t.putString("look", look.equals("-1") ? "" : look);
        if (look.equals("store")) t.put("store", store(level, town, tier));
        else if (look.equals("free")) t.put("free", FreeBuild.write(level, town, p));
        else if (look.startsWith("@")) {
            BlockPos at = BlockPos.of(Long.parseLong(look.substring(1)));
            TownState.Site s = town.site(at);
            TownState.House h = town.at(at) != null ? town.at(at) : s != null ? s.house : null;
            if (h != null) t.put("detail", detail(p, level, town, h, look, tier));
        } else if (look.matches("-?[0-9]+") && Integer.parseInt(look) >= 0 && Integer.parseInt(look) < n) t.put("detail", detail(p, level, c, town, Integer.parseInt(look), tier));
    }

    /** Every kind of goods in the storehouse or on its way there. */
    private static CompoundTag store(ServerLevel level, TownState.Town town, int tier) {
        java.util.TreeMap<String, Double> day = new java.util.TreeMap<>();
        for (var i : io.github.iixtapout.rebuildrome.industry.Industry.Registry.INSTANCE.all()) {
            int n = io.github.iixtapout.rebuildrome.industry.IndustryService.count(level, town.id, i.blueprint());
            if (n > 0) i.products().forEach((id, base) -> day.merge(id, io.github.iixtapout.rebuildrome.industry.IndustryRules.perDay(base, n, tier, io.github.iixtapout.rebuildrome.core.RRConfig.INDUSTRY_FACTOR.get()), Double::sum));
        }
        for (TownState.House h : town.houses) h.kind().goods().forEach((id, by) -> day.merge(id, (double) TownBuilding.at(by, h.level), Double::sum));
        var goods = io.github.iixtapout.rebuildrome.industry.IndustryState.get(level).of(town.id).goods;
        java.util.Set<String> all = new java.util.HashSet<>(day.keySet());
        goods.forEach((id, n) -> { if (n >= 1) all.add(id); });
        all.remove(TownService.COIN);
        ListTag l = new ListTag();
        all.stream().filter(id -> net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(id)))
                .sorted(java.util.Comparator.comparingDouble((String id) -> -goods.getOrDefault(id, 0.0)).thenComparing(id -> id)).forEach(id -> {
            CompoundTag g = new CompoundTag();
            g.putString("id", id);
            g.putInt("stock", (int) Math.floor(goods.getOrDefault(id, 0.0)));
            g.putInt("day", (int) Math.round(day.getOrDefault(id, 0.0)));
            l.add(g);
        });
        CompoundTag t = new CompoundTag();
        t.put("goods", l);
        t.putInt("capacity", io.github.iixtapout.rebuildrome.industry.IndustryService.capacity(level, town.id));
        t.putBoolean("house", io.github.iixtapout.rebuildrome.industry.IndustryService.count(level, town.id, io.github.iixtapout.rebuildrome.industry.IndustryService.STOREHOUSE) > 0);
        return t;
    }

    private static CompoundTag extra(TownState.House h, TownState.Site s) {
        CompoundTag c = new CompoundTag();
        c.putString("id", "@" + h.anchor.asLong());
        c.putIntArray("rect", new int[]{h.low.getX(), h.low.getZ(), h.high.getX(), h.high.getZ()});
        c.putString("name", CityOrders.name(h.path));
        c.putString("icon", TownBuilding.Registry.INSTANCE.of(h.path).icon());
        c.putInt("level", h.leveled ? h.level : -1);
        c.putInt("done", s == null ? -1 : (int) (100 * s.done / Math.max(1, s.needs)));
        return c;
    }

    private static void goal(ListTag l, ServerPlayer p, String what, int have, int need) {
        if (need <= 0) return;
        CompoundTag g = new CompoundTag();
        g.putString("text", json(p, Component.translatable("rebuildrome.town.goal." + what, Math.min(have, need), need)));
        g.putBoolean("done", have >= need);
        l.add(g);
    }

    private static CompoundTag detail(ServerPlayer p, ServerLevel level, CityState.City c, TownState.Town town, int i, int tier) {
        CityCatalog.Building b = CityOrders.building(c, i);
        if (b == null) return new CompoundTag();
        var stands = town.at(CityService.anchor(c, i, b));
        CompoundTag t = detail(p, level, town, stands != null ? stands : CityOrders.house(c, i, b), String.valueOf(i), tier);
        t.putInt("opens", c.plan.lots.get(i).opens());
        if (b.entry().laid()) { t.putBoolean("laid", true); t.remove("cost"); }
        return t;
    }

    private static CompoundTag detail(ServerPlayer p, ServerLevel level, TownState.Town town, TownState.House h, String id, int tier) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putString("name", CityOrders.name(h.path));
        t.putString("icon", TownBuilding.Registry.INSTANCE.of(h.path).icon());
        t.putString("role", h.role());
        var s = town.site(h.anchor);
        t.putBoolean("leveled", h.leveled);
        t.putInt("level", h.level);
        t.putString("about", "rebuildrome.building." + h.path.replace('/', '.') + ".about");
        t.put("does", lines(p, TownText.does(h.path, h.leveled, h.level, tier)));
        if (s != null) {
            t.putInt("to", s.level);
            t.putDouble("part", s.done / Math.max(1, s.needs));
            t.putInt("left", (int) Math.ceil(s.needs - s.done));
            t.putBoolean("waits", town.sites.indexOf(s) >= TownService.crews(town));
            return t;
        }
        int top = TownService.highest(level, town, h);
        t.putInt("top", top);
        if (h.level >= top) return t;
        int to = h.level + 1;
        t.put("will", lines(p, TownText.does(h.path, h.leveled, to, tier)));
        t.putBoolean("tierfirst", h.level > 0 && h.level >= TownService.allowed(level, town));
        TownService.Offer o = TownService.offer(level, town, p, h, to);
        t.putIntArray("cost", new int[]{o.cost().wood(), o.cost().stone(), o.cost().brick(), o.cost().marble()});
        t.putInt("fine", o.cost().coins());
        t.putInt("coins", o.coins());
        t.putInt("seconds", o.seconds());
        t.putBoolean("enough", o.enough() || p.isCreative());
        return t;
    }
}
