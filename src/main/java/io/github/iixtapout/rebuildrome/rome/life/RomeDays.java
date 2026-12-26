package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Phase;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.stage.Audience;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Keeps the calendar of Rome (docs/systeme/rom-lebt.md): begins what is on when somebody is there to see it, and tells whoever is in the city. */
public final class RomeDays {
    private RomeDays() {}

    /** So long before the beginning the seats begin to fill. */
    static final int EARLY = 1500;

    private static final List<Show> SHOWS = new ArrayList<>();
    /** Audiences without a show: somebody fights out of turn. */
    private static Audience passers;
    /** Day a player was last told what is on, and which events he has been called to. */
    private static final Map<UUID, Long> TOLD = new HashMap<>(), CALLED = new HashMap<>();
    private static final Map<UUID, ArmorStand> SEATS = new HashMap<>();

    /** Stands in for a player in GameTests. */
    public static ServerPlayer observer;

    public static List<ServerPlayer> players(ServerLevel level) { return observer != null && observer.level() == level ? List.of(observer) : level.players(); }

    static ServerPlayer player(ServerLevel level, UUID id) { return observer != null && observer.getUUID().equals(id) ? observer : level.getServer().getPlayerList().getPlayer(id); }

    /** How far the show of an event has got; empty if there is none. For tests and the console. */
    public static String report(Event e) {
        Show s = show(e);
        return s == null ? "" : s.report();
    }

    /** What is wrong with the way of a triumph through this Rome; empty if a chariot can drive it. */
    public static String triumphWay(ServerLevel level) {
        TriumphShow.Route r = TriumphShow.route(level);
        return r == null ? "there is no way" : TriumphShow.check(level, r);
    }

    /** Anybody who is in this world; Rome is made for one player, others share his rival's colour. */
    public static ServerPlayer somebody(ServerLevel level) { return players(level).stream().findFirst().orElse(null); }

    /** What tomorrow brings. */
    public static Event tomorrow(ServerLevel level) { return RomeDaysState.get(level).on(day(level) + 1); }

    private static io.github.iixtapout.rebuildrome.life.Townsman regular(ServerLevel level, String id) {
        Capital rome = CapitalService.rome(level);
        var city = rome == null || rome.settlement == null ? null : io.github.iixtapout.rebuildrome.city.CityState.get(level).of(rome.settlement);
        var crowd = city == null ? null : io.github.iixtapout.rebuildrome.life.LifeService.crowd(city);
        return crowd == null ? null : crowd.regular(id);
    }

    /** Where somebody known by name is now, null if he is not in the streets near the player. */
    public static Vec3 find(ServerLevel level, String id) {
        var t = regular(level, id);
        return t == null ? null : t.position();
    }

    /** Shows the player where he is: he glows for a while. */
    public static boolean point(ServerPlayer p, String id) {
        var t = regular(p.server.overworld(), id);
        if (t == null) { p.displayClientMessage(Component.translatable("rebuildrome.figure.far").withStyle(ChatFormatting.RED), true); return false; }
        t.setGlowingTag(true);
        GLOWS.put(t, p.server.overworld().getGameTime() + 1200);
        return true;
    }

    /** He goes away with the player and is not seen in the streets any more. */
    public static void leave(ServerLevel level, String id) {
        var t = regular(level, id);
        if (t != null) t.discard();
    }

    private static final Map<io.github.iixtapout.rebuildrome.life.Townsman, Long> GLOWS = new HashMap<>();

    static long day(ServerLevel level) { return Math.floorDiv(level.getDayTime(), (long) Calendar.DAY); }

    static Show show(Event e) { return SHOWS.stream().filter(s -> s.event == e).findFirst().orElse(null); }

    public static boolean running(Event e) { return show(e) != null; }

    public static Event today(ServerLevel level) { return RomeDaysState.get(level).on(day(level)); }

    /** The games or the races are so near that one hears nothing else. */
    public static boolean loud(ServerPlayer p) {
        for (Show s : SHOWS) if ((s.event == Event.GAMES || s.event == Event.RACES) && s.level == p.level() && Math.hypot(p.getX() - s.middle.x, p.getZ() - s.middle.z) < Math.min(s.reach, 90)) return true;
        return false;
    }

    /** He rides in his triumph, or stands near enough to see it pass. */
    public static boolean marching(ServerPlayer p) {
        for (Show s : SHOWS) if (s instanceof TriumphShow t && s.level == p.level() && s.level.getPlayerByUUID(t.hero) instanceof net.minecraft.world.entity.player.Player h && h.distanceToSqr(p) < 120 * 120) return true;
        return false;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Show s : List.copyOf(SHOWS)) {
            boolean on;
            try {
                on = s.tick();
            } catch (RuntimeException ex) {                              // an ornament: it must not stop the game
                RebuildRome.LOGGER.error("[Rome] {} breaks off", s.event, ex);
                on = false;
            }
            if (!on) {
                RebuildRome.LOGGER.debug("[Rome] {} is over after {} ticks: {}", s.event, s.age, s.report());
                s.end();
                SHOWS.remove(s);
            }
        }
        if (!SEATS.isEmpty() && event.getServer().getTickCount() % 10 == 4) SEATS.entrySet().removeIf(e -> {
            if (e.getValue().isVehicle()) return false;
            e.getValue().discard();
            return true;
        });
        if (event.getServer().getTickCount() % 20 != 13) return;
        GLOWS.entrySet().removeIf(e -> {
            if (!e.getKey().isRemoved() && e.getValue() > e.getKey().level().getGameTime()) return false;
            e.getKey().setGlowingTag(false);
            return true;
        });
        ServerLevel level = event.getServer().overworld();
        io.github.iixtapout.rebuildrome.rome.affairs.AffairService.tick(level);
        if (players(level).isEmpty() || !RRConfig.ROME_LIFE.get()) return;
        Capital rome = CapitalService.rome(level);
        if (rome == null || rome.phase != Phase.STANDING || rome.definition() == null) return;
        long time = level.getDayTime(), today = day(level), t = Math.floorMod(time, (long) Calendar.DAY);
        RomeDaysState st = RomeDaysState.get(level);
        Event e = st.on(today);
        if (io.github.iixtapout.rebuildrome.rome.civil.CivilService.troubled(level)) {                // nobody holds games in a civil war
            for (ServerPlayer p : players(level)) TOLD.put(p.getUUID(), today);
            return;
        }
        for (ServerPlayer p : players(level)) if (Math.hypot(p.getX() - rome.site.getX(), p.getZ() - rome.site.getZ()) < rome.definition().radius() + 12) inTheCity(p, e, today, (int) t);
        if (t < e.from - EARLY || t >= e.to || st.held(e, today) || running(e)) return;
        Show s = make(level, e);
        if (s == null) return;
        if (s.guests().isEmpty()) s.end(); else SHOWS.add(s);
    }

    /** The show of an event, null if it has no place here. */
    private static Show make(ServerLevel level, Event e) {
        Venue v = Venue.of(level, switch (e) { case GAMES -> Venue.COLOSSEUM; case RACES -> Venue.CIRCUS; case SENATE -> Venue.CURIA; case FORUM -> Venue.FORUM; case MARKET -> Venue.CATTLE_MARKET; });
        if (v == null) return null;
        Vec3 at = v.at(v.origin()[0], 1, v.origin()[2]);
        if (players(level).stream().noneMatch(p -> Math.hypot(p.getX() - at.x, p.getZ() - at.z) < 190)) return null;
        return switch (e) {
            case GAMES -> new ColosseumShow(level, v);
            case RACES -> new CircusShow(level, v);
            case SENATE -> new SenateShow(level, v);
            case FORUM -> new ForumShow(level, v);
            case MARKET -> new MarketShow(level, v);
        };
    }

    /** A vote of the player's own is taken in the meeting he sits in; false if there is none. */
    public static boolean divide(ServerPlayer p, double yes, Component what, java.util.function.IntConsumer done) {
        return show(Event.SENATE) instanceof SenateShow s && s.divide(p, yes, what, done);
    }

    /** Votes more for whoever speaks for his motion himself. */
    public static int bonus(ServerPlayer p) { return show(Event.SENATE) instanceof SenateShow s && s.inside().contains(p) ? SenateShow.PRESENT : 0; }

    /** Where the people of the city go now, for its crowd (life/). */
    public static io.github.iixtapout.rebuildrome.life.Place.Rush rush(ServerLevel level) {
        if (!RRConfig.ROME_LIFE.get()) return null;
        RomeDaysState st = RomeDaysState.get(level);
        Event e = st.on(day(level));
        long t = Math.floorMod(level.getDayTime(), (long) Calendar.DAY);
        String where = switch (e) { case GAMES -> Venue.COLOSSEUM; case RACES -> Venue.CIRCUS; case SENATE -> Venue.CURIA; default -> null; };
        if (where == null) return null;
        if (t > e.from - EARLY && t < e.from + 200) return new io.github.iixtapout.rebuildrome.life.Place.Rush(where, true, e == Event.SENATE);
        if (st.held(e, day(level)) && !running(e) && t < e.to + 1600) return new io.github.iixtapout.rebuildrome.life.Place.Rush(where, false, e == Event.SENATE);
        return null;
    }

    /** Begins an event at once (console, tests). */
    public static boolean start(ServerLevel level, Event e) {
        Show old = show(e);
        if (old != null) { old.end(); SHOWS.remove(old); }
        Show s = make(level, e);
        return s != null && SHOWS.add(s);
    }

    public static void stop() {
        SHOWS.forEach(Show::end);
        SHOWS.clear();
        if (passers != null) passers.discard();
        passers = null;
    }

    // ------------------------------------------------------------------ people

    /** The sand of the Colosseum, null without one. */
    public static io.github.iixtapout.rebuildrome.arena.Arena colosseum(ServerLevel level) { return ColosseumShow.arena(level); }

    /** People gather in the Colosseum because somebody fights there out of turn. */
    public static Audience gather(ServerLevel level, double fill) {
        Show s = show(Event.GAMES);
        if (s != null && s.audience != null) return s.audience;
        Venue v = Venue.of(level, Venue.COLOSSEUM);
        if (v == null) return null;
        if (passers == null || passers.isRemoved()) passers = Audience.of(level, v, v.at(51.5, 1, 43.5), false);
        if (passers != null) passers.fill(Math.max(fill, passers.fill()));
        return passers;
    }

    private static void inTheCity(ServerPlayer p, Event e, long today, int t) {
        RomeDaysState st = RomeDaysState.get(p.serverLevel());
        if (TOLD.getOrDefault(p.getUUID(), -1L) != today && t < 13000) {
            TOLD.put(p.getUUID(), today);
            boolean over = t >= e.to || st.held(e, today);
            Component what = over ? Component.translatable("rebuildrome.rome.today.over", Component.translatable(st.on(today + 1).key())) : Component.translatable(t >= e.from ? "rebuildrome.rome.today.now" : "rebuildrome.rome.today", Component.translatable(e.key()), Calendar.clock(e.from));
            io.github.iixtapout.rebuildrome.arena.ArenaMatch.show(p, Component.translatable("rebuildrome.rome.name").withStyle(ChatFormatting.GOLD), what, 80);
            p.sendSystemMessage(Component.empty().append(what).withStyle(ChatFormatting.YELLOW).append(" ").append(Bets.button("rebuildrome.rome.calendar.button", "/rom")));
        }
        invite(p, today, t);
        if (t >= e.from - 700 && t < e.from && CALLED.getOrDefault(p.getUUID(), -1L) != today) {
            CALLED.put(p.getUUID(), today);
            MutableComponent c = Component.translatable("rebuildrome.rome.soon", Component.translatable(e.key())).withStyle(ChatFormatting.YELLOW);
            if (e == Event.GAMES) c.append(" ").append(seat("colosseum"));
            if (e == Event.RACES) c.append(" ").append(seat("circus"));
            if (e == Event.SENATE) c.append(" ").append(seat("curia"));
            p.sendSystemMessage(c);
        }
    }

    // ------------------------------------------------------------------ the triumph

    /** Does Rome celebrate this man's victories with a triumph of its own? */
    public static boolean celebrates(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        Capital rome = RRConfig.ROME_LIFE.get() ? CapitalService.rome(level) : null;
        return rome != null && rome.phase == Phase.STANDING && SenateService.heard(p);
    }

    private static List<net.minecraft.world.entity.Mob> men(ServerPlayer p) {
        return new ArrayList<>(p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(48, 24, 48), m -> io.github.iixtapout.rebuildrome.integration.Integrations.units().isOwnedBy(m, p.getUUID())));
    }

    static final int MEN = io.github.iixtapout.rebuildrome.military.field.TriumphService.MIN_SOLDIERS, MOST = 24;
    private static final Map<UUID, Long> INVITED = new HashMap<>();

    private static void invite(ServerPlayer p, long today, int t) {
        ServerLevel level = p.serverLevel();
        if (t > 11000 || INVITED.getOrDefault(p.getUUID(), -1L) == today || !celebrates(p)) return;
        List<String> won = io.github.iixtapout.rebuildrome.military.field.TriumphState.get(level).owed(p.getUUID());
        if (won.isEmpty() || SHOWS.stream().anyMatch(s -> s instanceof TriumphShow)) return;
        boolean ready = men(p).size() >= MEN;
        if (!ready && TOLD.getOrDefault(p.getUUID(), -1L) != today) return;
        INVITED.put(p.getUUID(), ready ? today : INVITED.getOrDefault(p.getUUID(), -1L));
        if (ready) p.sendSystemMessage(Component.translatable("rebuildrome.triumph.rome.ready", String.join(", ", won)).withStyle(ChatFormatting.GOLD).append(" ").append(Bets.button("rebuildrome.triumph.rome.button", "/rom triumph")));
        else if (HINTED.getOrDefault(p.getUUID(), -1L) != today) {
            HINTED.put(p.getUUID(), today);
            p.sendSystemMessage(Component.translatable("rebuildrome.triumph.rome.men", MEN).withStyle(ChatFormatting.YELLOW));
        }
    }

    private static final Map<UUID, Long> HINTED = new HashMap<>();

    /** Begins the triumph a player has earned. */
    public static boolean triumph(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        var st = io.github.iixtapout.rebuildrome.military.field.TriumphState.get(level);
        String no = !SenateService.inRome(p) || p.level() != level ? "rebuildrome.rome.seat.far" : st.owed(p.getUUID()).isEmpty() || !celebrates(p) ? "rebuildrome.triumph.rome.none" : men(p).size() < MEN ? "rebuildrome.triumph.rome.men"
                : Math.floorMod(level.getDayTime(), (long) Calendar.DAY) > 11500 ? "rebuildrome.triumph.rome.night" : SHOWS.stream().anyMatch(s -> s instanceof TriumphShow) ? "rebuildrome.triumph.rome.busy" : "";
        TriumphShow s = null;
        if (no.isEmpty()) {
            List<net.minecraft.world.entity.Mob> men = men(p);
            men.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(p)));
            s = TriumphShow.of(level, p, st.owed(p.getUUID()), new ArrayList<>(men.subList(0, Math.min(MOST, men.size()))));
            if (s == null) no = "rebuildrome.triumph.rome.none";
        }
        if (s == null) { p.displayClientMessage(Component.translatable(no, MEN).withStyle(ChatFormatting.RED), true); return false; }
        st.celebrate(p.getUUID());
        io.github.iixtapout.rebuildrome.skill.Deeds.count(p, "triumphs");
        SHOWS.add(s);
        return true;
    }

    /** What the triumph brings. */
    static void crowned(ServerPlayer p, int victories) {
        SenateService.triumph(p, victories);
        io.github.iixtapout.rebuildrome.rome.traces.TraceService.triumph(p);
    }

    static Component seat(String where) { return Bets.button("rebuildrome.rome.seat", "/rom platz " + where); }

    /** Brings a player who is near to a good seat. */
    public static boolean seat(ServerPlayer p, String where) {
        ServerLevel level = p.serverLevel();
        boolean circus = where.equals("circus"), curia = where.equals("curia");
        Venue v = level == p.server.overworld() ? Venue.of(level, circus ? Venue.CIRCUS : curia ? Venue.CURIA : Venue.COLOSSEUM) : null;
        Vec3 first = v == null ? null : circus ? v.at(84, 9.65, 46.6) : curia ? v.at(8.5, 1.65, 18.5) : v.at(51.5, 10, 58.25);
        Vec3 at = curia && first != null && SEATS.values().stream().anyMatch(s -> s.isVehicle() && s.distanceToSqr(first) < 1) ? v.at(20.5, 1.65, 18.5) : first;
        if (at == null || !SenateService.inRome(p) || p.isPassenger() && p.getVehicle() != SEATS.get(p.getUUID())) {
            p.displayClientMessage(Component.translatable("rebuildrome.rome.seat.far").withStyle(ChatFormatting.RED), true);
            return false;
        }
        sit(p, at, v.yaw(curia ? at.distanceToSqr(v.at(8.5, 1.65, 18.5)) < 1 ? -90 : 90 : 180));
        return true;
    }

    /** Sits a player down there; he gets up like from a horse. */
    static void sit(ServerPlayer p, Vec3 at, float yaw) {
        ArmorStand s = EntityType.ARMOR_STAND.create(p.serverLevel());
        if (s == null) return;
        var t = new net.minecraft.nbt.CompoundTag();
        s.addAdditionalSaveData(t);
        for (String k : new String[]{"Invisible", "Marker", "Small", "NoGravity"}) t.putBoolean(k, true);
        s.readAdditionalSaveData(t);
        s.setInvulnerable(true);
        s.moveTo(at.x, at.y - 0.05, at.z, yaw, 0);
        s.getPersistentData().putBoolean("rebuildrome_seat", true);
        p.serverLevel().addFreshEntity(s);
        p.connection.teleport(at.x, at.y, at.z, yaw, 12);
        if (!p.startRiding(s, true)) { s.discard(); return; }
        ArmorStand old = SEATS.put(p.getUUID(), s);
        if (old != null) old.discard();
    }

    /** Games a player gives to the people: this afternoon, or tomorrow if it is too late for that. */
    public static void sponsor(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (!RRConfig.ROME_LIFE.get() || CapitalService.rome(level) == null) return;
        long day = day(level) + (Math.floorMod(level.getDayTime(), (long) Calendar.DAY) > Event.GAMES.from - 600 ? 1 : 0);
        RomeDaysState.get(level).sponsor(day, p.getGameProfile().getName());
        p.sendSystemMessage(Component.translatable(day == day(level) ? "rebuildrome.rome.games.sponsored.today" : "rebuildrome.rome.games.sponsored.tomorrow").withStyle(ChatFormatting.GOLD));
    }

    /** Whoever has seen a show to its end is known in the city: a little favour with the people. */
    static void attended(ServerPlayer p, Event e, boolean own) {
        SenateService.seen(p, e == Event.GAMES || e == Event.RACES ? SenateRules.Party.POPULARES : SenateRules.Party.OPTIMATES, 2);
        io.github.iixtapout.rebuildrome.skill.SkillService.gain(p, 6);
    }

    /** Seats never outlive the game. */
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(Show.TAG)) { event.setCanceled(true); return; }
        if (event.loadedFromDisk() && event.getEntity() instanceof ArmorStand s && s.getPersistentData().contains("rebuildrome_seat")) event.setCanceled(true);
    }

    public static void onStopping(ServerStoppingEvent event) {
        stop();
        SEATS.values().forEach(net.minecraft.world.entity.Entity::discard);
        SEATS.clear();
        TOLD.clear();
        CALLED.clear();
        INVITED.clear();
        HINTED.clear();
    }
}
