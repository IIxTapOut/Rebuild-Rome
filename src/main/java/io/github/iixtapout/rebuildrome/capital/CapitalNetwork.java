package io.github.iixtapout.rebuildrome.capital;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

/** Packets of an audience with a foreign ruler. */
public final class CapitalNetwork {
    private CapitalNetwork() {}

    /** Server → client: see {@link RulerService#tag}. */
    public record Audience(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Audience> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "audience"));
        public static final StreamCodec<ByteBuf, Audience> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Audience::new, Audience::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: an action of {@link io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules.Action}. */
    public record Act(UUID settlement, String action) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "audience_act"));
        public static final StreamCodec<ByteBuf, Act> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Act::settlement, ByteBufCodecs.stringUtf8(32), Act::action, Act::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Act.TYPE, Act.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) RulerService.act(p, payload.settlement(), payload.action());
        }));
        // the handler only touches client classes when a packet arrives on the client
        r.playToClient(Audience.TYPE, Audience.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.AudienceScreen.show(payload.data())));
    }
}
