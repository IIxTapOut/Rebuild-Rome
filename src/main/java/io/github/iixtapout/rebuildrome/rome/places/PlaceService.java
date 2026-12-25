package io.github.iixtapout.rebuildrome.rome.places;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.domus.DomusRules;
import io.github.iixtapout.rebuildrome.domus.DomusService;
import io.github.iixtapout.rebuildrome.life.Place;
import io.github.iixtapout.rebuildrome.map.MapService;
import io.github.iixtapout.rebuildrome.military.raid.RaidService;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertService;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.God;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Offering;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Scroll;
import io.github.iixtapout.rebuildrome.rome.places.PlaceRules.Topic;
import io.github.iixtapout.rebuildrome.rome.places.PlaceState.Guest;
import io.github.iixtapout.rebuildrome.rome.trade.TradeService;
import io.github.iixtapout.rebuildrome.rome.trade.Ware;
import io.github.iixtapout.rebuildrome.scout.ScoutService;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Taverns, baths, temple and library of Rome (docs/systeme/orte.md): rumours that are true, dice and experts who look for work; talk with the people one
 * knows; sacrifices to the gods; scrolls to read. One has to be there; the rules are in {@link PlaceRules}.
 */
public final class PlaceService {
    private PlaceService() {}

    private static final long DAY = 24000;
    /** So near one must be to the walls of a house of this kind; its keeper may stand at any of its doors. */
    private static final int NEAR = 16;

    public static boolean on(ServerLevel level) { return RRConfig.ROME_PLACES.get() && CapitalService.rome(level) != null; }

    static Guest guest(ServerPlayer p) { return PlaceState.get(p.serverLevel()).of(p.getUUID()); }

    private static void dirty(ServerPlayer p) { PlaceState.get(p.serverLevel()).setDirty(); Boons.changed(p); }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.place." + key, args); }

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.server.registryAccess()); }

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    private static boolean take(ServerPlayer p, Item what, int count) {
        if (p.getAbilities().instabuild) return true;
        if (p.getInventory().countItem(what) < count) return false;
        p.getInventory().clearOrCountMatchingItems(s -> s.is(what), count, p.inventoryMenu.getCraftSlots());
        return true;
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) { p.level().playSound(null, p.blockPosition(), s, SoundSource.NEUTRAL, volume, pitch); }

    // ------------------------------------------------------------------ where they are

    /** A house of this kind: its main door, and how far it is to its walls. */
    private record House(BlockPos door, double far) {}

    /** Door of the nearest house of this kind, null if Rome has none (yet). */
    public static BlockPos door(ServerPlayer p, Haunt h) { House n = house(p, h); return n == null ? null : n.door; }

    private static House house(ServerPlayer p, Haunt h) {
        ServerLevel level = p.server.overworld();
        CapitalState.Capital rome = CapitalService.rome(level);
        CityState.City c = rome == null || rome.settlement == null ? null : CityState.get(level).of(rome.settlement);
        if (c == null) return null;
        House best = null;
        for (int i = 0; i < c.plan.lots.size(); i++) {
            var l = c.plan.lots.get(i);
            if (!l.wish().id().equals(h.building) || c.lot(i) != CityState.Lot.BUILT) continue;
            var q = l.rect();
            double dx = Math.max(0, Math.max(c.x0 + q.minX() - p.getX(), p.getX() - c.x0 - q.maxX())), dz = Math.max(0, Math.max(c.z0 + q.minZ() - p.getZ(), p.getZ() - c.z0 - q.maxZ())), far = Math.hypot(dx, dz);
            if (best == null || far < best.far) best = new House(new BlockPos(c.x0 + l.doorX(), l.level() + 1, c.z0 + l.doorZ()), far);
        }
        return best;
    }

    private static double flat(ServerPlayer p, BlockPos at) { return Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()); }

    /** One must be there; his own library and the shrine in his house serve as well. */
    public static boolean near(ServerPlayer p, Haunt h) {
        if (p.getAbilities().instabuild || anywhere) return true;
        if (p.level() != p.server.overworld() || !SenateService.inRome(p)) return false;
        if (h == Haunt.LIBRARY && inside(p, DomusRules.Piece.BIBLIOTHECA) || h == Haunt.TEMPLE && inside(p, DomusRules.Piece.SACRARIUM)) return true;
        House n = house(p, h);
        return n != null && n.far < NEAR;
    }

    private static boolean inside(ServerPlayer p, DomusRules.Piece room) { return DomusService.room(p, room) > 0 && DomusService.within(p.serverLevel(), p.blockPosition(), room); }

    /** The keepers for the crowd of Rome, and who looks for work in the tavern. */
    public static List<Place.Regular> regulars(ServerLevel level) {
        List<Place.Regular> out = new ArrayList<>();
        if (on(level)) {
            int t = (int) Math.floorMod(level.getDayTime(), DAY);
            for (Haunt h : Haunt.values()) if (h != Haunt.TAVERN || !FigureService.on(level))        // Syrus keeps the tavern himself
                out.add(new Place.Regular(h.keeper(), Component.translatable(h.key("keeper")).withStyle(ChatFormatting.AQUA), h.wardrobe, h.face, t > 13000 || t < 300 ? "" : h.building));
        }
        out.addAll(ExpertService.regulars(level, RomeDays.somebody(level), null));
        return out;
    }

    public static boolean addressed(ServerPlayer p, String regular) { return regular.startsWith("keeper:") && Haunt.of(regular) != null && open(p, Haunt.of(regular)); }

    public static Component greets(String regular) { return regular.startsWith("keeper:") && Haunt.of(regular) != null ? Component.translatable(Haunt.of(regular).key("greet")) : null; }

    // ------------------------------------------------------------------ pages

    /** What was said or done last, for the page that is shown next. */
    private static final Map<UUID, Component> SAID = new HashMap<>();

    private static boolean say(ServerPlayer p, Haunt h, Component c) { SAID.put(p.getUUID(), c); return open(p, h); }

    private static boolean no(ServerPlayer p, Component c) { p.displayClientMessage(c.copy().withStyle(ChatFormatting.RED), true); return false; }

    public static boolean open(ServerPlayer p, Haunt h) {
        if (!on(p.server.overworld())) return false;
        if (!near(p, h)) {
            BlockPos at = door(p, h);
            return no(p, at == null ? t("none") : t("away", Component.translatable(h.key("")), (int) flat(p, at), way(p, at)));
        }
        CompoundTag t = new CompoundTag();
        t.putString("place", h.id());
        t.putInt("denarii", coins(p));
        Component said = SAID.remove(p.getUUID());
        if (said != null) t.putString("said", json(p, said));
        switch (h) { case TAVERN -> tavern(p, t); case BATHS -> baths(p, t); case TEMPLE -> temple(p, t); case LIBRARY -> library(p, t); }
        return RomeNetwork.page(p, "place", t);
    }

    private static Component way(ServerPlayer p, BlockPos at) { return Component.translatable("rebuildrome.compass." + RaidService.compass(at.getX() - p.getBlockX(), at.getZ() - p.getBlockZ())); }

    /** All of them: how far, and what one can do there today. */
    public static boolean list(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return false;
        Guest g = guest(p);
        long day = DiplomacyService.day(level);
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (Haunt h : Haunt.values()) {
            BlockPos at = door(p, h);
            CompoundTag c = new CompoundTag();
            c.putString("id", h.id());
            if (at != null) { c.putInt("far", (int) flat(p, at)); c.putString("way", json(p, way(p, at))); }
            c.putBoolean("near", near(p, h));
            Component now = switch (h) {
                case TAVERN -> t("now.tavern", rumours(p).stream().filter(r -> !r.known).count(), ExpertService.on(level) ? 3 : 0);
                case BATHS -> FigureService.on(level) ? t("now.baths", join(PlaceRules.bathers(level.getSeed(), day).stream().map(f -> (Component) Component.translatable(f.key("short"))).toList())) : t("now.baths.plain");
                case TEMPLE -> god(p) != null ? t("now.temple.god", Component.translatable("rebuildrome.god." + g.god.id()), left(level, g.until)) : t(g.sacrifice == day ? "now.temple.done" : "now.temple");
                case LIBRARY -> !g.copies.isEmpty() ? t("now.library.copy", left(level, g.copies.values().stream().min(Long::compare).orElse(0L))) : t("now.library", g.read.size(), Scroll.values().length);
            };
            c.putString("now", json(p, now));
            l.add(c);
        }
        t.put("places", l);
        t.putBoolean("here", SenateService.inRome(p));
        t.putInt("denarii", coins(p));
        t.putString("boons", json(p, Boons.text(PlaceRules.boons(g.read, god(p)))));
        return RomeNetwork.page(p, "places", t);
    }

    private static Component join(List<Component> all) {
        MutableComponent out = Component.empty();
        for (int k = 0; k < all.size(); k++) { if (k > 0) out.append(", "); out.append(all.get(k)); }
        return out;
    }

    private static int left(ServerLevel level, long until) { return (int) Math.max(1, Math.ceilDiv(until - level.getDayTime(), DAY)); }

    static God god(ServerPlayer p) { Guest g = guest(p); return g.god != null && p.server.overworld().getDayTime() < g.until ? g.god : null; }

    /** {@code place}, {@code place <where>}, {@code place <where> <what> …}. */
    public static boolean act(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return false;
        if (a.length < 2) return list(p);
        Haunt h = Haunt.of(a[1]);
        if (h == null) return false;
        if (a.length == 2 || !near(p, h)) return open(p, h);
        if (a[2].equals("find")) return RomeDays.point(p, h == Haunt.TAVERN && FigureService.on(level) ? Figure.SYRUS.id() : h.keeper());
        return switch (h) {
            case TAVERN -> switch (a[2]) {
                case "rumour" -> hear(p, a[3]);
                case "round" -> round(p);
                case "dice" -> dice(p, Integer.parseInt(a[3]));
                case "throw" -> again(p, Integer.parseInt(a[3]));
                case "experts" -> ExpertService.open(p, "");
                default -> false;
            };
            case BATHS -> a[2].equals("bathe") ? bathe(p) : a[2].equals("talk") && talk(p, Figure.of(a[3]), Topic.of(a[4]));
            case TEMPLE -> sacrifice(p, God.of(a[2]), Offering.of(a[3]), level.random.nextDouble());
            case LIBRARY -> copy(p, Scroll.of(a[2]));
        };
    }

    // ------------------------------------------------------------------ the tavern

    /** Something one can hear for money; {@code known}: he has paid for it today. */
    private record Rumour(String id, int price, boolean known, Component label, java.util.function.Supplier<Component> tell) {}

    private static List<Rumour> rumours(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        long day = DiplomacyService.day(level);
        Guest g = guest(p);
        if (g.heard != day) { g.heard = day; g.rumours.clear(); }
        List<Rumour> out = new ArrayList<>();
        BanditState camps = BanditState.get(level);
        boolean had = g.rumours.contains("camp");
        var camp = camps.camps().stream().filter(c -> !c.discovered && !c.cleared && c.center.closerThan(p.blockPosition(), 3500)).min(Comparator.comparingDouble(c -> c.center.distSqr(p.blockPosition())));
        if (camp.isPresent() || had) out.add(new Rumour("camp", Pace.price(12), had, t("rumour.camp"), () -> {
            camp.get().discovered = true;
            camps.setDirty();
            MapService.send(p);
            BlockPos at = camp.get().center;
            return t("rumour.camp.said", (int) flat(p, at), way(p, at));
        }));
        String own = DiplomacyService.playerFaction(p).orElse("");
        List<SettlementState> towns = SettlementManager.get(level).all().stream().filter(s -> s.factionId() != null && !s.factionId().equals(own) && !SenateService.isRome(s) && s.center().closerThan(p.blockPosition(), 5000))
                .sorted(Comparator.comparingDouble(s -> s.center().distSqr(p.blockPosition()))).limit(8).toList();
        if (!towns.isEmpty()) {
            SettlementState s = towns.get((int) Math.floorMod(level.getSeed() + day * 5, (long) towns.size()));
            out.add(new Rumour("town", Pace.price(9), g.rumours.contains("town"), t("rumour.town", s.name()), () -> { ScoutService.arrived(level, s, p); return t("rumour.town.said", s.name()); }));
        }
        Ware w = TradeService.on(level) ? TradeService.rumoured(level, day) : null;
        if (w != null) out.add(new Rumour("ware", Pace.price(8), g.rumours.contains("ware"), t("rumour.ware"), () -> t("rumour.ware.said", TradeService.name(w), TradeService.until(day))));
        if (FigureService.on(level) && FigureService.rival(p) != null)
            out.add(new Rumour("rival", Pace.price(20), g.rumours.contains("rival"), t("rumour.rival", FigureService.name(FigureService.rival(p))), () -> { FigureService.weaken(p, 6); return t("rumour.rival.said." + p.getRandom().nextInt(3), FigureService.name(FigureService.rival(p))); }));
        return out;
    }

    private static void tavern(ServerPlayer p, CompoundTag t) {
        Guest g = guest(p);
        long day = DiplomacyService.day(p.server.overworld());
        ListTag l = new ListTag();
        for (Rumour r : rumours(p)) {
            CompoundTag c = new CompoundTag();
            c.putString("id", r.id);
            c.putInt("price", r.price);
            c.putBoolean("known", r.known);
            c.putString("label", json(p, r.label));
            l.add(c);
        }
        t.put("rumours", l);
        t.putInt("round", Pace.price(ROUND));
        t.putBoolean("treated", g.round == day);
        t.putBoolean("experts", ExpertService.on(p.server.overworld()));
        t.putInt("games", g.played == day ? Math.max(0, PlaceRules.GAMES - g.games) : PlaceRules.GAMES);
        Dice d = DICE.get(p.getUUID());
        if (d != null) {
            CompoundTag c = new CompoundTag();
            c.putIntArray("mine", d.mine);
            c.putIntArray("his", d.his);
            c.putInt("stake", d.stake);
            c.putInt("phase", d.phase);
            c.putInt("won", d.won);
            c.putInt("turn", d.turn);
            c.putString("who", json(p, t("dice.who." + d.who)));
            t.put("dice", c);
        }
    }

    private static final int ROUND = 8;

    private static boolean hear(ServerPlayer p, String id) {
        for (Rumour r : rumours(p)) if (r.id.equals(id) && !r.known) {
            if (!take(p, RRRegistries.DENARIUS.get(), r.price)) return no(p, t("poor"));
            Component said = r.tell.get();
            guest(p).rumours.add(id);
            dirty(p);
            sound(p, SoundEvents.VILLAGER_TRADE, 0.8f, 0.9f);
            p.sendSystemMessage(Component.translatable("rebuildrome.figure.syrus.short").append(": ").append(said).withStyle(ChatFormatting.YELLOW));
            return say(p, Haunt.TAVERN, said);
        }
        return false;
    }

    /** Wine for everybody: the people of the Subura will not forget it. */
    private static boolean round(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        Guest g = guest(p);
        long day = DiplomacyService.day(level);
        if (g.round == day) return false;
        if (!take(p, RRRegistries.DENARIUS.get(), Pace.price(ROUND))) return no(p, t("poor"));
        g.round = day;
        if (SenateService.on(level)) SenateService.member(p).favour(Party.POPULARES, 3);
        if (FigureService.on(level)) for (Figure f : new Figure[]{Figure.SYRUS, Figure.GALLUS, Figure.BROCCHUS}) FigureService.like(p, f, 2);
        dirty(p);
        sound(p, SoundEvents.VILLAGER_CELEBRATE, 1, 1);
        return say(p, Haunt.TAVERN, t("round.said." + p.getRandom().nextInt(3)));
    }

    // dice: three of them, each may be thrown once more, the higher hand takes the stakes

    private static final class Dice {
        final int[] mine = new int[3], his = new int[3];
        int stake, who, phase, won, turn;
    }

    /** Games under way or just over (phase 0 = he may throw again, 1 = over). */
    private static final Map<UUID, Dice> DICE = new HashMap<>();

    private static boolean dice(ServerPlayer p, int stake) {
        Guest g = guest(p);
        long day = DiplomacyService.day(p.server.overworld());
        Dice d = DICE.get(p.getUUID());
        if (d != null && d.phase == 0 || java.util.Arrays.stream(PlaceRules.STAKES).noneMatch(s -> s == stake)) return false;
        if (g.played != day) { g.played = day; g.games = 0; }
        if (g.games >= PlaceRules.GAMES) return no(p, t("dice.enough"));
        if (!take(p, RRRegistries.DENARIUS.get(), stake)) return no(p, t("poor"));
        g.games++;
        dirty(p);
        d = new Dice();
        d.stake = stake;
        d.who = p.getRandom().nextInt(4);
        Random r = new Random(p.getRandom().nextLong());
        for (int k = 0; k < 3; k++) { d.mine[k] = 1 + r.nextInt(6); d.his[k] = 1 + r.nextInt(6); }
        DICE.put(p.getUUID(), d);
        sound(p, SoundEvents.BONE_BLOCK_PLACE, 0.8f, 1.5f);
        return open(p, Haunt.TAVERN);
    }

    /** @param mask bit k: he throws his die k once more; then the other one throws, and it is decided */
    private static boolean again(ServerPlayer p, int mask) {
        Dice d = DICE.get(p.getUUID());
        if (d == null || d.phase != 0) return false;
        Random r = new Random(p.getRandom().nextLong());
        for (int k = 0; k < 3; k++) if ((mask >> k & 1) == 1) d.mine[k] = 1 + r.nextInt(6);
        int goal = PlaceRules.worth(d.mine);
        boolean[] more = PlaceRules.again(d.his, goal);
        for (int k = 0; k < 3; k++) if (more[k]) d.his[k] = 1 + r.nextInt(6);
        d.turn = mask & 7 | (more[0] ? 8 : 0) | (more[1] ? 16 : 0) | (more[2] ? 32 : 0);
        d.phase = 1;
        int his = PlaceRules.worth(d.his);
        d.won = Integer.compare(goal, his);
        int back = d.won > 0 ? 2 * d.stake : d.won == 0 ? d.stake : 0;
        if (back > 0) p.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(RRRegistries.DENARIUS.get(), back));
        sound(p, SoundEvents.BONE_BLOCK_PLACE, 0.8f, 1.3f);
        return open(p, Haunt.TAVERN);
    }

    // ------------------------------------------------------------------ the baths

    private static void baths(ServerPlayer p, CompoundTag t) {
        ServerLevel level = p.server.overworld();
        Guest g = guest(p);
        long day = DiplomacyService.day(level);
        t.putBoolean("bathed", g.bath == day);
        t.putInt("fee", PlaceRules.FEE);
        ListTag l = new ListTag();
        if (FigureService.on(level)) for (Figure f : PlaceRules.bathers(level.getSeed(), day)) {
            CompoundTag c = new CompoundTag();
            c.putString("id", f.id());
            c.putInt("regard", FigureService.regard(p, f));
            c.putBoolean("rival", f == FigureService.rival(p));
            c.putBoolean("talked", g.talked.getOrDefault(f.id(), -99L) == day);
            ListTag topics = new ListTag();
            for (Topic x : PlaceRules.topics(f, level.getSeed(), day)) {
                CompoundTag q = new CompoundTag();
                q.putString("id", x.id());
                q.putInt("taste", g.tastes.contains(f.id() + ":" + x.id()) ? PlaceRules.taste(f, x) : 2);
                topics.add(q);
            }
            c.put("topics", topics);
            l.add(c);
        }
        t.put("people", l);
    }

    private static boolean bathe(ServerPlayer p) {
        Guest g = guest(p);
        long day = DiplomacyService.day(p.server.overworld());
        if (g.bath == day) return false;
        if (!take(p, RRRegistries.DENARIUS.get(), PlaceRules.FEE)) return no(p, t("poor"));
        g.bath = day;
        dirty(p);
        for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) p.removeEffect(e.getEffect());
        p.heal(p.getMaxHealth());
        p.getFoodData().eat(4, 0.6f);
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 600, 1, false, false, true));
        p.clearFire();
        p.serverLevel().sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 0.6, 0.5, 0.1);
        sound(p, SoundEvents.PLAYER_SPLASH, 0.6f, 0.9f);
        return say(p, Haunt.BATHS, t("baths.said"));
    }

    private static boolean talk(ServerPlayer p, Figure f, Topic x) {
        ServerLevel level = p.server.overworld();
        long day = DiplomacyService.day(level);
        Guest g = guest(p);
        if (f == null || x == null || !FigureService.on(level) || g.bath != day || g.talked.getOrDefault(f.id(), -99L) == day
                || !PlaceRules.bathers(level.getSeed(), day).contains(f) || !PlaceRules.topics(f, level.getSeed(), day).contains(x)) return false;
        g.talked.put(f.id(), day);
        g.tastes.add(f.id() + ":" + x.id());
        int by = PlaceRules.pleased(f, x, true), k = PlaceRules.taste(f, x);
        FigureService.spoke(p, f, by, x.id());
        dirty(p);
        sound(p, k > 0 ? SoundEvents.VILLAGER_YES : k < 0 ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_AMBIENT, 0.7f, 1);
        Component name = Component.translatable(f.key("short"));
        return say(p, Haunt.BATHS, Component.empty().append(name).append(": ").append(k == 0 ? t("baths.plain." + p.getRandom().nextInt(3)) : Component.translatable(f.key(k > 0 ? "bath.loves" : "bath.hates"))).append(" (" + (by > 0 ? "+" : "") + by + ")"));
    }

    // ------------------------------------------------------------------ the temple

    /** An animal on a rope he has brought along. */
    private static Animal led(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(12), m -> m.getLeashHolder() == p && !m.isBaby()).stream().findFirst().orElse(null);
    }

    private static boolean has(ServerPlayer p, Offering o) {
        if (p.getAbilities().instabuild) return true;
        return switch (o) {
            case FRUITS -> p.getInventory().countItem(Items.WHEAT) >= PlaceRules.WHEAT && p.getInventory().countItem(Items.HONEY_BOTTLE) >= PlaceRules.HONEY;
            case ANIMAL -> led(p) != null;
            case GOLD -> p.getInventory().countItem(Items.GOLD_INGOT) >= PlaceRules.INGOTS;
        };
    }

    private static double chance(ServerPlayer p, Offering o) {
        return PlaceRules.favourable(o, DomusService.room(p, DomusRules.Piece.SACRARIUM), FigureService.on(p.server.overworld()) && FigureService.regard(p, Figure.CORNELIA) >= FigureRules.FRIEND);
    }

    private static void temple(ServerPlayer p, CompoundTag t) {
        Guest g = guest(p);
        ServerLevel level = p.server.overworld();
        God now = god(p);
        if (now != null) { t.putString("god", now.id()); t.putInt("left", left(level, g.until)); }
        t.putBoolean("done", g.sacrifice == DiplomacyService.day(level));
        ListTag gods = new ListTag(), offers = new ListTag();
        for (God x : God.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("id", x.id());
            c.putString("icon", x.icon);
            c.putString("does", json(p, Boons.text(x.effects)));
            gods.add(c);
        }
        for (Offering o : Offering.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("id", o.id());
            c.putBoolean("have", has(p, o));
            c.putInt("chance", (int) Math.round(chance(p, o) * 100));
            offers.add(c);
        }
        t.put("gods", gods);
        t.put("offerings", offers);
    }

    public static boolean sacrifice(ServerPlayer p, God x, Offering o, double roll) {
        ServerLevel level = p.server.overworld();
        Guest g = guest(p);
        long day = DiplomacyService.day(level);
        if (x == null || o == null || g.sacrifice == day) return false;
        if (!has(p, o)) return no(p, t("temple.missing"));
        double chance = chance(p, o);
        if (!p.getAbilities().instabuild || o == Offering.ANIMAL && led(p) != null) switch (o) {
            case FRUITS -> { take(p, Items.WHEAT, PlaceRules.WHEAT); take(p, Items.HONEY_BOTTLE, PlaceRules.HONEY); p.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(Items.GLASS_BOTTLE)); }
            case ANIMAL -> {
                Animal a = led(p);
                a.dropLeash(true, true);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, a.getX(), a.getY() + 0.5, a.getZ(), 14, 0.4, 0.3, 0.4, 0.02);
                a.discard();
            }
            case GOLD -> take(p, Items.GOLD_INGOT, PlaceRules.INGOTS);
        }
        g.sacrifice = day;
        int omen = PlaceRules.omen(roll, chance);
        if (omen > 0) {
            g.god = x;
            g.until = level.getDayTime() + PlaceRules.BLESSED * DAY / (omen == 1 ? 2 : 1);
        }
        dirty(p);
        level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.7, 0.6, 0.7, 0.02);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 8, 0.4, 0.2, 0.4, 0.03);
        sound(p, SoundEvents.FIRECHARGE_USE, 0.6f, 0.8f);
        sound(p, omen == 2 ? SoundEvents.BELL_RESONATE : omen == 1 ? SoundEvents.BELL_BLOCK : SoundEvents.FIRE_EXTINGUISH, 0.8f, 1);
        RebuildRome.LOGGER.info("[Places] {} sacrificed {} to {}: omen {}", p.getGameProfile().getName(), o, x, omen);
        return say(p, Haunt.TEMPLE, t("temple.omen." + omen, Component.translatable("rebuildrome.god." + x.id())));
    }

    // ------------------------------------------------------------------ the library

    private static int price(Scroll s) { return Pace.price(s.price); }

    private static void library(ServerPlayer p, CompoundTag t) {
        Guest g = guest(p);
        ServerLevel level = p.server.overworld();
        ListTag l = new ListTag();
        for (Scroll s : Scroll.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("id", s.id());
            c.putString("does", json(p, Boons.text(s.effects)));
            c.putInt("price", price(s));
            c.putInt("days", s.days);
            c.putBoolean("read", g.read.contains(s));
            if (g.copies.containsKey(s)) c.putInt("left", left(level, g.copies.get(s)));
            l.add(c);
        }
        t.put("scrolls", l);
        t.putInt("free", PlaceRules.copies(DomusService.room(p, DomusRules.Piece.BIBLIOTHECA)) - g.copies.size());
        t.putInt("copies", PlaceRules.copies(DomusService.room(p, DomusRules.Piece.BIBLIOTHECA)));
    }

    static boolean copy(ServerPlayer p, Scroll s) {
        Guest g = guest(p);
        if (s == null || g.read.contains(s) || g.copies.containsKey(s) || g.copies.size() >= PlaceRules.copies(DomusService.room(p, DomusRules.Piece.BIBLIOTHECA))) return false;
        if (!take(p, RRRegistries.DENARIUS.get(), price(s))) return no(p, t("poor"));
        g.copies.put(s, p.server.overworld().getDayTime() + s.days * DAY);
        dirty(p);
        sound(p, SoundEvents.BOOK_PAGE_TURN, 1, 0.9f);
        return say(p, Haunt.LIBRARY, t("library.said", Component.translatable("rebuildrome.scroll." + s.id()), s.days));
    }

    /** The copyists have finished: a messenger brings the scroll. */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 43) return;
        ServerLevel level = event.getServer().overworld();
        if (!on(level)) return;
        PlaceState st = PlaceState.get(level);
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) deliver(level, st, p);
    }

    public static void deliver(ServerLevel level, PlaceState st, ServerPlayer p) {
        Guest g = st.guests().get(p.getUUID());
        if (g == null) return;
        for (Scroll s : List.copyOf(g.copies.keySet())) {
            if (level.getDayTime() < g.copies.get(s)) continue;
            g.copies.remove(s);
            g.read.add(s);
            dirty(p);
            p.sendSystemMessage(t("library.done", Component.translatable("rebuildrome.scroll." + s.id()), Boons.text(s.effects)).withStyle(ChatFormatting.GOLD));
            sound(p, SoundEvents.BOOK_PAGE_TURN, 1, 1.1f);
        }
        if (g.god != null && level.getDayTime() >= g.until) {
            p.sendSystemMessage(t("temple.gone", Component.translatable("rebuildrome.god." + g.god.id())).withStyle(ChatFormatting.GRAY));
            g.god = null;
            dirty(p);
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) { SAID.clear(); DICE.clear(); }

    // ------------------------------------------------------------------ tests

    /** Tests: one need not be there. */
    public static boolean anywhere;

    /** Tests: these dice instead of chance. */
    public static void fix(ServerPlayer p, int[] mine, int[] his) { Dice d = DICE.get(p.getUUID()); System.arraycopy(mine, 0, d.mine, 0, 3); System.arraycopy(his, 0, d.his, 0, 3); }
}
