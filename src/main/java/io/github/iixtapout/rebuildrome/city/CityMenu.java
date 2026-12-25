package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.city.plan.CityWish;
import io.github.iixtapout.rebuildrome.city.plan.Lot;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** What the player sees and does at the groma: have the land surveyed, look at the plan, change it, accept it, build. */
public final class CityMenu {
    /** Radius of a small, middle and large city. */
    public static final int[] SIZES = {90, 120, 150};
    /** Stone bricks for a block of curtain, a tower and a gatehouse. */
    private static final int BRICKS_WALL = 3, BRICKS_TOWER = 60, BRICKS_GATE = 150;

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

    /** A proposal goes with its groma, an accepted city stays. */
    static void gromaGone(ServerLevel level, BlockPos groma) {
        CityState st = CityState.get(level);
        CityState.City c = st.at(groma);
        if (c != null && c.opened < 0) st.remove(c);
    }

    // ------------------------------------------------------------------ orders of the player

    /**
     * {@code propose <size 0–2> <variant>}, {@code accept}, {@code next} (opens the next ring), {@code wall}, {@code auto}, {@code grow},
     * {@code lot <n> close|open|build|swap}, {@code refresh}
     */
    static void run(ServerPlayer p, BlockPos groma, String command) {
        ServerLevel level = p.serverLevel();
        if (!level.isLoaded(groma) || p.distanceToSqr(groma.getCenter()) > 300 * 300) return;
        String[] a = command.split(" ");
        CityState.City c = city(level, groma);
        try {
            switch (a[0]) {
                case "propose" -> {
                    if (c != null && c.opened >= 0) return;
                    if (io.github.iixtapout.rebuildrome.rome.RomeService.tooNear(level, groma)) { io.github.iixtapout.rebuildrome.rome.RomeService.refuse(p); return; }
                    int size = SIZES[Math.clamp(Integer.parseInt(a[1]), 0, 2)];
                    int colony = Integrations.colonies().colonyAt(level, groma).map(ColonyAccess.ColonyInfo::id).orElse(-1);
                    CityService.propose(level, groma, size, Math.max(0, Integer.parseInt(a[2])), colony, (d, made) -> {
                        ServerPlayer q = level.getServer().getPlayerList().getPlayer(p.getUUID());
                        if (q == null) return;
                        if (made == null) q.sendSystemMessage(Component.translatable("rebuildrome.city.no_room").withStyle(ChatFormatting.RED));
                        else sendSheet(q, groma, made);
                        send(q, groma, made, false);
                    });
                    c = null;
                }
                case "accept" -> { if (c != null && c.opened < 0) accept(p, c); }
                case "next" -> { if (c != null && c.opened >= 0 && !c.working && c.opened < allowed(level, c)) CityService.carryOut(level, c, c.opened + 1, false); }
                case "wall" -> { if (c != null && c.opened >= 0 && !c.working && !c.wall) wall(p, c); }
                case "auto" -> { if (c != null) { c.auto = !c.auto; CityState.get(level).setDirty(); } }
                case "grow" -> { if (c != null) { c.grow = !c.grow; CityState.get(level).setDirty(); } }
                case "lot" -> { if (c != null) lot(p, c, Integer.parseInt(a[1]), a[2]); }
                default -> { }
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            return;
        }
        send(p, groma, c, false);
    }

    /** Rings open with the city's tier; the first two at once, so that the start is no trickle. */
    static int allowed(ServerLevel level, CityState.City c) { return Math.max(0, c.colony < 0 ? 0 : EmpireState.get(level).tierOrder(c.colony)); }

    /** The proposal becomes the city: founds the colony if there is none, claims the ground and lays out the first ring. */
    public static void accept(ServerPlayer p, CityState.City c) {
        ServerLevel level = p.serverLevel();
        ColonyAccess colonies = Integrations.colonies();
        int id = colonies.colonyAt(level, c.groma).map(ColonyAccess.ColonyInfo::id).orElse(-1);
        if (id >= 0 && !colonies.isMember(level, id, p)) { p.sendSystemMessage(Component.translatable("rebuildrome.city.not_yours").withStyle(ChatFormatting.RED)); return; }
        if (CityState.get(level).of(id) != null) { p.sendSystemMessage(Component.translatable("rebuildrome.city.has_plan").withStyle(ChatFormatting.RED)); return; }
        if (id < 0 && hall(c) < 0) { p.sendSystemMessage(Component.translatable("rebuildrome.city.no_hall").withStyle(ChatFormatting.RED)); return; }
        if (id < 0) id = found(p, c);
        if (id < 0) { p.sendSystemMessage(Component.translatable("rebuildrome.city.no_colony").withStyle(ChatFormatting.RED)); return; }
        c.colony = id;
        colonies.claim(level, id, new BlockPos(c.x0 + c.plan.cx, c.groma.getY(), c.z0 + c.plan.cz), reach(c.plan) / 16 + 1);
        CityService.carryOut(level, c, 0, false);                        // (from here on it counts as the city of the colony)
        io.github.iixtapout.rebuildrome.road.RoadService.throughGates(level, c);
        p.sendSystemMessage(Component.translatable("rebuildrome.city.accepted").withStyle(ChatFormatting.GOLD));
    }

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

    /** The lot of the town hall, −1 if the ground left no room for one: then no colony can be founded here. */
    static int hall(CityState.City c) {
        var all = CityCatalog.INSTANCE.buildings().join();
        for (int i = 0; i < c.plan.lots.size(); i++) {
            var b = all.get(c.plan.lots.get(i).wish().id());
            if (b != null && "minecolonies:blockhuttownhall".equals(b.shape().hut())) return i;
        }
        return -1;
    }

    /** No colony yet: the town hall of the plan founds it. */
    private static int found(ServerPlayer p, CityState.City c) {
        Map<String, CityCatalog.Building> all = CityCatalog.INSTANCE.buildings().join();
        for (int i = 0; i < c.plan.lots.size(); i++) {
            CityCatalog.Building b = all.get(c.plan.lots.get(i).wish().id());
            if (b == null || !"minecolonies:blockhuttownhall".equals(b.shape().hut())) continue;
            BlockPos at = CityService.anchor(c, i, b);
            int id = Integrations.colonies().found(p.serverLevel(), at, p, Component.translatable("rebuildrome.city.name", p.getGameProfile().getName()).getString(),
                    b.pack().name(), b.entry().firstLevel(), c.plan.lots.get(i).turns());
            if (id >= 0) c.lots.put(i, CityState.Lot.WAITING);
            return id;
        }
        return -1;
    }

    static int bricks(CityState.City c) {
        WallPlan w = c.plan.wall;
        return w.curtains().stream().mapToInt(WallPlan.Curtain::length).sum() * BRICKS_WALL + w.towers().size() * BRICKS_TOWER + w.gates().size() * BRICKS_GATE;
    }

    private static int bricksThere(ServerLevel level, int colony) {
        return Integrations.colonies().countInStorage(level, colony, Items.STONE_BRICKS)
                + (int) Math.floor(IndustryState.get(level).of(colony).goods.getOrDefault("minecraft:stone_bricks", 0.0));
    }

    /** The wall is raised by the mod itself, paid in stone bricks from the storehouse and the warehouse. */
    private static void wall(ServerPlayer p, CityState.City c) {
        ServerLevel level = p.serverLevel();
        int need = bricks(c);
        if (!p.isCreative()) {
            if (bricksThere(level, c.colony) < need) { p.sendSystemMessage(Component.translatable("rebuildrome.city.no_bricks", need).withStyle(ChatFormatting.RED)); return; }
            var goods = IndustryState.get(level).of(c.colony).goods;
            int store = (int) Math.min(need, Math.floor(goods.getOrDefault("minecraft:stone_bricks", 0.0)));
            if (store > 0) { goods.merge("minecraft:stone_bricks", (double) -store, Double::sum); IndustryState.get(level).setDirty(); }
            Integrations.colonies().takeFromStorage(level, c.colony, Items.STONE_BRICKS, need - store);
        }
        CityService.carryOut(level, c, c.opened, true);
        p.sendSystemMessage(Component.translatable("rebuildrome.city.wall_begun").withStyle(ChatFormatting.GOLD));
    }

    private static void lot(ServerPlayer p, CityState.City c, int i, String what) {
        if (i < 0 || i >= c.plan.lots.size()) return;
        ServerLevel level = p.serverLevel();
        CityState.Lot now = c.lot(i);
        switch (what) {
            case "close" -> { if (now == CityState.Lot.OPEN) c.lots.put(i, CityState.Lot.CLOSED); }
            case "open" -> { if (now == CityState.Lot.CLOSED) c.lots.put(i, CityState.Lot.OPEN); }
            case "swap" -> { if (now == CityState.Lot.OPEN || now == CityState.Lot.CLOSED) swap(level, c, i); }
            case "build" -> {
                if (now != CityState.Lot.OPEN || c.colony < 0 || c.opened < 0) return;
                if (c.plan.lots.get(i).opens() > c.opened) { p.sendSystemMessage(Component.translatable("rebuildrome.city.later").withStyle(ChatFormatting.GRAY)); return; }
                var r = CityOrders.order(level, c, i, p);
                if (r != ColonyAccess.Order.ORDERED) p.sendSystemMessage(Component.translatable("rebuildrome.city.order." + r.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.RED));
            }
            default -> { }
        }
        CityState.get(level).setDirty();
    }

    /** Next building that fits this lot: same way to the street, no larger, at most as many as the list allows or already spare. */
    private static void swap(ServerLevel level, CityState.City c, int i) {
        Lot l = c.plan.lots.get(i);
        if (i == 0) return;                                              // the forum stays
        var all = new ArrayList<>(CityCatalog.INSTANCE.buildings().join().values());
        int front = l.side() % 2 == 0 ? l.site().sizeX() : l.site().sizeZ(), depth = l.side() % 2 == 0 ? l.site().sizeZ() : l.site().sizeX(), at = 0;
        for (int k = 0; k < all.size(); k++) if (all.get(k).entry().id().equals(l.wish().id())) at = k;
        for (int n = 1; n < all.size(); n++) {
            CityCatalog.Building b = all.get((at + n) % all.size());
            CityWish w = CityCatalog.wish(b, l.wish().tier());
            if (w.site() == CityWish.Site.FORUM || w.site().outside() != l.wish().site().outside()) continue;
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

    /** Level of the building on every lot, 0 = none or it has no levels; plus {@link #RISING} while the builders raise it. */
    private static int[] levels(ServerLevel level, CityState.City c) {
        int[] out = new int[c.plan.lots.size()];
        if (c.colony < 0 || c.foreign() || !CityCatalog.INSTANCE.buildings().isDone()) return out;
        Map<BlockPos, Integer> at = new java.util.HashMap<>();
        for (var h : Integrations.colonies().buildings(level, c.colony)) at.put(h.pos(), h.level());
        for (var e : io.github.iixtapout.rebuildrome.monument.HouseState.get(level).of(c.colony)) at.put(e.pos(), e.level());
        var orders = new java.util.HashSet<BlockPos>();
        for (var o : Integrations.colonies().structureOrders(level, c.colony)) orders.add(o.pos());
        var all = CityCatalog.INSTANCE.buildings().join();
        for (int i = 0; i < out.length; i++) {
            CityCatalog.Building b = all.get(c.plan.lots.get(i).wish().id());
            if (b == null || !b.entry().leveled()) continue;
            BlockPos p = CityService.anchor(c, i, b);
            int l = at.getOrDefault(p, 0);
            out[i] = l == 0 ? 0 : l + (orders.contains(p) ? RISING : 0);
        }
        return out;
    }

    public static final int RISING = 16;

    static void send(ServerPlayer p, BlockPos groma, CityState.City c, boolean open) {
        ServerLevel level = p.serverLevel();
        CompoundTag t = new CompoundTag();
        t.putLong("groma", groma.asLong());
        t.putBoolean("open", open);
        CityService.Draft d = CityService.draft(groma);
        t.putString("state", d != null ? "survey" : c == null ? "none" : c.opened < 0 ? "proposal" : "accepted");
        if (d != null) t.putDouble("progress", d.progress());
        if (c != null) {
            t.putInt("radius", c.radius);
            t.putInt("variant", c.variant);
            t.putInt("opened", c.opened);
            t.putInt("allowed", allowed(level, c));
            t.putBoolean("wall", c.wall);
            t.putBoolean("auto", c.auto);
            t.putBoolean("grow", c.grow);
            t.putInt("bricks", bricks(c));
            t.putInt("bricksThere", c.colony < 0 ? 0 : p.isCreative() ? 999999 : bricksThere(level, c.colony));
            CityWorks w = CityService.works(c);
            t.putDouble("works", w != null ? w.progress() : c.working ? 0 : -1);
            int[] state = new int[c.plan.lots.size()];
            ListTag names = new ListTag();
            for (int i = 0; i < state.length; i++) {
                state[i] = c.lot(i).ordinal();
                names.add(net.minecraft.nbt.StringTag.valueOf(CityOrders.name(c.plan.lots.get(i).wish())));
            }
            t.putIntArray("lots", state);
            t.putIntArray("levels", levels(level, c));
            t.put("names", names);
        }
        PacketDistributor.sendToPlayer(p, new CityNetwork.Menu(t));
    }
}
