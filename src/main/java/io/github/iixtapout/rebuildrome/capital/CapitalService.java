package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Phase;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.GuardPlan;
import io.github.iixtapout.rebuildrome.settlement.plan.Rect;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Capitals of the foreign peoples (docs/systeme/hauptstaedte.md): their place is known from the beginning, they are built like
 * the player's own city when somebody comes near, and then live on as the strongest town of their people.
 */
public final class CapitalService {
    private CapitalService() {}

    /** A capital is built before its walls can be seen. */
    static final int APPROACH = 700;
    private static final int EVERY = 40, RUMOUR = 110, SIEGE = 130;
    private static final Map<String, CompletableFuture<BlockPos>> SEARCHES = new HashMap<>();
    private static final Map<String, CapitalWorks> WORKS = new HashMap<>();

    // ------------------------------------------------------------------ ticking

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 23 || !RRConfig.SETTLEMENTS_ENABLED.get() || !RRConfig.CAPITALS.get()) return;
        ServerLevel level = event.getServer().overworld();
        if (level.players().isEmpty()) return;                                // nobody plays: nothing to look for (and tests stay among themselves)
        CapitalState st = CapitalState.get(level);
        for (CapitalDefinition d : CapitalDefinition.Registry.INSTANCE.all(level)) {
            Capital c = st.of(d.id());
            if (c == null) search(level, st, d);
            else if (c.phase == Phase.SITE) {
                if (someone(level, c.site, APPROACH) && turn(st, d)) begin(level, c);
            } else if (c.phase == Phase.BUILDING || c.phase == Phase.STANDING && !c.wonderBuilt) works(level, c).tick();
            else if (c.phase == Phase.STANDING) {
                if (!d.town()) siege(level, st, c);
                if (!d.town() && event.getServer().getTickCount() % 400 == 23 && level.isLoaded(c.site) && someone(level, c.site, 90)) RulerService.enthrone(level, c);
            }
        }
        rumours(level, st);
        if (!st.realmsTold()) realms(level, st);
    }

    /** One great city after the other: the towns wait until the capitals near by stand, those of the Romans until there is a Rome they belong to. */
    private static boolean turn(CapitalState st, CapitalDefinition d) {
        if (!d.town()) return true;
        for (Capital o : st.all()) if (o.phase == Phase.BUILDING) return false;
        Capital seat = st.of(d.culture());
        return seat == null || seat.phase == Phase.STANDING || seat.phase == Phase.NOWHERE || !seat.definition().home();
    }

    /** As soon as it is known where the kings sit, their realms are drawn on everybody's map, roughly. */
    private static void realms(ServerLevel level, CapitalState st) {
        var seats = seats(level);
        if (seats == null || seats.isEmpty()) return;
        st.tellRealms();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            io.github.iixtapout.rebuildrome.map.MapService.send(p);
            p.sendSystemMessage(Component.translatable("rebuildrome.map.realms_known", seats.size()).withStyle(ChatFormatting.GOLD));
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        SEARCHES.clear();
        WORKS.clear();
        TRIED.clear();
    }

    private static boolean someone(ServerLevel level, BlockPos at, double range) {
        return level.players().stream().anyMatch(p -> !p.isSpectator() && Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < range);
    }

    /** The works of this very capital; those of one that has been given up meanwhile are of no use to it. */
    private static CapitalWorks works(ServerLevel level, Capital c) { return WORKS.compute(c.id, (k, w) -> w != null && w.of(c) ? w : new CapitalWorks(level, c)); }

    /** 0–1 while it is being built, 1 when it stands, −1 before. */
    public static double progress(ServerLevel level, Capital c) {
        return c.phase == Phase.STANDING ? 1 : c.phase != Phase.BUILDING ? -1 : works(level, c).progress();
    }

    // ------------------------------------------------------------------ the place

    private static void search(ServerLevel level, CapitalState st, CapitalDefinition d) {
        var f = SEARCHES.get(d.id());
        if (f == null) {
            if (!SEARCHES.isEmpty()) return;                                    // one after the other, so that they keep their distance
            var avoid = avoid(level, st, null);
            for (BlockPos p : TRIED.getOrDefault(d.id(), List.of())) avoid.add(new CapitalSites.Avoid(p.getX(), p.getZ(), 90));
            SEARCHES.put(d.id(), CompletableFuture.supplyAsync(() -> CapitalSites.city(CapitalSites.World.of(level), d, avoid, level.getSeed()), io.github.iixtapout.rebuildrome.core.Surveyor.thread()));
            return;
        }
        if (!f.isDone()) return;
        SEARCHES.remove(d.id());
        Capital c = new Capital(d.id());
        BlockPos at = null;
        try {
            at = f.join();
        } catch (RuntimeException e) {
            RebuildRome.LOGGER.error("[Capital] search for {} failed", d.name(), e);
        }
        if (at == null) c.phase = Phase.NOWHERE;
        else c.site = at;
        c.ruler = d.rulers().isEmpty() ? "" : d.rulers().get(Math.floorMod(level.getSeed() ^ d.culture().hashCode(), d.rulers().size()));
        st.put(c);
    }

    /** A world is opened: is it the drawn one, whose cities have plans of their own? */
    public static void onLevelLoad(net.neoforged.neoforge.event.level.LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel l && l.dimension() == net.minecraft.world.level.Level.OVERWORLD) world(l);
    }

    private static void world(ServerLevel level) { CapitalDefinition.Registry.INSTANCE.world(io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)); }

    /** Finds the place of Rome round the start of a new world and puts it down; returns where one arrives, {x, y, z, side one looks to}, or null. */
    public static int[] home(ServerLevel level, BlockPos start) {
        world(level);
        CapitalState st = CapitalState.get(level);
        for (CapitalDefinition d : CapitalDefinition.Registry.INSTANCE.all()) {
            if (!d.home() || st.of(d.id()) != null) continue;
            var h = CapitalSites.home(CapitalSites.World.of(level, start), d, List.of(), true);
            if (h == null) return null;
            Capital c = new Capital(d.id());
            c.site = h.site();
            c.ruler = d.rulers().get(Math.floorMod(level.getSeed() ^ d.culture().hashCode(), d.rulers().size()));
            st.put(c);
            return h.arrival();
        }
        return null;
    }

    /** Rome, if there is one in this world and it is not switched off. */
    public static Capital rome(ServerLevel level) {
        if (!RRConfig.CAPITALS.get() || !RRConfig.ROME.get()) return null;
        for (Capital c : CapitalState.get(level).all()) if (c.phase != Phase.NOWHERE && c.definition() != null && c.definition().home()) return c;
        return null;
    }

    /** The realm Rome is the head of, null as long as she does not stand. */
    public static String romanFaction(ServerLevel level) {
        Capital r = rome(level);
        return r == null || r.settlement == null ? null : SettlementManager.get(level).get(r.settlement).map(SettlementState::factionId).orElse(null);
    }

    /** How long villages wait for the capitals to be found, in ticks since the server started. */
    private static final int PATIENCE = 20 * 300;

    /** Where the kings sit, or null while that is still being looked up. */
    public static List<io.github.iixtapout.rebuildrome.settlement.gen.Realms.Seat> seats(ServerLevel level) {
        if (!RRConfig.CAPITALS.get()) return List.of();
        CapitalState st = CapitalState.get(level);
        List<io.github.iixtapout.rebuildrome.settlement.gen.Realms.Seat> out = new ArrayList<>();
        for (CapitalDefinition d : CapitalDefinition.Registry.INSTANCE.all(level)) {
            Capital c = st.of(d.id());
            if (c == null) { if (level.getServer().getTickCount() < PATIENCE) return null; }
            else if (c.phase != Phase.NOWHERE) out.add(new io.github.iixtapout.rebuildrome.settlement.gen.Realms.Seat(c.culture, c.site.getX(), c.site.getZ()));
        }
        return out;
    }

    /** Towns, colonies and the other capitals keep their distance. */
    static List<CapitalSites.Avoid> avoid(ServerLevel level, CapitalState st, Capital but) {
        List<CapitalSites.Avoid> out = new ArrayList<>();
        for (SettlementState s : SettlementManager.get(level).all()) if (but == null || !s.id().equals(but.settlement)) out.add(new CapitalSites.Avoid(s.center().getX(), s.center().getZ(), 190));
        for (BlockPos p : Integrations.colonies().colonyCenters(level)) out.add(new CapitalSites.Avoid(p.getX(), p.getZ(), 420));
        for (var t : io.github.iixtapout.rebuildrome.tomb.TombState.get(level).tombs()) out.add(new CapitalSites.Avoid(t.center.getX(), t.center.getZ(), 60));
        if (io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) {             // every place has its name there, also those nobody has seen: a wonder comes to lie between them
            for (var p : io.github.iixtapout.rebuildrome.mare.MareWorld.places()) {
                if (but != null && Math.hypot(p.x() - but.site.getX(), p.z() - but.site.getZ()) < 40) continue;
                var d = p.rank() < 2 ? null : CapitalDefinition.Registry.INSTANCE.all(level).stream().filter(x -> x.town() ? x.id().equals(p.id()) : p.rank() == 3 && x.culture().equals(p.culture())).findFirst().orElse(null);
                out.add(new CapitalSites.Avoid(p.x(), p.z(), d == null ? 110 : d.radius() + 30));
            }
            return out;
        }
        for (Capital c : st.all()) if (c != but && c.phase != Phase.NOWHERE) out.add(new CapitalSites.Avoid(c.site.getX(), c.site.getZ(), CapitalRules.APART));
        return out;
    }

    /** True if this place belongs to a capital that stands or is to come: no village, camp or tomb may be put there. */
    public static boolean reserved(ServerLevel level, int x, int z, int margin) {
        for (Capital c : CapitalState.get(level).all()) {
            if (c.phase == Phase.NOWHERE || c.definition() == null) continue;
            if (Math.hypot(x - c.site.getX(), z - c.site.getZ()) < c.definition().radius() + 100 + margin) return true;
            if (c.wonder != null && Math.hypot(x - c.wonder.getX(), z - c.wonder.getZ()) < c.definition().wonder().reach() + 30 + margin) return true;
        }
        return false;
    }

    private static void begin(ServerLevel level, Capital c) {
        for (BlockPos p : Integrations.colonies().colonyCenters(level))
            if (Math.hypot(p.getX() - c.site.getX(), p.getZ() - c.site.getZ()) < 300 + c.definition().radius()) {     // the player was faster
                RebuildRome.LOGGER.info("[Capital] a colony stands where {} was to lie, looking for another place", c.definition().name());
                CapitalState.get(level).remove(c.id);
                return;
            }
        c.phase = Phase.BUILDING;
        CapitalState.get(level).setDirty();
        works(level, c);
    }

    /** Founds the capital at a given place at once (commands, tests, pictures). */
    public static Capital found(ServerLevel level, String id, BlockPos at) {
        CapitalDefinition d = CapitalDefinition.Registry.INSTANCE.of(id);
        if (d == null) return null;
        WORKS.remove(id);
        Capital c = new Capital(id);
        c.site = at;
        c.ruler = d.rulers().isEmpty() ? "" : d.rulers().getFirst();
        c.phase = Phase.BUILDING;
        CapitalState.get(level).put(c);
        works(level, c);
        return c;
    }

    /** Drives the works without the server's clock (tests and pictures without anybody near). */
    public static void push(ServerLevel level, Capital c) { if (c.phase == Phase.BUILDING || !c.wonderBuilt) works(level, c).tick(); }

    /** Places that did not do, by people; forgotten with the end of the game. */
    private static final Map<String, List<BlockPos>> TRIED = new HashMap<>();

    /** The place did not do: the next best one is looked for, in the background as before. */
    static void elsewhere(ServerLevel level, Capital c) {
        CapitalState st = CapitalState.get(level);
        WORKS.remove(c.id);
        List<BlockPos> tried = TRIED.computeIfAbsent(c.id, k -> new ArrayList<>());
        tried.add(c.site);
        if (tried.size() >= 6 || io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) c.phase = Phase.NOWHERE;       // on the drawn map there is no other place
        else st.remove(c.id);
        st.setDirty();
    }

    // ------------------------------------------------------------------ the town

    /** The city stands: it becomes a town like the others, with a realm, soldiers, merchants and its ruler. */
    static void complete(ServerLevel level, Capital c, CityState.City city) {
        CapitalDefinition d = c.definition();
        CityPlan plan = city.plan;
        Rect forum = plan.forum().rect();
        BlockPos center = new BlockPos(city.x0 + forum.centerX(), plan.forum().level() + 1, city.z0 + forum.centerZ());
        String faction = d.town() && c.culture.equals("roman") ? romanFaction(level) : null;       // the towns of the Romans are Rome's
        if (faction == null) faction = Integrations.factions().createAiFaction(d.name(), c.culture).orElse(null);
        SettlementState s = new SettlementState(UUID.randomUUID(), c.culture, d.name(), center, new BlockPos(city.x0, center.getY(), city.z0), d.town() ? CapitalRules.TOWN_TIER : 5, faction, level.getGameTime());
        if (d.town()) s.setTown(true);
        else s.setCapital(true);
        boolean[] streets = new boolean[plan.w * plan.d];
        for (int i = 0; i < streets.length; i++) streets[i] = plan.streetKind[i] >= 0;
        s.setRoads(plan.w, plan.d, streets);
        s.setPlaza(forum);
        s.setLastGrowthTick(level.getGameTime());
        for (var lot : plan.lots)
            s.plots().add(new SettlementState.PlotState(lot.rect(), lot.wish().id(), lot.turns(), s.tier(), lot == plan.forum(), 1, lot.level()));
        SettlementManager.get(level).add(s);
        c.settlement = city.settlement = s.id();
        c.phase = Phase.STANDING;
        io.github.iixtapout.rebuildrome.road.RoadService.founded(level, c.id, s.id());
        CityState.get(level).setDirty();
        CapitalState.get(level).setDirty();
        CultureDefinition culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, c.culture)).orElse(null);
        GuardPlan guards = guards(level, s);
        if (culture != null && guards != null) {
            var men = Garrison.deploy(level, s.planOrigin(), guards, culture, s.rank(), faction, level.getSeed() ^ c.id.hashCode(), s.id(), 0, 0, Integer.MAX_VALUE, Garrison.strength(level, s));
            RebuildRome.LOGGER.info("[Capital] {} stands: {} soldiers, {} gates", d.name(), men.size(), guards.gates().size());
        }
        for (int[] q : List.of(new int[]{forum.minX() + 3, forum.maxZ() - 3}, new int[]{forum.maxX() - 3, forum.minZ() + 3}).subList(0, d.town() ? 1 : 2))      // two merchants for a great city
            io.github.iixtapout.rebuildrome.trade.SettlementMarket.spawnTrader(level, s, io.github.iixtapout.rebuildrome.military.Duty.surface(level, city.x0 + q[0], city.z0 + q[1]));
        if (!d.town()) {
            RulerService.enthrone(level, c);
            CapitalLoot.fillPalace(level, c);
        }
        cattle(level, city);
        DiplomacyState.get(level).addChronicle(io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level), d.town() ? "rebuildrome.chronicle.town" : "rebuildrome.chronicle.capital", d.name());
        for (ServerPlayer p : level.players())
            if (p.blockPosition().distSqr(center) < 1000.0 * 1000.0)
                p.sendSystemMessage(Component.translatable(d.town() ? "rebuildrome.capital.town_near" : "rebuildrome.capital.near", d.name(), Component.translatable("rebuildrome.culture." + c.culture)).withStyle(ChatFormatting.GOLD));
    }

    /** Whatever grazed here before the city stood does not stray through its streets. */
    private static void cattle(ServerLevel level, CityState.City city) {
        var walls = new net.minecraft.world.phys.AABB(city.x0, level.getMinBuildHeight(), city.z0, city.x0 + city.plan.w, level.getMaxBuildHeight(), city.z0 + city.plan.d);
        for (var a : level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, walls, a -> !a.isPersistenceRequired() && !a.hasCustomName() && !a.isLeashed() && !a.isVehicle()
                && !(a instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerUUID() != null) && inside(city, a.blockPosition()))) a.discard();
    }

    private static boolean inside(CityState.City city, BlockPos p) {
        int x = p.getX() - city.x0, z = p.getZ() - city.z0;
        return x >= 0 && z >= 0 && x < city.plan.w && z < city.plan.d && city.plan.inside[z * city.plan.w + x];
    }

    /** Nor do animals appear inside the walls later on. */
    public static void onSpawn(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent event) {
        if (event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.NATURAL && event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION
                || !(event.getEntity() instanceof net.minecraft.world.entity.animal.Animal) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos at = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        for (CityState.City c : CityState.get(level).cities()) if (c.settlement != null && c.contains(at) && inside(c, at)) { event.setSpawnCancelled(true); return; }
    }

    /** The wonder is finished: a way leads there from the nearest gate, and whoever is near hears of it. */
    static void wonderStands(ServerLevel level, Capital c) {
        CapitalDefinition d = c.definition();
        RebuildRome.LOGGER.info("[Capital] the wonder of {} stands at {}, {} chests", d.name(), c.wonder.toShortString(), CapitalLoot.fillWonder(level, c));
        // flowers that the building has washed loose, and cattle that has fallen into the basin
        var around = new net.minecraft.world.phys.AABB(c.wonder).inflate(d.wonder().reach() + 40, 40, d.wonder().reach() + 40);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around, i -> i.getOwner() == null).forEach(net.minecraft.world.entity.Entity::discard);
        level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, around, a -> a.isInWater() && !a.hasCustomName() && !a.isLeashed() && !a.isVehicle()).forEach(net.minecraft.world.entity.Entity::discard);
        SettlementState s = SettlementManager.get(level).get(c.settlement).orElse(null);
        if (s == null) return;
        CityState.City city = CityState.get(level).of(s.id());
        if (city != null && d.wonderIn(city.plan) != null) { level.players().forEach(io.github.iixtapout.rebuildrome.map.MapService::send); return; }     // its streets lead there already
        double dx = s.center().getX() - c.wonder.getX(), dz = s.center().getZ() - c.wonder.getZ(), far = Math.max(1, Math.hypot(dx, dz)), edge = d.wonder().reach() + 6;
        BlockPos end = new BlockPos(c.wonder.getX() + (int) (dx / far * edge), c.wonder.getY(), c.wonder.getZ() + (int) (dz / far * edge));
        io.github.iixtapout.rebuildrome.road.RoadService.node(level, io.github.iixtapout.rebuildrome.road.RoadState.settlementNode(s.id()))
                .ifPresent(n -> io.github.iixtapout.rebuildrome.road.RoadService.schedule(level, n, io.github.iixtapout.rebuildrome.road.RoadService.pointNode(end, c.culture), false));
        level.players().forEach(io.github.iixtapout.rebuildrome.map.MapService::send);
    }

    /** Posts of its soldiers: at the gates, round the square, before the palace; riders between the crossing and the gates. */
    public static GuardPlan guards(ServerLevel level, SettlementState s) {
        CityState.City city = CityState.get(level).of(s.id());
        Capital c = CapitalState.get(level).of(s.id());
        if (city == null || c == null) return null;
        CityPlan plan = city.plan;
        List<int[]> gates = new ArrayList<>(), posts = new ArrayList<>(), streets = new ArrayList<>(), palace = new ArrayList<>();
        for (WallPlan.Gate g : plan.wall.gates()) {
            int dx = new int[]{0, 1, 0, -1}[g.side()], dz = new int[]{-1, 0, 1, 0}[g.side()];
            gates.add(new int[]{g.x(), g.z()});
            for (int k = -1; k <= 1; k += 2) posts.add(new int[]{g.x() - dx * 9 + dz * 4 * k, g.z() - dz * 9 + dx * 4 * k});     // inside, clear of the gatehouse
            streets.add(new int[]{plan.cx + dx * 9, plan.cz + dz * 9});
            streets.add(new int[]{g.x() - dx * 12, g.z() - dz * 12});
        }
        Rect f = plan.forum().rect();
        List<int[]> square = List.of(new int[]{f.minX() + 1, f.minZ() + 1}, new int[]{f.maxX() - 1, f.minZ() + 1}, new int[]{f.maxX() - 1, f.maxZ() - 1}, new int[]{f.minX() + 1, f.maxZ() - 1},
                new int[]{plan.cx + 5, plan.cz + 5}, new int[]{plan.cx - 5, plan.cz - 5}, new int[]{plan.cx + 5, plan.cz - 5}, new int[]{plan.cx - 5, plan.cz + 5});
        List<int[]> round = List.of(new int[]{f.centerX(), f.minZ() + 1}, square.get(1), new int[]{f.maxX() - 1, f.centerZ()}, square.get(2),
                new int[]{f.centerX(), f.maxZ() - 1}, square.get(3), new int[]{f.minX() + 1, f.centerZ()}, square.get(0));
        for (var lot : plan.lots) {
            if (!lot.wish().id().equals(c.definition().palace())) continue;
            int dx = new int[]{0, 1, 0, -1}[lot.side()], dz = new int[]{-1, 0, 1, 0}[lot.side()];
            for (int k : new int[]{-3, 3, -6, 6, -9, 9}) palace.add(new int[]{lot.doorX() + dx * 2 + dz * k, lot.doorZ() + dz * 2 + dx * k});
        }
        return new GuardPlan(gates, posts, square, round, streets, palace);
    }

    // ------------------------------------------------------------------ the realm

    /** Towns of its people that still follow their king. */
    public static List<SettlementState> loyal(ServerLevel level, SettlementState capital) {
        return SettlementManager.get(level).all().stream().filter(s -> s != capital && s.culture().equals(capital.culture()) && !foreign(level, s, capital)).toList();
    }

    /** Towns of its people that belong to somebody else now. */
    public static int lost(ServerLevel level, SettlementState capital) {
        return (int) SettlementManager.get(level).all().stream().filter(s -> s != capital && s.culture().equals(capital.culture()) && foreign(level, s, capital)).count();
    }

    /** Owned by a realm of another people: a player, or a town that conquered it. */
    private static boolean foreign(ServerLevel level, SettlementState s, SettlementState capital) {
        if (s.factionId() == null || s.factionId().equals(capital.factionId())) return false;
        if (DiplomacyState.get(level).isPlayerFaction(s.factionId())) return true;
        return SettlementManager.get(level).all().stream().anyMatch(o -> s.factionId().equals(o.factionId()) && !o.culture().equals(capital.culture()));
    }

    /** While enemies fight inside the walls the loyal towns send help, once every few days. */
    private static void siege(ServerLevel level, CapitalState st, Capital c) {
        SettlementState s = SettlementManager.get(level).get(c.settlement).orElse(null);
        if (s == null || s.factionId() == null) return;
        long day = io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level);
        if (c.helped >= 0 && day - c.helped < CapitalRules.HELP_AGAIN) return;
        var ds = DiplomacyState.get(level);
        for (ServerPlayer p : level.players()) {
            String own = ds.playerFaction(p.getUUID());
            if (p.isSpectator() || own == null || own.equals(s.factionId()) || p.blockPosition().distSqr(s.center()) > SIEGE * (double) SIEGE || !ds.relation(own, s.factionId()).war()) continue;
            int[] have = Garrison.count(level, s.center(), s.id()), full = Garrison.strength(level, s);
            if (have[0] + have[1] == 0 || have[0] + have[1] > (full[0] + full[1]) * 0.7) return;                                // only when it is getting serious
            int n = help(level, c, s, p);
            c.helped = day;
            st.setDirty();
            if (n > 0) p.sendSystemMessage(Component.translatable("rebuildrome.capital.help", s.name(), n).withStyle(ChatFormatting.RED));
            return;
        }
    }

    /** Men of the loyal towns come in through the gate farthest from the attacker and go for him. Returns how many. */
    public static int help(ServerLevel level, Capital c, SettlementState s, net.minecraft.world.entity.LivingEntity attacker) {
        int n = CapitalRules.help(loyal(level, s).size());
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.culture()));
        var guards = guards(level, s);
        if (n == 0 || culture.isEmpty() || guards == null || guards.gates().isEmpty()) return 0;
        var roles = culture.get().unitRoles().stream().filter(r -> r.minTier() <= 4 && !r.mounted() && !r.elite()).toList();
        BlockPos o = s.planOrigin();
        int[] gate = guards.gates().stream().max(java.util.Comparator.comparingDouble(g -> attacker.distanceToSqr(o.getX() + g[0], attacker.getY(), o.getZ() + g[1]))).orElseThrow();
        int sx = Integer.signum(s.center().getX() - o.getX() - gate[0]), sz = Integer.signum(s.center().getZ() - o.getZ() - gate[1]), sent = 0;
        for (int i = 0; i < n; i++) {
            BlockPos at = io.github.iixtapout.rebuildrome.military.Duty.surface(level, o.getX() + gate[0] + sx * (8 + i / 3) + i % 3 - 1, o.getZ() + gate[1] + sz * (8 + i / 3) + i % 3 - 1);
            Mob m = Garrison.spawnUnit(level, Garrison.pick(roles, i), at, s.factionId());
            if (m == null) continue;
            m.setPersistenceRequired();
            m.setTarget(attacker);
            Integrations.units().holdPosition(m, s.center());
            sent++;
        }
        return sent;
    }

    /** The whole people takes its king's side: war with him is war with his towns, his friendship opens their gates. */
    public static void follow(ServerLevel level, String player, SettlementState capital, io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules.Action action) {
        var ds = DiplomacyState.get(level);
        for (SettlementState s : loyal(level, capital)) {
            if (s.factionId() == null || s.factionId().equals(capital.factionId())) continue;
            var r = ds.relation(player, s.factionId());
            var after = switch (action) {
                case DECLARE_WAR -> r.alliance() ? r : r.withFlags(true, false, false).withReputation(r.reputation() - 20);        // an ally of the player stays out of it
                case ALLIANCE -> r.war() ? r.withFlags(false, false, false).withReputation(Math.max(r.reputation(), 0)) : r.withReputation(r.reputation() + 25);
                case OFFER_PEACE, BUY_PEACE -> r.war() ? r.withFlags(false, false, false).withReputation(Math.max(r.reputation(), -20)) : r;
                case TRADE_AGREEMENT -> r.withReputation(r.reputation() + 10);
                default -> r;
            };
            if (!after.equals(r)) io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.set(level, player, s.factionId(), after);
        }
    }

    // ------------------------------------------------------------------ word of it

    /** In every town of its people one hears where the capital lies. */
    private static void rumours(ServerLevel level, CapitalState st) {
        for (Capital c : st.all()) {
            if (c.told || c.phase == Phase.NOWHERE || c.definition() == null || c.town()) continue;
            for (SettlementState s : SettlementManager.get(level).all()) {
                if (!s.culture().equals(c.culture) || s.capital()) continue;
                for (ServerPlayer p : level.players()) {
                    if (p.blockPosition().distSqr(s.center()) > RUMOUR * (double) RUMOUR) continue;
                    c.told = true;
                    st.setDirty();
                    int dx = c.site.getX() - p.getBlockX(), dz = c.site.getZ() - p.getBlockZ();
                    p.sendSystemMessage(Component.translatable("rebuildrome.capital.rumour", s.name(), c.definition().name(), Component.translatable(c.definition().title()), c.ruler,
                            (int) Math.round(Math.hypot(dx, dz) / 50) * 50, Component.translatable("rebuildrome.direction." + io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.compass(dx, dz))).withStyle(ChatFormatting.GOLD));
                    level.players().forEach(io.github.iixtapout.rebuildrome.map.MapService::send);
                    return;
                }
            }
        }
    }
}
