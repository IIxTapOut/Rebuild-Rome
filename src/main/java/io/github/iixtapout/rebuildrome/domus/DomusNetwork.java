package io.github.iixtapout.rebuildrome.domus;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Packets of the plan of the house. */
public final class DomusNetwork {
    private DomusNetwork() {}

    /** Server → client: see {@link DomusService#tag}. */
    public record Plan(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Plan> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "domus"));
        public static final StreamCodec<ByteBuf, Plan> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Plan::new, Plan::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: see {@link DomusService#act}; empty = open the plan. */
    public record Act(String command) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "domus_act"));
        public static final StreamCodec<ByteBuf, Act> CODEC = ByteBufCodecs.stringUtf8(64).map(Act::new, Act::command);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Act.TYPE, Act.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (payload.command().isEmpty()) DomusService.open(p); else DomusService.act(p, payload.command());
        }));
        // the handler only touches client classes when a packet arrives on the client
        r.playToClient(Plan.TYPE, Plan.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.DomusScreen.show(payload.data())));
    }
}
