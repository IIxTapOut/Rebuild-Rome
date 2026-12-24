package io.github.iixtapout.rebuildrome.map;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server → client: all known settlements for map waypoints (see {@link MapService}). */
public final class MapNetwork {
    private MapNetwork() {}

    /** {"settlements": [{id, name, culture, tier, x, y, z, dim, status}], "realms": [{culture, color, x, z, xs, zs, dim}]} */
    public record Settlements(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Settlements> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "map_settlements"));
        public static final StreamCodec<ByteBuf, Settlements> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Settlements::new, Settlements::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1").optional();
        // the handler only touches client classes when the packet arrives on the client
        r.playToClient(Settlements.TYPE, Settlements.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.MapMarkers.update(payload.data())));
    }
}
