package io.github.iixtapout.rebuildrome.music;

import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.empire.CityTierDefinition;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.music.MusicNetwork.Around;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Knows in whose town every player is (docs/systeme/musik.md). Looks once a second, sends only what has changed. */
public final class MusicService {
    private MusicService() {}

    /** So close to the houses the music begins; it stays until one is farther away than {@link #FAR}. */
    private static final int NEAR = 8, FAR = 36;
    /** Which town it is, whose, and how large. */
    record Town(Object key, String people, int size) {}

    private static final Map<UUID, Around> TOLD = new HashMap<>();
    private static final Map<UUID, Town> WHERE = new HashMap<>();
    private record Yard(long until, List<BlockPos[]> houses) {}
    private static final Map<Integer, Yard> YARDS = new HashMap<>();

    public static void onServerTick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) if ((now + p.getId()) % 20 == 0) {
            Around a = around(p, now);
            if (!a.equals(TOLD.put(p.getUUID(), a))) PacketDistributor.sendToPlayer(p, a);
        }
    }

    /** What the player should hear. */
    static Around around(ServerPlayer p, int now) {
        ServerLevel level = p.serverLevel();
        Town was = WHERE.get(p.getUUID()), t = town(level, p, NEAR, now);
        if (t == null && was != null) {
            Town still = town(level, p, FAR, now);
            if (still != null && still.key.equals(was.key)) t = still;
        }
        if (t == null) { WHERE.remove(p.getUUID()); return Around.NOTHING; }
        WHERE.put(p.getUUID(), t);
        String tune = RomeDays.marching(p) ? "roman_eternal" : "";
        return new Around(t.people, t.size, tune.isEmpty() && (fights(p) || RomeDays.loud(p) || t.key instanceof Integer c && Integrations.colonies().raided(level, c)), tune);
    }

    private static boolean fights(ServerPlayer p) {
        return p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 200 || p.getLastHurtMob() != null && p.getLastHurtMob().isAlive() && p.tickCount - p.getLastHurtMobTimestamp() < 200;
    }

    private static Town town(ServerLevel level, ServerPlayer p, int margin, int now) {
        BlockPos at = p.blockPosition();
        if (SenateService.inRome(p)) return new Town("rome", "roman", Tunes.ROME);
        for (CityState.City c : CityState.get(level).cities()) if (c.foreign() && c.opened >= 0 && c.contains(at)) return new Town(c.settlement == null ? c.groma : c.settlement, c.people, Tunes.CITY);
        for (SettlementState s : SettlementManager.get(level).all()) {
            BlockPos o = s.planOrigin();
            boolean in = s.gridWidth() > 0 ? at.getX() >= o.getX() - margin && at.getZ() >= o.getZ() - margin && at.getX() < o.getX() + s.gridWidth() + margin && at.getZ() < o.getZ() + s.gridDepth() + margin
                    : at.distSqr(s.center().atY(at.getY())) < (48 + margin) * (48 + margin);
            if (in) return new Town(s.id(), s.culture(), s.capital() || s.tier() >= 3 ? Tunes.CITY : Tunes.VILLAGE);
        }
        var colony = Integrations.colonies().colonyAt(level, at).orElse(null);
        if (colony == null || !among(level, colony.id(), at, margin, now)) return null;
        return new Town(colony.id(), "roman", CityTierService.tierOf(level, colony).map(CityTierDefinition::order).orElse(0) >= 2 ? Tunes.CITY : Tunes.VILLAGE);
    }

    /** The land of a colony is wide; the town is where its houses are. */
    private static boolean among(ServerLevel level, int colony, BlockPos at, int margin, int now) {
        Yard y = YARDS.get(colony);
        if (y == null || now > y.until) YARDS.put(colony, y = new Yard(now + 400, Integrations.colonies().buildingAreas(level, colony)));       // what stands, not what is ordered
        int m = margin + 12;
        for (BlockPos[] b : y.houses) if (at.getX() >= Math.min(b[0].getX(), b[1].getX()) - m && at.getX() <= Math.max(b[0].getX(), b[1].getX()) + m && at.getZ() >= Math.min(b[0].getZ(), b[1].getZ()) - m && at.getZ() <= Math.max(b[0].getZ(), b[1].getZ()) + m) return true;
        return false;
    }

    /** Console and tests: whose town this is and what the player was told. */
    public static String report(ServerPlayer p) { return WHERE.get(p.getUUID()) + " told " + TOLD.get(p.getUUID()); }

    /** Tests: what somebody standing there would hear. */
    public static Around test(ServerPlayer p) { WHERE.remove(p.getUUID()); YARDS.clear(); return around(p, p.server.getTickCount()); }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { TOLD.remove(event.getEntity().getUUID()); WHERE.remove(event.getEntity().getUUID()); }

    public static void onServerStopped(ServerStoppedEvent event) { TOLD.clear(); WHERE.clear(); YARDS.clear(); }
}
