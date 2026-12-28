package io.github.iixtapout.rebuildrome.sea;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.mare.MareWorld;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.travel.CarriageService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Travelling by ship: what the harbour's bell tells, the fare, going aboard, going ashore, and the short way for those who have no time. */
public final class ShipPassage {
    private ShipPassage() {}

    /** Where he wants to go ashore. */
    private record Ticket(int ship, String goal) {}
    private record Trip(ServerPlayer p, String goal, int at) {}

    private static final Map<UUID, Ticket> TICKETS = new HashMap<>();
    private static final List<Trip> TRIPS = new ArrayList<>();
    /** Ships whose arrival has been rung in. */
    private static final Set<Integer> RUNG = new HashSet<>();
    private static final TicketType<ChunkPos> WAY = TicketType.create("rebuildrome_passage", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final int DARK = 28, LATEST = 2400, AROUND = 4;

    static void clear() { TICKETS.clear(); TRIPS.clear(); RUNG.clear(); }

    // ------------------------------------------------------------------ places

    /** Name of a place one can go to: {@code port:ostia}, {@code jetty:12}. */
    static String key(Seaways.Call c) { return c.kind() + ":" + c.place(); }

    static boolean goal(Seaways.Call c) { return !c.kind().equals("road"); }

    private static String town(String key) { return key.startsWith("port:") ? key.substring(5) : Seaways.jetties().get(Integer.parseInt(key.substring(6))).town(); }

    static MutableComponent name(String key) {
        String id = town(key);
        return Component.literal(MareWorld.places().stream().filter(p -> p.id().equals(id)).map(MareWorld.Place::name).findFirst().orElse(id));
    }

    private static double[] middle(String key) {
        if (key.startsWith("port:")) { Seaways.Harbour h = Seaways.harbour(key.substring(5)); return new double[]{h.bell()[0] + 0.5, h.bell()[1] + 0.5}; }
        Seaways.Jetty j = Seaways.jetties().get(Integer.parseInt(key.substring(6)));
        return new double[]{j.x(), j.z()};
    }

    public static int fare(String from, String to) {
        double[] a = middle(from), b = middle(to);
        return Math.max(1, (int) Math.round((2 + Math.hypot(a[0] - b[0], a[1] - b[1]) / 700) * RRConfig.PRICE_FACTOR.get()));
    }

    /** Where one steps from a ship that lies at a quay or a jetty. */
    static BlockPos ashore(ShipEntity s) {
        if (!(s.level() instanceof ServerLevel level)) return null;
        Seaways.Call c = s.call();
        if (c == null || !goal(c)) return null;
        if (c.kind().equals("jetty")) return landing(level, key(c));
        Seaways.Harbour h = Seaways.harbour(c.place());
        double out = (s.getX() - h.x() - 0.5) * h.fx() + (s.getZ() - h.z() - 0.5) * h.fz();
        int across = h.id().equals("karthago") ? 12 * c.side() : 0;
        for (int k = 0; k < 14; k++) {                                                          // the pier may end before the middle of the ship
            int q = (int) Math.round(out) - k, x = h.x() + across * h.fz() + q * h.fx(), z = h.z() - across * h.fx() + q * h.fz();
            BlockPos p = ShipService.footing(level, x, z);
            if (p != null) return p;
        }
        return landing(level, key(c));
    }

    /** The land that has to be there before somebody can be put ashore: the pier or jetty, or the meadow behind a harbour that has not been built yet. */
    private static ChunkPos land(ServerLevel level, String key) {
        double[] m = middle(key);
        Seaways.Harbour h = key.startsWith("port:") ? Seaways.harbour(key.substring(5)) : null;
        if (h == null || ShipService.stands(level, h.id())) return ShipService.chunk(m[0], m[1]);
        int[] b = beach(h);
        return ShipService.chunk(b[0], b[1]);
    }

    /** Beside the building site of a harbour, near the sea: the first dry place on the drawn map (behind it lies the city). */
    private static int[] beach(Seaways.Harbour h) {
        for (int out = 40; out >= -80; out -= 10) for (int side = -1; side <= 1; side += 2) {
            int x = h.x() + h.fx() * out - h.fz() * side * 84, z = h.z() + h.fz() * out + h.fx() * side * 84;
            double g = MareWorld.map().ground(x, z);
            if (g >= 64 && g < 74) return new int[]{x, z};
        }
        return new int[]{h.x() - h.fx() * 84, h.z() - h.fz() * 84};
    }

    /** Where a traveller stands who arrives at this place without his ship. */
    private static BlockPos landing(ServerLevel level, String key) {
        double[] m = middle(key);
        if (key.startsWith("jetty:")) {
            Seaways.Jetty j = Seaways.jetties().get(Integer.parseInt(key.substring(6)));
            for (double k = j.length() - 2; k > -8; k--) {
                BlockPos p = ShipService.footing(level, (int) Math.floor(j.x() + j.dx() * k), (int) Math.floor(j.z() + j.dz() * k));
                if (p != null && p.getY() < 76) return p;
            }
            return Duty.surface(level, (int) (j.x() - j.dx() * 5), (int) (j.z() - j.dz() * 5));
        }
        Seaways.Harbour h = Seaways.harbour(key.substring(5));
        if (ShipService.stands(level, h.id())) {
            BlockPos p = ShipService.footing(level, h.bell()[0] + 3 * h.fx(), h.bell()[1] + 3 * h.fz());
            if (p != null) return p;
        }
        int[] b = beach(h);
        for (int r = 0; r < 24; r += 4) for (int e = 0; e < 4; e++) {
            BlockPos p = ShipService.footing(level, b[0] + (e == 0 ? r : e == 1 ? -r : 0), b[1] + (e == 2 ? r : e == 3 ? -r : 0));
            if (p != null) return p;
        }
        return Duty.surface(level, b[0], b[1]);
    }

    // ------------------------------------------------------------------ the page

    /** One line of the list: where to, with which ship, how long till she comes or leaves, how long the way takes. */
    private record Line(String goal, int ship, String kind, boolean here, int until, int way) {}

    private static List<Line> lines(ServerLevel level, String from) {
        long time = level.getGameTime();
        Map<String, Line> best = new LinkedHashMap<>();
        for (Seaways.Track t : Seaways.tracks()) for (Seaways.Call c : t.calls) {
            if (!goal(c) || !key(c).equals(from)) continue;
            for (int k = 0; k < t.ships.length; k++) {
                double h = t.hour(k, time);
                boolean here = h >= c.from() && h < c.to() - 100;
                int until = (int) (here ? c.to() - h : (c.from() - h + 2.0 * t.period()) % t.period());
                for (Seaways.Call to : t.calls) {
                    if (!goal(to) || key(to).equals(from)) continue;
                    int way = Math.floorMod(to.from() - c.to(), t.period());
                    Line l = new Line(key(to), t.index * 100 + k, t.hull.name(), here, until, way), old = best.get(l.goal);
                    if (old == null || score(l) < score(old)) best.put(l.goal, l);
                }
            }
        }
        return best.values().stream().sorted(Comparator.comparingInt((Line l) -> l.here ? 0 : 1).thenComparingInt(l -> l.way)).limit(6).toList();
    }

    /** What is there sooner; a ship that lies at the quay counts as no waiting at all. */
    private static int score(Line l) { return (l.here ? 0 : l.until) + l.way; }

    private static boolean page(ServerPlayer p, String from) {
        ServerLevel level = p.server.overworld();
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (Line n : lines(level, from)) {
            CompoundTag c = new CompoundTag();
            c.putString("goal", n.goal);
            c.putString("name", Component.Serializer.toJson(name(n.goal), level.registryAccess()));
            c.putInt("ship", n.ship);
            c.putString("kind", n.kind);
            c.putBoolean("here", n.here);
            c.putInt("wait", n.until / 20);
            c.putInt("way", n.way / 20);
            c.putInt("fare", fare(from, n.goal));
            l.add(c);
        }
        t.put("lines", l);
        t.putString("from", from);
        t.putString("name", Component.Serializer.toJson(name(from), level.registryAccess()));
        t.putInt("men", CarriageService.company(p).size());
        t.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        return RomeNetwork.page(p, "harbour", t);
    }

    /** The page of a harbour as its bell shows it. */
    public static boolean bell(ServerPlayer p, String harbour) { return page(p, "port:" + harbour); }

    /** Somebody has clicked at a ship. */
    public static void open(ServerPlayer p, ShipEntity s) {
        if (p.getVehicle() == s) { aboard(p, s); return; }
        Seaways.Call c = s.call();
        if (c != null && goal(c)) page(p, key(c));
        else if (s.track() == null) Seaways.harbours().stream().min(Comparator.comparingDouble(h -> Math.hypot(h.x() - s.getX(), h.z() - s.getZ()))).ifPresent(h -> page(p, "port:" + h.id()));
        else p.displayClientMessage(t("passing").withStyle(ChatFormatting.YELLOW), true);
    }

    private static void aboard(ServerPlayer p, ShipEntity s) {
        Ticket k = TICKETS.get(p.getUUID());
        if (k == null || s.track() == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("name", Component.Serializer.toJson(name(k.goal), p.server.registryAccess()));
        t.putString("kind", s.hull().name());
        t.putBoolean("docked", s.docked());
        double h = s.track().hour(s.number(), p.server.overworld().getGameTime());
        int left = s.track().calls.stream().filter(c -> goal(c) && key(c).equals(k.goal)).mapToInt(c -> (int) ((c.from() - h + 2.0 * s.track().period()) % s.track().period())).min().orElse(0);
        t.putInt("way", left / 20);
        RomeNetwork.page(p, "aboard", t);
    }

    /** The bell on the pier. */
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(p.level() instanceof ServerLevel level) || !level.getBlockState(e.getPos()).is(Blocks.BELL) || !ShipService.on(level)) return;
        for (Seaways.Harbour h : Seaways.harbours()) {
            int across = h.id().equals("karthago") ? 24 : 0;                                      // there are two piers with a bell each
            boolean hit = Math.abs(e.getPos().getX() - h.bell()[0]) + Math.abs(e.getPos().getZ() - h.bell()[1]) <= 3;
            if (!hit && across > 0) hit = Math.abs(e.getPos().getX() - (h.bell()[0] - across * h.fz())) + Math.abs(e.getPos().getZ() - (h.bell()[1] + across * h.fx())) <= 3;
            if (hit) { page(p, "port:" + h.id()); return; }
        }
    }

    // ------------------------------------------------------------------ what he answers

    /** {@code sail board <ship> <goal>}, {@code sail skip <from> <goal>}, {@code sail skip} (on board), {@code sail ashore}, {@code sail overboard}. */
    public static boolean act(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        if (p.level() != level || !ShipService.on(level)) return false;
        return switch (a[1]) {
            case "board" -> board(p, Integer.parseInt(a[2]), a[3]);
            case "skip" -> a.length > 3 ? skip(p, a[2], a[3], true) : TICKETS.containsKey(p.getUUID()) && skip(p, null, TICKETS.get(p.getUUID()).goal, false);
            case "ashore" -> p.getVehicle() instanceof ShipEntity s && s.docked() && leave(p, s);
            case "overboard" -> p.getVehicle() instanceof ShipEntity s && overboard(p, s);
            default -> false;
        };
    }

    private static boolean pay(ServerPlayer p, int fare) {
        if (p.getAbilities().instabuild) return true;
        if (p.getInventory().countItem(RRRegistries.DENARIUS.get()) < fare) return no(p, "poor");
        p.getInventory().clearOrCountMatchingItems(s -> s.is(RRRegistries.DENARIUS.get()), fare, p.inventoryMenu.getCraftSlots());
        return true;
    }

    private static boolean board(ServerPlayer p, int id, String goal) {
        ShipEntity s = ShipService.live().stream().filter(x -> x.track() != null && x.track().index * 100 + x.number() == id && !x.isRemoved()).findFirst().orElse(null);
        Seaways.Call c = s == null ? null : s.call();
        if (c == null || !s.docked()) return no(p, "gone");
        if (Math.hypot(s.getX() - p.getX(), s.getZ() - p.getZ()) > s.hull().length() / 2 + 34) return no(p, "far");
        if (s.track().calls.stream().noneMatch(q -> goal(q) && key(q).equals(goal)) || key(c).equals(goal)) return false;
        if (s.getPassengers().size() >= s.hull().seats().length) return no(p, "full");
        if (!pay(p, fare(key(c), goal))) return false;
        p.stopRiding();
        TICKETS.put(p.getUUID(), new Ticket(id, goal));
        if (!p.startRiding(s, true)) { TICKETS.remove(p.getUUID()); return false; }
        if (goal.startsWith("port:")) build(p.server.overworld(), goal.substring(5));
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOOD_STEP, SoundSource.NEUTRAL, 1, 0.8f);
        p.sendSystemMessage(t("aboard", name(goal)).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** The harbour he sails to is built while he is under way, if it does not stand yet. */
    private static void build(ServerLevel level, String town) {
        if (ShipService.stands(level, town)) return;
        CapitalState.Capital c = ShipService.capital(level, town);
        if (c != null && c.phase == CapitalState.Phase.SITE && !c.site.equals(BlockPos.ZERO)) CapitalService.found(level, c.id, c.site);
    }

    /** @param paid whether he has to pay for it (who is on board has done so) */
    private static boolean skip(ServerPlayer p, String from, String goal, boolean pays) {
        ServerLevel level = p.server.overworld();
        if (from != null) {
            double[] m = middle(from);
            if (Math.hypot(m[0] - p.getX(), m[1] - p.getZ()) > 70 || lines(level, from).stream().noneMatch(l -> l.goal.equals(goal))) return no(p, "far");
        }
        if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 160) return no(p, "fight");
        if (pays && !pay(p, fare(from, goal))) return false;
        depart(p, goal);
        return true;
    }

    /** The curtain falls; he goes ashore as soon as the land over there is ready. */
    private static void depart(ServerPlayer p, String goal) {
        ServerLevel level = p.server.overworld();
        if (TICKETS.containsKey(p.getUUID())) TICKETS.remove(p.getUUID());
        if (p.getVehicle() instanceof ShipEntity) p.stopRiding();
        ChunkPos at = land(level, goal);
        level.getChunkSource().addRegionTicket(WAY, at, AROUND, at);
        CompoundTag t = new CompoundTag();
        t.putString("to", Component.Serializer.toJson(name(goal), level.registryAccess()));
        t.putBoolean("sea", true);
        RomeNetwork.page(p, "ride", t);
        TRIPS.removeIf(x -> x.p == p);
        TRIPS.add(new Trip(p, goal, p.server.getTickCount() + DARK));
    }

    private static boolean leave(ServerPlayer p, ShipEntity s) {
        BlockPos to = ashore(s);
        TICKETS.remove(p.getUUID());
        p.stopRiding();
        if (to != null) p.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
        return true;
    }

    private static boolean overboard(ServerPlayer p, ShipEntity s) {
        TICKETS.remove(p.getUUID());
        p.stopRiding();
        var q = s.place(s.hull().beam() / 2 + 1.6, 0.2, 0, s.getYRot());
        p.teleportTo(q.x, q.y, q.z);
        return true;
    }

    private static boolean no(ServerPlayer p, String why) { p.displayClientMessage(t(why).withStyle(ChatFormatting.RED), true); return false; }

    // ------------------------------------------------------------------ under way

    /** Once a second. */
    static void watch(ServerLevel level) {
        int now = level.getServer().getTickCount();
        for (Iterator<Trip> it = TRIPS.iterator(); it.hasNext(); ) {
            Trip t = it.next();
            boolean gone = t.p.hasDisconnected() || !t.p.isAlive();
            t.p.invulnerableTime = 30;
            ChunkPos land = land(level, t.goal);
            if (!gone && (now < t.at || now < t.at + LATEST && !level.isPositionEntityTicking(land.getMiddleBlockPosition(64)))) {
                level.getChunkSource().addRegionTicket(WAY, land, AROUND, land);
                continue;
            }
            it.remove();
            if (gone) continue;
            CarriageService.bring(t.p, landing(level, t.goal), t.p.getYRot());
            RomeNetwork.page(t.p, "arrived", new CompoundTag());
            RebuildRome.LOGGER.info("[Ships] {} has landed in {}", t.p.getGameProfile().getName(), t.goal);
        }
        for (Iterator<Map.Entry<UUID, Ticket>> it = TICKETS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null || !(p.getVehicle() instanceof ShipEntity s) || s.track() == null) { it.remove(); continue; }
            Seaways.Call c = s.call();
            String goal = e.getValue().goal;
            if (c != null && goal(c) && key(c).equals(goal) && Math.abs(s.now().speed()) < 0.02) {
                it.remove();
                leave(p, s);
                p.sendSystemMessage(t("arrived", name(goal)).withStyle(ChatFormatting.GOLD));
            } else if (goal.startsWith("port:") && !ShipService.stands(level, goal.substring(5))) {
                double[] m = middle(goal);
                if (Math.hypot(m[0] - s.getX(), m[1] - s.getZ()) > 260) continue;
                it.remove();                                                                    // no harbour yet: a boat takes him to the beach
                depart(p, goal);
                p.sendSystemMessage(t("beach", name(goal)).withStyle(ChatFormatting.GOLD));
            }
        }
        Set<Integer> here = new HashSet<>();
        for (ShipEntity s : ShipService.live()) {                                                // a bell for every great ship that comes in
            Seaways.Call c = s.call();
            if (c == null || !c.kind().equals("port")) continue;
            int id = s.track().index * 100 + s.number();
            here.add(id);
            if (!RUNG.contains(id) && s.tickCount > 100) {
                Seaways.Harbour h = Seaways.harbour(c.place());
                level.playSound(null, new BlockPos(h.bell()[0], 67, h.bell()[1]), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.2f, 1);
            }
        }
        RUNG.clear();
        RUNG.addAll(here);
    }

    /** Nobody falls off by accident: at sea one stays on board until one has said otherwise on the page. */
    public static void onMount(EntityMountEvent e) {
        if (!e.isDismounting() || !(e.getEntityBeingMounted() instanceof ShipEntity s) || !(e.getEntityMounting() instanceof ServerPlayer p) || s.isRemoved() || !p.isAlive() || p.hasDisconnected()) return;
        if (!TICKETS.containsKey(p.getUUID())) return;
        if (s.docked()) { TICKETS.remove(p.getUUID()); return; }
        e.setCanceled(true);
        p.displayClientMessage(t("stay").withStyle(ChatFormatting.YELLOW), true);
    }

    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Ticket k = TICKETS.remove(p.getUUID());
        if (k == null) return;
        ShipService.State s = ShipService.State.get(p.server.overworld());
        s.aboard.put(p.getUUID(), k.goal);
        s.setDirty();
    }

    public static void onJoin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !MareWorld.is(p.server.overworld())) return;
        ShipService.State s = ShipService.State.get(p.server.overworld());
        String goal = s.aboard.remove(p.getUUID());
        if (goal == null) return;
        s.setDirty();
        depart(p, goal);
        p.sendSystemMessage(t("meanwhile", name(goal)).withStyle(ChatFormatting.GOLD));
    }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.ship." + key, args); }
}
