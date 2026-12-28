package io.github.iixtapout.rebuildrome.rome.travel;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Travelling between Rome and one's own cities (docs/systeme/reisewagen.md). A wagon waits at every gate of Rome and near the middle of every city of a player; for a
 * fare it takes him, his mount and the soldiers that follow him to the other place.
 */
public final class CarriageService {
    private CarriageService() {}

    public static final int ROME = -1;
    /** Room for a wagon with its horses: so long and so wide, on level ground under the open sky. */
    private static final int LONG = 4, WIDE = 1, EVERY = 100, NEAR = 72;
    static final int MEN = 16, DARK = 28, LATEST = 600;
    /** Chunks made ready around the place of arrival. */
    private static final int AROUND = 4;

    /** Where a wagon is wanted: a gate of Rome, or a colony (then {@code gate} is 0). */
    private record Spot(int place, int gate) {}
    /** Its place by the road; the horses look along {@code (dx, dz)}. */
    private record Stand(BlockPos at, int dx, int dz) { float yaw() { return (float) Math.toDegrees(Math.atan2(-dx, dz)); } }

    private static final Map<Spot, Stand> STANDS = new HashMap<>();
    /** Spots without room for a wagon are looked at again after a while. */
    private static final Map<Spot, Integer> NOWHERE = new HashMap<>();
    private static final String TOLD = "rebuildrome.travel.told";
    /** Under way: he arrives at tick {@code at}, or as soon after it as the land around {@code land} is there. */
    private record Trip(ServerPlayer p, Spot to, int at, ChunkPos land) {}
    private static final List<Trip> TRIPS = new ArrayList<>();

    public static boolean on(ServerLevel level) { return RRConfig.ROME_CARRIAGE.get() && CapitalService.rome(level) != null; }

    // ------------------------------------------------------------------ where they wait

    private static Optional<ColonyAccess.ColonyInfo> colony(ServerLevel level, int id) { return Integrations.colonies().colonies(level).stream().filter(c -> c.id() == id).findFirst(); }

    /** Level ground, free above, for a wagon that looks along {@code (dx, dz)}; middle of it, or null. */
    private static BlockPos room(ServerLevel level, int x, int z, int dx, int dz) {
        BlockPos mid = Duty.surface(level, x, z);
        for (int a = -LONG; a <= LONG; a++) for (int b = -WIDE; b <= WIDE; b++) {
            BlockPos p = mid.offset(dx * a - dz * b, 0, dz * a + dx * b);
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP) || !level.getFluidState(p).isEmpty()) return null;
            for (int y = 0; y < 4; y++) {
                var s = level.getBlockState(p.above(y));
                if (!s.isAir() && !(y == 0 && s.getCollisionShape(level, p).isEmpty() && s.canBeReplaced())) return null;
            }
        }
        return mid;
    }

    private static List<WallPlan.Gate> gates(ServerLevel level) {
        CityState.City c = rome(level);
        return c == null || c.plan.wall == null ? List.of() : c.plan.wall.gates();
    }

    private static CityState.City rome(ServerLevel level) {
        CapitalState.Capital r = CapitalService.rome(level);
        return r == null || r.settlement == null ? null : CityState.get(level).of(r.settlement);
    }

    /** All spots of a place, the one nearest to {@code from} first. */
    private static List<Spot> spots(ServerLevel level, int place, BlockPos from) {
        if (place != ROME) return List.of(new Spot(place, 0));
        List<Spot> out = new ArrayList<>();
        for (int k = 0; k < gates(level).size(); k++) out.add(new Spot(ROME, k));
        if (from != null) out.sort(Comparator.comparingDouble(s -> { BlockPos p = about(level, s); return Math.hypot(p.getX() - from.getX(), p.getZ() - from.getZ()); }));
        return out;
    }

    /** The gate or the middle of the colony; null if the place is gone. */
    private static BlockPos about(ServerLevel level, Spot s) {
        if (s.place != ROME) return colony(level, s.place).map(ColonyAccess.ColonyInfo::center).orElse(null);
        CityState.City c = rome(level);
        if (c == null || c.plan.wall == null || s.gate >= c.plan.wall.gates().size()) return null;
        WallPlan.Gate g = c.plan.wall.gates().get(s.gate);
        return new BlockPos(c.x0 + g.x(), g.level(), c.z0 + g.z());
    }

    /** The known stand of a spot, or one looked for now; null if there is no room (or the land is not loaded). */
    private static Stand stand(ServerLevel level, Spot spot) {
        Stand s = known(level, spot);
        if (s == null && (s = find(level, spot)) != null) STANDS.put(spot, s);
        return s;
    }

    /** The town hall may have moved since. */
    private static Stand known(ServerLevel level, Spot spot) {
        Stand s = STANDS.get(spot);
        BlockPos mid = s == null ? null : about(level, spot);
        if (mid != null && Math.hypot(s.at.getX() - mid.getX(), s.at.getZ() - mid.getZ()) < 90) return s;
        STANDS.remove(spot);
        return null;
    }

    private static Stand find(ServerLevel level, Spot s) {
        BlockPos mid = about(level, s);
        if (mid == null) return null;
        if (s.place == ROME) {                                                                  // beside the road, outside the gate or just inside it
            int side = gates(level).get(s.gate).side(), dx = side == 1 ? 1 : side == 3 ? -1 : 0, dz = side == 2 ? 1 : side == 0 ? -1 : 0;
            for (int out : new int[]{10, 14, 18, -14, -18, -22, 24, 30, -28, 38}) for (int off : new int[]{5, -5, 6, -6, 7, -7, 8, -8, 4, -4, 10, -10, 12, -12}) {
                int x = mid.getX() + dx * out - dz * off, z = mid.getZ() + dz * out + dx * off;
                if (!level.isLoaded(new BlockPos(x, 70, z))) continue;
                BlockPos p = room(level, x, z, dx, dz);
                if (p != null && Math.abs(p.getY() - mid.getY()) < 6) return new Stand(p, dx, dz);
            }
            return null;
        }
        for (int r = 8; r <= 56; r += 2) for (int k = 0; k < r * 4; k += 3) {                    // rings around the town hall
            double a = k * Math.PI / (2.0 * r);
            int x = mid.getX() + (int) Math.round(Math.cos(a) * r), z = mid.getZ() + (int) Math.round(Math.sin(a) * r);
            if (!level.isLoaded(new BlockPos(x, 70, z))) continue;
            for (int way = 0; way < 2; way++) {
                BlockPos p = room(level, x, z, way, 1 - way);
                if (p != null && Math.abs(p.getY() - mid.getY()) < 8) return new Stand(p, way, 1 - way);
            }
        }
        return null;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        int now = event.getServer().getTickCount();
        for (Iterator<Trip> it = TRIPS.iterator(); it.hasNext(); ) {
            Trip t = it.next();
            t.p.invulnerableTime = 20;
            boolean gone = t.p.hasDisconnected() || !t.p.isAlive();
            if (!gone && (now < t.at || now < t.at + LATEST && !level.isPositionEntityTicking(t.land.getMiddleBlockPosition(64)))) {
                if (now % 100 == 0) level.getChunkSource().addRegionTicket(WAY, t.land, AROUND, t.land);
                continue;
            }
            it.remove();
            if (gone) continue;
            arrive(t.p, t.to);
            RomeNetwork.page(t.p, "arrived", new CompoundTag());
        }
        if (now % EVERY != 61 || !on(level)) return;
        List<Integer> places = new ArrayList<>(List.of(ROME));
        Integrations.colonies().colonies(level).forEach(c -> places.add(c.id()));
        for (int place : places) for (Spot s : spots(level, place, null)) keep(level, s, now);
    }

    /** Somewhere in that place, for a first look whether anybody is near. */
    private static BlockPos middle(ServerLevel level, int place) {
        if (place == ROME) { var r = CapitalService.rome(level); return r == null ? null : r.site; }
        return colony(level, place).map(ColonyAccess.ColonyInfo::center).orElse(null);
    }

    private static void keep(ServerLevel level, Spot spot, int now) {
        BlockPos mid = about(level, spot);
        if (mid == null || level.players().stream().noneMatch(p -> p.blockPosition().distSqr(mid.atY(p.getBlockY())) < 130 * 130)) return;
        Stand s = known(level, spot);
        if (s != null && level.isLoaded(s.at) && !s.at.equals(room(level, s.at.getX(), s.at.getZ(), s.dx, s.dz))) {        // somebody has built there: the wagon moves on
            level.getEntitiesOfClass(Carriage.class, new AABB(s.at).inflate(4), x -> x.place == spot.place).forEach(Entity::discard);
            STANDS.remove(spot);
            s = null;
        }
        if (s == null) {
            if (now < NOWHERE.getOrDefault(spot, 0)) return;
            s = find(level, spot);
            if (s == null) { NOWHERE.put(spot, now + 600); return; }
            STANDS.put(spot, s);
            RebuildRome.LOGGER.info("[Travel] a wagon waits {} at {}", spot.place == ROME ? "at gate " + spot.gate + " of Rome" : "in colony " + spot.place, s.at.toShortString());
        }
        BlockPos at = s.at;
        if (!level.isPositionEntityTicking(at) || level.players().stream().noneMatch(p -> p.distanceToSqr(Vec3.atCenterOf(at)) < NEAR * NEAR)) return;
        Carriage c = level.getEntitiesOfClass(Carriage.class, new AABB(at).inflate(4), x -> x.place == spot.place).stream().findFirst().orElse(null);
        if (c == null) {
            c = new Carriage(RRRegistries.CARRIAGE.get(), level);
            c.place = spot.place;
            c.look(Math.floorMod(spot.place * 7 + 3 + spot.gate, 4));
            c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, s.yaw(), 0);
            level.addFreshEntity(c);
        }
        c.heard = c.tickCount;
        for (ServerPlayer p : level.players())                                                  // the first time one stands in his own city, he hears of it
            if (spot.place != ROME && !told(p).getBoolean(TOLD) && p.distanceToSqr(Vec3.atCenterOf(at)) < NEAR * NEAR && Integrations.colonies().isMember(level, spot.place, p)) {
                CompoundTag kept = told(p);
                kept.putBoolean(TOLD, true);
                p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
                p.sendSystemMessage(t("waits", at.getX(), at.getZ()).withStyle(ChatFormatting.GOLD));
            }
    }

    /** The part of a player's data that outlives his death. */
    private static CompoundTag told(ServerPlayer p) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG); }

    // ------------------------------------------------------------------ boarding

    private static MutableComponent name(ServerLevel level, int place) { return place == ROME ? t("rome") : Component.literal(colony(level, place).map(ColonyAccess.ColonyInfo::name).orElse("?")); }

    public static int fare(double distance) { return Math.max(1, (int) Math.round((3 + distance / 400) * RRConfig.PRICE_FACTOR.get())); }

    /** Where he can go from here: Rome and the cities he belongs to. */
    private static List<Integer> goals(ServerPlayer p, int from) {
        ServerLevel level = p.server.overworld();
        List<Integer> out = new ArrayList<>();
        if (from != ROME && !(SenateService.on(level) && SenateService.member(p).crossed && !SenateService.member(p).emperor)) out.add(ROME);
        Integrations.colonies().colonies(level).stream().filter(c -> c.id() != from && Integrations.colonies().isMember(level, c.id(), p)).forEach(c -> out.add(c.id()));
        return out;
    }

    static void open(ServerPlayer p, Carriage c) {
        ServerLevel level = p.server.overworld();
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        BlockPos here = c.blockPosition();
        for (int g : goals(p, c.place)) {
            BlockPos to = middle(level, g);
            if (to == null) continue;
            CompoundTag e = new CompoundTag();
            double far = Math.sqrt(here.distSqr(to));
            e.putInt("id", g);
            e.putString("name", Component.Serializer.toJson(name(level, g), level.registryAccess()));
            e.putInt("far", (int) far);
            e.putInt("fare", fare(far));
            l.add(e);
        }
        t.put("goals", l);
        t.putInt("from", c.place);
        t.putInt("men", company(p).size());
        t.putInt("look", c.look());
        t.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        RomeNetwork.page(p, "carriage", t);
    }

    /** Who goes with him: his mount, soldiers near him that follow him (with the horses they sit on), animals he leads by a rope. */
    public static List<Mob> company(ServerPlayer p) {
        List<Mob> out = new ArrayList<>();
        if (p.getRootVehicle() instanceof Mob m) out.add(m);
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.isAlive() && (m.getLeashHolder() == p || Integrations.units().isOwnedBy(m, p.getUUID()) && Integrations.units().following(m)))) {
            Mob root = m.getRootVehicle() instanceof Mob r ? r : m;
            if (out.size() < MEN && !out.contains(root)) out.add(root);
        }
        return out;
    }

    /** {@code ride <place>} from the page of a wagon. */
    public static boolean ride(ServerPlayer p, int to) {
        ServerLevel level = p.server.overworld();
        Carriage c = p.level() != level ? null : level.getEntitiesOfClass(Carriage.class, p.getBoundingBox().inflate(9)).stream().findFirst().orElse(null);
        if (c == null || !on(level) || !goals(p, c.place).contains(to) || middle(level, to) == null) return false;
        if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 160) return no(p, "fight");
        int fare = fare(Math.sqrt(c.blockPosition().distSqr(middle(level, to))));
        if (!p.getAbilities().instabuild) {
            if (p.getInventory().countItem(RRRegistries.DENARIUS.get()) < fare) return no(p, "poor");
            p.getInventory().clearOrCountMatchingItems(s -> s.is(RRRegistries.DENARIUS.get()), fare, p.inventoryMenu.getCraftSlots());
        }
        // the land over there is made ready while the curtain is closed; to Rome one comes by the gate that lies nearest
        Spot spot = spots(level, to, c.blockPosition()).stream().findFirst().orElse(new Spot(to, 0));
        BlockPos near = about(level, spot);
        ChunkPos at = new ChunkPos(known(level, spot) != null ? known(level, spot).at : near != null ? near : middle(level, to));
        level.getChunkSource().addRegionTicket(WAY, at, AROUND, at);
        CompoundTag t = new CompoundTag();
        t.putString("to", Component.Serializer.toJson(name(level, to), level.registryAccess()));
        t.putInt("look", c.look());
        RomeNetwork.page(p, "ride", t);
        TRIPS.removeIf(x -> x.p == p);
        TRIPS.add(new Trip(p, spot, p.server.getTickCount() + DARK, at));
        return true;
    }

    private static final TicketType<ChunkPos> WAY = TicketType.create("rebuildrome_travel", java.util.Comparator.comparingLong(ChunkPos::toLong), 200);

    private static boolean no(ServerPlayer p, String why) { p.displayClientMessage(t(why).withStyle(ChatFormatting.RED), true); return false; }

    private static void arrive(ServerPlayer p, Spot spot) {
        ServerLevel level = p.server.overworld();
        int to = spot.place;
        BlockPos mid = about(level, spot) != null ? about(level, spot) : middle(level, to);
        if (mid == null) return;
        Stand s = stand(level, spot);
        BlockPos at = s != null ? s.at : to == ROME ? Duty.surface(level, mid.getX(), mid.getZ()) : Duty.surface(level, mid.getX() + 6, mid.getZ() + 6);
        double a = Math.toRadians(s == null ? 0 : s.yaw());
        Vec3 out = Vec3.atBottomCenterOf(at).add(Math.cos(a) * 3, 0, Math.sin(a) * 3);                // beside the wagon
        BlockPos foot = Duty.surface(level, (int) Math.floor(out.x), (int) Math.floor(out.z));
        if (Math.abs(foot.getY() - at.getY()) > 3) foot = at;
        if (!level.getFluidState(foot).isEmpty()) foot = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, foot);
        int men = bring(p, foot, s == null ? 0 : s.yaw());
        level.playSound(null, foot, io.github.iixtapout.rebuildrome.core.RRSounds.CHARIOT.get(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.5f, 0.8f);
        RebuildRome.LOGGER.info("[Travel] {} and {} others have arrived {}", p.getGameProfile().getName(), men, to == ROME ? "in Rome" : "in colony " + to);
    }

    /** Puts him with his mount and his men at a place, them around him. Returns how many came along. */
    public static int bring(ServerPlayer p, BlockPos foot, float yaw) {
        ServerLevel level = p.server.overworld();
        List<Mob> men = company(p);
        Entity mount = p.getRootVehicle() == p ? null : p.getRootVehicle();
        p.stopRiding();
        p.teleportTo(level, foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5, yaw, 0);
        int k = 0;
        for (Mob m : men) {
            double r = 1.8 + k / 6 * 1.2, w = k++ * Math.PI / 3;
            BlockPos q = Duty.surface(level, (int) Math.floor(foot.getX() + 0.5 + Math.cos(w) * r), (int) Math.floor(foot.getZ() + 0.5 + Math.sin(w) * r));
            if (Math.abs(q.getY() - foot.getY()) > 2) q = foot;
            m.setTarget(null);
            m.getNavigation().stop();
            m.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
        }
        if (mount != null && men.contains(mount)) p.startRiding(mount, true);
        p.resetFallDistance();
        return men.size();
    }

    /** Tests and the console: the stand of a place, looked for now. */
    public static BlockPos stand(ServerLevel level, int place) {
        for (Spot spot : spots(level, place, level.players().isEmpty() ? null : level.players().get(0).blockPosition())) {
            Stand s = stand(level, spot);
            if (s != null) return s.at;
        }
        return null;
    }

    /** Tests: he is there at once. */
    public static boolean hurry(ServerPlayer p) {
        Trip trip = TRIPS.stream().filter(t -> t.p == p).findFirst().orElse(null);
        if (trip == null) return false;
        TRIPS.remove(trip);
        arrive(p, trip.to);
        return true;
    }

    public static void onServerStopped(ServerStoppedEvent event) { STANDS.clear(); NOWHERE.clear(); TRIPS.clear(); }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.travel." + key, args); }
}
