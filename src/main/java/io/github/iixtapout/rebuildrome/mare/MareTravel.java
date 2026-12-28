package io.github.iixtapout.rebuildrome.mare;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tells a traveller in the drawn world where he has come to, once for every sea, river, mountain, country and town. */
public final class MareTravel {
    private MareTravel() {}

    /** Which names a player has been told already; survives his death. */
    private static final String SEEN = "rebuildrome:mare_seen";
    /** Ticks between two looks, and at least between two names. */
    private static final int LOOK = 20, PAUSE = 130;
    /** How near one has to come to a village, a town, a capital. */
    private static final int[] NEAR = {0, 80, 105, 170};

    private static final Map<UUID, Long> LAST = new HashMap<>();

    /** kind of the place, its id, name in the old language or of the town, people of a town. */
    public record Arrival(String kind, String id, String name, String culture) implements CustomPacketPayload {
        public static final Type<Arrival> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "mare_arrival"));
        public static final StreamCodec<ByteBuf, Arrival> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Arrival::kind, ByteBufCodecs.STRING_UTF8, Arrival::id,
                ByteBufCodecs.STRING_UTF8, Arrival::name, ByteBufCodecs.STRING_UTF8, Arrival::culture, Arrival::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Arrival.TYPE, Arrival.CODEC, (a, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.LandBanner.show(a)));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        long t = level.getGameTime();
        if (t % LOOK != 7 || !MareWorld.is(level) || !RRConfig.PLACE_NAMES.get()) return;
        for (ServerPlayer p : level.players()) {
            if (t - LAST.getOrDefault(p.getUUID(), -1000L) < PAUSE && t >= LAST.getOrDefault(p.getUUID(), 0L) || p.tickCount < 100) continue;
            Arrival a = arrival(p);
            if (a == null) continue;
            LAST.put(p.getUUID(), t);
            if (p.connection.hasChannel(Arrival.TYPE)) PacketDistributor.sendToPlayer(p, a);
        }
    }

    /** The next thing he has not been told yet about where he stands, and remembers it as told. */
    static Arrival arrival(ServerPlayer p) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG), seen = kept.getCompound(SEEN);
        Arrival a = next(p.getX(), p.getZ(), seen);
        if (a == null) return null;
        seen.putBoolean(a.id, true);
        kept.put(SEEN, seen);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        return a;
    }

    public static Arrival next(double x, double z, CompoundTag seen) {
        MareMap map = MareWorld.map();
        for (var t : MareWorld.places())
            if (Math.hypot(t.x() - x, t.z() - z) < NEAR[t.rank()]) {
                if (!seen.contains("town_" + t.id())) return new Arrival("town" + t.rank(), "town_" + t.id(), t.name(), t.culture());
                break;
            }
        MareLands lands = MareLands.get();
        MareLands.Land l = lands.at(map, x, z);
        if (l == null) return null;
        if (l.is("sea") && MareLands.inner(l) && !seen.contains("mare_nostrum")) l = lands.all.stream().filter(k -> k.id().equals("mare_nostrum")).findFirst().orElse(l);
        return seen.contains(l.id()) ? null : new Arrival(l.kind(), l.id(), l.latin(), "");
    }
}
