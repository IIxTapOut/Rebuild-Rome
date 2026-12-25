package io.github.iixtapout.rebuildrome.senate;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Packets of the senate's menu. */
public final class SenateNetwork {
    private SenateNetwork() {}

    /** Server → client: see {@link SenateService#tag}. */
    public record Senate(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Senate> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "senate"));
        public static final StreamCodec<ByteBuf, Senate> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Senate::new, Senate::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: see {@link SenateService#act}; empty = open the menu. */
    public record Act(String command) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "senate_act"));
        public static final StreamCodec<ByteBuf, Act> CODEC = ByteBufCodecs.stringUtf8(96).map(Act::new, Act::command);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Act.TYPE, Act.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (payload.command().isEmpty()) SenateService.open(p); else SenateService.act(p, payload.command());
        }));
        // the handler only touches client classes when a packet arrives on the client
        r.playToClient(Senate.TYPE, Senate.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.SenateScreen.show(payload.data())));
    }
}
