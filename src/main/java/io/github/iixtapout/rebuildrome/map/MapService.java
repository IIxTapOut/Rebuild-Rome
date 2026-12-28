package io.github.iixtapout.rebuildrome.map;

import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends every player the settlements of the world with their status as seen by the player (war, hostile, neutral,
 * trade, alliance, own province) – on login, dimension change and every 30 s. The client shows them as map waypoints
 * (JourneyMap if installed). Along with them go the realms of the peoples as rough regions. Players without the client part (vanilla) are skipped by the optional payload.
 */
public final class MapService {
    private static final int INTERVAL = 600;

    private MapService() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 0) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) send(p);
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) send(p);
    }

    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) send(p);
    }

    public static void send(ServerPlayer player) {
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer || !player.connection.hasChannel(MapNetwork.Settlements.TYPE)) return;
        PacketDistributor.sendToPlayer(player, new MapNetwork.Settlements(data(player)));
    }

    /** Settlement list for one player (all levels the server knows settlements in: the overworld). */
    public static CompoundTag data(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        var pf = DiplomacyService.playerFaction(player);
        ListTag list = new ListTag();
        for (SettlementState s : SettlementManager.get(level).all()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", s.id());
            t.putString("name", s.name());
            t.putString("culture", s.culture());
            t.putInt("tier", s.tier());
            t.putInt("x", s.center().getX());
            t.putInt("y", s.center().getY());
            t.putInt("z", s.center().getZ());
            t.putString("dim", level.dimension().location().toString());
            boolean own = pf.isPresent() && pf.get().equals(s.factionId());
            Relation rel = pf.isPresent() && s.factionId() != null ? DiplomacyState.get(level).relation(pf.get(), s.factionId()) : Relation.NEUTRAL;
            t.putString("status", own ? "PROVINCE" : rel.status().name());
            t.putBoolean("capital", s.capital());
            list.add(t);
        }
        for (var o : io.github.iixtapout.rebuildrome.town.TownState.get(level).towns()) {
            if (!io.github.iixtapout.rebuildrome.town.TownService.member(o, player)) continue;
            CompoundTag t = tomb(level, java.util.UUID.nameUUIDFromBytes(("town " + o.id).getBytes()), o.name, o.center.getX(), o.center.getY(), o.center.getZ());
            t.putString("culture", "roman");
            t.putString("status", "OWN");
            list.add(t);
        }
        net.minecraft.core.BlockPos spot = io.github.iixtapout.rebuildrome.city.CitySites.spot(player);
        if (spot != null) {
            CompoundTag t = tomb(level, java.util.UUID.nameUUIDFromBytes(("spot " + player.getUUID()).getBytes()), net.minecraft.network.chat.Component.translatable("rebuildrome.city.site.mark").getString(), spot.getX(), spot.getY(), spot.getZ());
            t.putString("status", "SPOT");
            list.add(t);
        }
        for (var c : io.github.iixtapout.rebuildrome.bandits.BanditState.get(level).camps()) {
            if (!c.discovered || c.cleared) continue;
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putString("name", net.minecraft.network.chat.Component.translatable("rebuildrome.bandits.camp").getString());
            t.putString("culture", "bandit");
            t.putInt("tier", 0);
            t.putInt("x", c.center.getX());
            t.putInt("y", c.center.getY());
            t.putInt("z", c.center.getZ());
            t.putString("dim", level.dimension().location().toString());
            t.putString("status", "BANDITS");
            list.add(t);
        }
        var tombs = io.github.iixtapout.rebuildrome.tomb.TombState.get(level);
        for (var o : tombs.tombs())
            if (o.discovered && !o.cleared) list.add(tomb(level, o.id, net.minecraft.network.chat.Component.translatable("rebuildrome.tomb." + o.type).getString(), o.center.getX(), o.center.getY(), o.center.getZ()));
        tombs.marks().forEach((id, at) -> list.add(tomb(level, id, net.minecraft.network.chat.Component.translatable("rebuildrome.tomb.marked").getString(), at[0], level.getSeaLevel() + 8, at[1])));
        for (var b : io.github.iixtapout.rebuildrome.hunt.HuntState.get(level).beasts())
            if (b.told) { CompoundTag t = tomb(level, b.id, b.title().getString(), b.lair.getX(), b.lair.getY(), b.lair.getZ()); t.putString("status", "HUNT"); t.putString("culture", "beast"); list.add(t); }
        for (var c : io.github.iixtapout.rebuildrome.capital.CapitalState.get(level).all()) {                       // capitals one has heard of, and their wonders
            if (c.definition() == null) continue;
            java.util.UUID id = java.util.UUID.nameUUIDFromBytes(("capital " + c.id).getBytes());
            if (c.told && c.settlement == null && c.phase != io.github.iixtapout.rebuildrome.capital.CapitalState.Phase.NOWHERE) {
                CompoundTag t = tomb(level, id, c.definition().name(), c.site.getX(), c.site.getY(), c.site.getZ());
                t.putString("culture", c.culture);
                t.putInt("tier", c.town() ? 4 : 5);
                t.putString("status", "NEUTRAL");
                t.putBoolean("capital", !c.town());
                list.add(t);
            }
            if (c.wonderBuilt && c.wonder != null)
                list.add(tomb(level, new java.util.UUID(id.getMostSignificantBits(), ~id.getLeastSignificantBits()), net.minecraft.network.chat.Component.translatable(c.definition().wonder().name()).getString(),
                        c.wonder.getX(), c.wonder.getY() + 4, c.wonder.getZ()));
        }
        // armies the player has seen, or that march against him
        for (var c : io.github.iixtapout.rebuildrome.military.campaign.CampaignState.get(level).campaigns()) {
            var from = SettlementManager.get(level).get(c.attacker);
            if (from.isEmpty() || !c.sighted && c.target != null) continue;
            double[] at = c.position();
            CompoundTag t = new CompoundTag();
            t.putUUID("id", c.id);
            t.putString("name", from.get().name());
            t.putString("culture", from.get().culture());
            t.putInt("tier", c.tier);
            t.putInt("x", (int) at[0]);
            t.putInt("y", from.get().center().getY());
            t.putInt("z", (int) at[1]);
            t.putString("dim", level.dimension().location().toString());
            t.putString("status", "ARMY");
            list.add(t);
        }
        java.util.Set<String> known = new java.util.HashSet<>();                  // places whose roads belong on his map
        for (int k = 0; k < list.size(); k++) known.add(list.getCompound(k).getInt("x") + " " + list.getCompound(k).getInt("z"));
        CompoundTag root = new CompoundTag();
        root.put("settlements", list);
        root.put("realms", realms(level));
        if (io.github.iixtapout.rebuildrome.mare.MareWorld.is(level)) {
            root.putBoolean("mare", true);
            root.putIntArray("volcanoes", io.github.iixtapout.rebuildrome.mare.MareWorld.craters());
        }
        root.put("roads", io.github.iixtapout.rebuildrome.road.RoadNet.known(level, known));
        return root;
    }

    /** The realms, known by name and rough region from the beginning; empty while the capitals are still being looked for. */
    public static ListTag realms(ServerLevel level) {
        ListTag out = new ListTag();
        var seats = io.github.iixtapout.rebuildrome.capital.CapitalService.seats(level);
        if (seats == null) return out;
        for (var r : io.github.iixtapout.rebuildrome.mare.MareWorld.is(level) ? io.github.iixtapout.rebuildrome.mare.MareWorld.realms() : io.github.iixtapout.rebuildrome.settlement.gen.RealmMap.of(seats, level.getSeed())) {
            CompoundTag t = new CompoundTag();
            t.putString("culture", r.culture());
            t.putInt("color", io.github.iixtapout.rebuildrome.capital.CapitalDefinition.Registry.INSTANCE.of(r.culture()).mapColor());
            t.putInt("x", r.x());
            t.putInt("z", r.z());
            t.putIntArray("xs", r.xs());
            t.putIntArray("zs", r.zs());
            t.putString("dim", level.dimension().location().toString());
            out.add(t);
        }
        return out;
    }

    private static CompoundTag tomb(ServerLevel level, java.util.UUID id, String name, int x, int y, int z) {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("name", name);
        t.putString("culture", "tomb");
        t.putInt("tier", 0);
        t.putInt("x", x);
        t.putInt("y", y);
        t.putInt("z", z);
        t.putString("dim", level.dimension().location().toString());
        t.putString("status", "TOMB");
        return t;
    }
}
