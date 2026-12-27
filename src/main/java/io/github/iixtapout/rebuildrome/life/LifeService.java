package io.github.iixtapout.rebuildrome.life;

import io.github.iixtapout.rebuildrome.chronicle.ChronicleText;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.empire.OfficeService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Keeps a {@link Crowd} for every town with a player in it (docs/systeme/stadtleben.md). */
public final class LifeService {
    private LifeService() {}

    private static final Map<Object, Crowd> CROWDS = new HashMap<>();

    /** Console only: colony whose citizens go about in a city that does not belong to it. */
    public static int guests = -1;

    /** Somebody comes into the streets from elsewhere, say out of the Curia, and goes home. False if nobody lives here. */
    public static boolean adopt(ServerLevel level, Townsman t) {
        for (var e : CROWDS.entrySet()) if (e.getValue().level == level && e.getKey() instanceof CityState.City c && c.contains(t.blockPosition())) return e.getValue().adopt(t);
        return false;
    }

    public static Crowd crowd(CityState.City c) { return CROWDS.get(c); }

    /** The people of a village, by its id. */
    public static Crowd crowd(java.util.UUID settlement) { return CROWDS.get(settlement); }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 == 9)
            for (ServerLevel level : event.getServer().getAllLevels())
                for (CityState.City c : CityState.get(level).cities())
                    if (c.opened >= 0 && !CROWDS.containsKey(c) && level.players().stream().anyMatch(p -> c.contains(p.blockPosition()))) CROWDS.put(c, new Crowd(level, new CityPlace(level, c, guests)));
        if (event.getServer().getTickCount() % 40 == 29 && io.github.iixtapout.rebuildrome.core.RRConfig.LIFE_VILLAGES.get()) {
            ServerLevel level = event.getServer().overworld();
            for (var s : io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all())
                if (!s.planned() && s.roads() != null && !CROWDS.containsKey(s.id()) && level.players().stream().anyMatch(p -> VillagePlace.near(s, p))) CROWDS.put(s.id(), new Crowd(level, new VillagePlace(level, s)));
        }
        CROWDS.entrySet().removeIf(e -> {
            boolean gone = e.getKey() instanceof java.util.UUID id && io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(e.getValue().level).all().stream().noneMatch(s -> s.id().equals(id)) || e.getKey() instanceof CityState.City c && (c.opened < 0 || !CityState.get(e.getValue().level).cities().contains(c)) || !tick(e.getValue());
            if (gone) { e.getValue().people().forEach(net.minecraft.world.entity.Entity::discard); e.getValue().patrols.sleep(); }
            return gone;
        });
    }

    /** The people are an ornament: whatever goes wrong with them must not stop the game. */
    private static boolean tick(Crowd c) {
        if (c.broken) return true;
        try {
            return c.tick();
        } catch (RuntimeException e) {
            io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.error("[Life] the streets stay empty", e);
            c.broken = true;
            c.people().forEach(net.minecraft.world.entity.Entity::discard);
            c.patrols.sleep();
            return true;
        }
    }

    /** Whoever marched in step when the game ended is his own master again. */
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getEntity() instanceof net.minecraft.world.entity.Mob m) || !io.github.iixtapout.rebuildrome.military.patrol.March.is(m)) return;
        io.github.iixtapout.rebuildrome.military.patrol.March.free(m);
        if (io.github.iixtapout.rebuildrome.military.Duty.kind(m).isEmpty() && io.github.iixtapout.rebuildrome.integration.Integrations.units().owned(m)) io.github.iixtapout.rebuildrome.integration.Integrations.units().followOwner(m);
    }

    public static void onServerStopped(ServerStoppedEvent event) { CROWDS.clear(); }

    // ------------------------------------------------------------------ what they say

    private static boolean hostile(ServerLevel level, VillagePlace v, ServerPlayer p) {
        DiplomacyState ds = DiplomacyState.get(level);
        String mine = ds.playerFaction(p.getUUID()), theirs = v.village().factionId();
        if (mine == null || theirs == null || mine.equals(theirs)) return false;
        var s = ds.relation(mine, theirs).status();
        return s == io.github.iixtapout.rebuildrome.diplomacy.Relation.Status.WAR || s == io.github.iixtapout.rebuildrome.diplomacy.Relation.Status.HOSTILE;
    }

    static Component greeting(ServerLevel level, Place place, ServerPlayer p, boolean child) {
        if (place instanceof VillagePlace v) return Crowd.line(child ? "village.child" : hostile(level, v, p) ? "village.hostile" : "village.greet", child ? 4 : hostile(level, v, p) ? 5 : 8);
        var office = OfficeService.officeTier(p);
        if (office.isPresent() && level.random.nextInt(3) > 0) return Component.translatable("rebuildrome.life.greet.office." + level.random.nextInt(3), Component.translatable(office.get().officeKey()));
        return Crowd.line(child ? "greet.child" : "greet", child ? 4 : 8);
    }

    /** Something to the point: danger, the weather, news from the empire, work on the city; otherwise small talk. */
    static Component answer(ServerLevel level, Place place, ServerPlayer p, Townsman t) {
        var rnd = level.random;
        if (t.hurry) return Crowd.line("help", 4);
        if (place instanceof VillagePlace v) return t.wardrobe().child() ? Crowd.line("village.child", 4) : hostile(level, v, p) ? Crowd.line("village.hostile", 5)
                : level.isRaining() && rnd.nextInt(3) == 0 ? Crowd.line("rain", 3) : Crowd.line("village", 12);
        if (t.wardrobe().child()) return Crowd.line("child", 8);
        if (t.role == LifeRules.Role.SELLER && rnd.nextInt(2) == 0) return Crowd.line("sell", 10);
        if (t.role == LifeRules.Role.WATCH) return Crowd.line("watch", 4);
        if (level.isRaining() && rnd.nextInt(3) == 0) return Crowd.line("rain", 3);
        if (!place.works().isEmpty() && rnd.nextInt(4) == 0) return Crowd.line("works", 4);
        List<DiplomacyState.ChronicleEntry> news = DiplomacyState.get(level).chronicle();
        if (!news.isEmpty() && rnd.nextInt(3) == 0) {
            var e = news.get(news.size() - 1 - rnd.nextInt(Math.min(4, news.size())));
            return Component.translatable("rebuildrome.life.news." + rnd.nextInt(3), ChronicleText.line(e.key(), e.args()));
        }
        if (rnd.nextInt(5) == 0 && io.github.iixtapout.rebuildrome.senate.SenateService.inRome(p)) {
            Component c = io.github.iixtapout.rebuildrome.rome.traces.TraceService.gossip(level, p);
            if (c == null) c = io.github.iixtapout.rebuildrome.rome.ludus.LudusService.gossip(level, p);
            if (c != null) return c;
        }
        String topic = switch (t.role) {
            case WATER -> "water";
            case TRAVELLER -> "traveller";
            case WORSHIPPER -> "temple";
            case PORTER -> "works";
            default -> "city";
        };
        return Crowd.line(topic, topic.equals("city") ? 10 : 4);
    }
}
