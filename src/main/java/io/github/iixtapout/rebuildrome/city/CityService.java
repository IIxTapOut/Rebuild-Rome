package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.plan.CityPlan;
import io.github.iixtapout.rebuildrome.city.plan.CityPlanner;
import io.github.iixtapout.rebuildrome.city.plan.CityWish;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * From the groma to the city (docs/systeme/stadtplaner.md): surveys the land around it, has a plan drawn in the
 * background and carries it out stage by stage.
 */
public final class CityService {
    /** Land around the city that is surveyed as well: room for the wall, the roads and what stands before the gates. */
    public static final int AROUND = 62;
    private static final int COLUMNS_PER_TICK = 6000;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("rebuildrome_city", java.util.Comparator.comparingLong(ChunkPos::toLong), 100);

    /** A plan in the making. */
    public static final class Draft {
        final ServerLevel level;
        final BlockPos groma;
        final int radius, variant, colony;
        final LandSurvey survey;
        final BiConsumer<Draft, CityState.City> done;
        final String people;
        CompletableFuture<CityPlan> plan;
        int age;

        Draft(ServerLevel level, BlockPos groma, int radius, int variant, int colony, String people, BiConsumer<Draft, CityState.City> done) {
            this.people = people;
            this.level = level;
            this.groma = groma;
            this.radius = radius;
            this.variant = variant;
            this.colony = colony;
            this.done = done;
            int half = radius + AROUND;
            survey = new LandSurvey(level, groma.getX() - half, groma.getZ() - half, 2 * half + 1, 2 * half + 1, sites(level, colony)).royal(!people.equals(CityCatalog.ROMAN));
        }

        /** 0–1 while the land is surveyed, then 1 until the plan is there. */
        public double progress() { return survey.progress(); }
    }

    private static final List<Draft> DRAFTS = new ArrayList<>();
    private static final Map<CityState.City, CityWorks> WORKS = new HashMap<>();

    private CityService() {}

    /** Corners of all buildings of a colony, those under construction included. */
    static List<BlockPos[]> sites(ServerLevel level, int colony) {
        return colony < 0 ? List.of() : Integrations.colonies().buildings(level, colony).stream().map(b -> new BlockPos[]{b.corner1(), b.corner2()}).toList();
    }

    /**
     * Starts a survey and a plan around the groma.
     *
     * @param done runs on the server thread with the proposal, or with null if there is no room for a city
     */
    public static Draft propose(ServerLevel level, BlockPos groma, int radius, int variant, int colony, BiConsumer<Draft, CityState.City> done) {
        return propose(level, groma, radius, variant, colony, CityCatalog.ROMAN, done);
    }

    /** @param people whose city it is to be: decides which buildings it gets and what it is made of */
    public static Draft propose(ServerLevel level, BlockPos groma, int radius, int variant, int colony, String people, BiConsumer<Draft, CityState.City> done) {
        DRAFTS.removeIf(d -> d.groma.equals(groma));
        Draft d = new Draft(level, groma, radius, variant, colony, people, done);
        DRAFTS.add(d);
        CityCatalog.INSTANCE.buildings();                                // starts measuring if that has not happened yet
        return d;
    }

    public static Draft draft(BlockPos groma) { return DRAFTS.stream().filter(d -> d.groma.equals(groma)).findFirst().orElse(null); }

    public static CityWorks works(CityState.City c) { return WORKS.get(c); }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Draft> it = List.copyOf(DRAFTS).iterator(); it.hasNext(); ) {
            Draft d = it.next();
            if (advance(d)) DRAFTS.remove(d);
        }
        if (event.getServer().getTickCount() % 100 == 31) for (ServerLevel l : event.getServer().getAllLevels()) govern(l);
        if (event.getServer().getTickCount() % 100 == 61 && io.github.iixtapout.rebuildrome.core.RRConfig.ONLY_ROMAN_STYLES.get()
                && net.neoforged.fml.ModList.get().isLoaded("structurize")) onlyRoman(event.getServer());
        // while somebody is near, the whole building site stays loaded, however far he can see
        if (event.getServer().getTickCount() % 40 == 7)
            WORKS.values().forEach(w -> { if (w.watched() || w.foreign()) keepLoaded(w.survey.level, w.survey, 40); });
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        DRAFTS.clear();
        WORKS.clear();
        CityOrders.clear();
    }

    /** The build tool offers only the styles of the city; what colonies use already stays. Packs are read anew with every world. */
    private static void onlyRoman(net.minecraft.server.MinecraftServer server) {
        var names = new java.util.HashSet<>(CityCatalog.INSTANCE.packNames());
        if (names.isEmpty()) return;
        for (ServerLevel l : server.getAllLevels()) names.addAll(Integrations.colonies().stylePacks(l));
        int n = io.github.iixtapout.rebuildrome.integration.structurize.StructurizePacks.keepOnly(names);
        if (n > 0) RebuildRome.LOGGER.info("{} foreign building styles taken out of the build tool, left: {}", n, names);
    }

    /** Every five seconds: orders for the builders, the next ring when the city has risen, works interrupted by a restart. */
    private static void govern(ServerLevel level) {
        for (CityState.City c : List.copyOf(CityState.get(level).cities())) {
            if (c.opened < 0) continue;
            if (c.colony >= 0 && Integrations.colonies().colonies(level).stream().noneMatch(i -> i.id() == c.colony)) { c.colony = -1; c.opened = -1; CityState.get(level).setDirty(); continue; }
            if (c.working && !WORKS.containsKey(c)) carryOut(level, c, c.opened, c.wall);
            if (c.foreign()) continue;                                   // a king builds without builders (see CapitalWorks)
            CityOrders.update(level, c);
            if (!c.working && !squares(c, c.opened).isEmpty()) carryOut(level, c, c.opened, false);       // chosen or opened again by the player
            if (c.auto && !c.working && c.opened < CityMenu.allowed(level, c)) {
                carryOut(level, c, c.opened + 1, false);
                for (var p : level.players())
                    if (Integrations.colonies().isMember(level, c.colony, p))
                        p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("rebuildrome.city.next_ring", c.opened + 1).withStyle(net.minecraft.ChatFormatting.GOLD));
            }
        }
    }

    private static boolean advance(Draft d) {
        if (d.plan == null) {
            // the land is loaded in a widening square, so that the game does not stall
            if (d.age++ % 40 == 0) keepLoaded(d.level, d.survey, Math.min(d.age / 8 + 2, 40));
            if (!d.survey.loaded()) return d.age > 20 * 60 * (d.survey.w > 420 ? 15 : 5);
            var buildings = CityCatalog.INSTANCE.buildings();
            if (!d.survey.step(COLUMNS_PER_TICK) || !buildings.isDone()) return false;
            List<CityWish> wishes = CityCatalog.wishes(buildings.join(), 5, standing(d.level, d.colony), d.radius, d.people);
            int half = d.radius + AROUND;
            d.plan = CompletableFuture.supplyAsync(() -> CityPlanner.plan(d.survey.map(), half, half, wishes, new CityPlanner.Params(d.radius, true, true, d.variant, CityCatalog.INSTANCE.core(d.people))));
            return false;
        }
        if (!d.plan.isDone()) return false;
        CityState.City c = null;
        try {
            if (System.getProperty("rebuildrome.surveys") != null)
                d.survey.write(java.nio.file.Path.of(System.getProperty("rebuildrome.surveys"), d.groma.getX() + "_" + d.groma.getZ() + "_" + d.radius + ".survey"));
            CityPlan p = d.plan.join();
            if (p != null) {
                c = new CityState.City(d.groma, d.survey.x0, d.survey.z0, p);
                c.radius = d.radius;
                c.variant = d.variant;
                c.colony = d.colony;
                c.people = d.people;
                c.auto = !c.foreign();
                c.ground = d.survey.picture();
                CityState.get(d.level).put(c);
                RebuildRome.LOGGER.info("City plan at {}: {} sites, {} gates, {} insulae", d.groma, p.lots.size(), p.wall.gates().size(), p.insulae.size());
                if (!d.survey.foreign().isEmpty()) RebuildRome.LOGGER.info("Left alone as built already: {}", d.survey.foreign());
            }
        } catch (RuntimeException | java.io.IOException e) {
            RebuildRome.LOGGER.error("City planning failed", e);
        }
        d.done.accept(d, c);
        return true;
    }

    private static void keepLoaded(ServerLevel level, LandSurvey s, int ring) {
        int mx = (s.x0 + s.w / 2) >> 4, mz = (s.z0 + s.d / 2) >> 4;
        for (int cz = s.z0 >> 4; cz <= (s.z0 + s.d - 1) >> 4; cz++)
            for (int cx = s.x0 >> 4; cx <= (s.x0 + s.w - 1) >> 4; cx++) {
                if (Math.max(Math.abs(cx - mx), Math.abs(cz - mz)) > ring) continue;
                ChunkPos p = new ChunkPos(cx, cz);
                level.getChunkSource().addRegionTicket(TICKET, p, 1, p);
            }
    }

    /** Keeps the whole area of a city loaded for the next five seconds. */
    public static void keepLoaded(ServerLevel level, CityState.City c) { keepLoaded(level, c.x0, c.z0, c.plan.w, c.plan.d); }

    /** The same for any piece of land. */
    public static void keepLoaded(ServerLevel level, int x0, int z0, int w, int d) {
        for (int cz = z0 >> 4; cz <= (z0 + d - 1) >> 4; cz++)
            for (int cx = x0 >> 4; cx <= (x0 + w - 1) >> 4; cx++) {
                ChunkPos p = new ChunkPos(cx, cz);
                level.getChunkSource().addRegionTicket(TICKET, p, 1, p);
            }
    }

    /** What the colony has already: hut id → number, Roma buildings by path. */
    private static Map<String, Integer> standing(ServerLevel level, int colony) {
        Map<String, Integer> out = new HashMap<>();
        if (colony < 0) return out;
        for (var b : Integrations.colonies().buildings(level, colony)) out.merge(b.hut(), 1, Integer::sum);
        for (var s : io.github.iixtapout.rebuildrome.monument.MonumentState.get(level).built(colony)) out.merge(s.path().replaceAll("[1-5]$", ""), 1, Integer::sum);
        return out;
    }

    /** Lays out everything up to {@code tier}, and the wall if asked for; after what is under way at the moment. */
    public static CityWorks carryOut(ServerLevel level, CityState.City c, int tier, boolean wall) {
        c.opened = Math.max(c.opened, tier);
        c.wall |= wall;
        c.working = true;
        CityState.get(level).setDirty();
        if (WORKS.containsKey(c)) return WORKS.get(c);
        int upTo = c.opened;
        boolean walls = c.wall;
        List<BlockPos[]> sites = new ArrayList<>(sites(level, c.colony));
        for (int i = 0; i < c.plan.lots.size(); i++) {                   // buildings that are no huts, and those the builders are at
            if (c.lot(i) != CityState.Lot.BUILT && c.lot(i) != CityState.Lot.ORDERED) continue;
            var r = c.plan.lots.get(i).rect();
            sites.add(new BlockPos[]{new BlockPos(c.x0 + r.minX(), 0, c.z0 + r.minZ()), new BlockPos(c.x0 + r.maxX(), 0, c.z0 + r.maxZ())});
        }
        CityWorks w = new CityWorks(level, c, sites, upTo, walls, l -> {
            if (walls && !c.walled) {
                c.walled = true;
                CityWalls.register(l, c);
            }
            c.working = false;
            WORKS.remove(c);
            CityState.get(l).setDirty();
            if (c.opened > upTo || c.wall && !walls) carryOut(l, c, c.opened, c.wall);
        });
        WORKS.put(c, w);
        PlacementQueue.submit(level, w);
        return w;
    }

    /** Debug and tests: sets the finished buildings (or their first level) onto all lots up to {@code tier} at once. */
    public static int fill(ServerLevel level, CityState.City c, int tier, int buildingLevel) {
        Map<String, CityCatalog.Building> all = CityCatalog.INSTANCE.buildings().join();
        int n = 0;
        for (int i = 0; i < c.plan.lots.size(); i++) {
            var lot = c.plan.lots.get(i);
            CityCatalog.Building b = all.get(lot.wish().id());
            if (b == null || lot.opens() > tier || c.lot(i) == CityState.Lot.BUILT) continue;
            var job = building(level, c, i, b, buildingLevel);
            if (job == null) continue;
            PlacementQueue.submit(level, job);
            c.lots.put(i, CityState.Lot.BUILT);
            n++;
        }
        return n;
    }

    /** Sets a finished building onto its lot, at most of this level; null if there is no blueprint. */
    /** Plants that are green in every land, for the whole city. */
    public static PlacementQueue.Job evergreen(CityState.City c) { return new Evergreen(c); }

    public static PlacementQueue.Job building(ServerLevel level, CityState.City c, int i, CityCatalog.Building b, int buildingLevel) {
        String path = b.pack().path() + "/" + b.entry().path();
        int lv = buildingLevel;
        while (b.entry().leveled() && lv > 1 && !io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.exists(path + lv + ".blueprint")) lv--;
        var bp = io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator.load(path + (b.entry().leveled() ? lv : "") + ".blueprint");
        return bp.map(x -> PlacementQueue.blueprint(placement(level, c, i, b, x))).orElse(null);
    }

    /** Puts a blueprint onto its lot. */
    static io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.Placement placement(ServerLevel level, CityState.City c, int i, CityCatalog.Building b,
                                                                                               io.github.iixtapout.rebuildrome.settlement.build.Blueprint bp) {
        BlockPos at = anchor(c, i, b);
        var rot = net.minecraft.world.level.block.Rotation.values()[c.plan.lots.get(i).turns()];
        int[] a = io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.rotate(bp.anchor()[0], bp.anchor()[2], bp, rot);
        BlockPos corner = new BlockPos(at.getX() - a[0], at.getY() - bp.anchor()[1] + bp.groundLevel(), at.getZ() - a[1]);
        return io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer.prepare(level, bp, corner, rot);
    }

    /** Squares and gardens the works still have to lay out: lots of the rings up to {@code tier} nobody keeps free. */
    static List<Integer> squares(CityState.City c, int tier) {
        List<Integer> out = new ArrayList<>();
        if (!CityCatalog.INSTANCE.buildings().isDone()) return out;
        Map<String, CityCatalog.Building> all = CityCatalog.INSTANCE.buildings().join();
        for (int i = 0; i < c.plan.lots.size(); i++) {
            CityCatalog.Building b = all.get(c.plan.lots.get(i).wish().id());
            if (b != null && b.entry().laid() && c.lot(i) == CityState.Lot.OPEN && c.plan.lots.get(i).opens() <= tier) out.add(i);
        }
        return out;
    }

    /** World position of the anchor (hut block) of the building on a lot. */
    public static BlockPos anchor(CityState.City c, int i, CityCatalog.Building b) {
        var lot = c.plan.lots.get(i);
        int[] a = b.anchor(lot.turns());
        return new BlockPos(c.x0 + lot.rect().minX() + a[0], lot.level() + b.shape().lift(), c.z0 + lot.rect().minZ() + a[1]);
    }
}
