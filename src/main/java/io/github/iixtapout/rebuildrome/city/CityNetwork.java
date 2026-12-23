package io.github.iixtapout.rebuildrome.city;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Packets of the city plan. */
public final class CityNetwork {
    private CityNetwork() {}

    /** Client → server, see {@link CityMenu#run}. */
    public record Order(BlockPos groma, String command) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "city_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Order::groma, ByteBufCodecs.stringUtf8(128), Order::command, Order::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: state of the plan, of the works and of every lot; opens the map if {@code open} is set in it. */
    public record Menu(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Menu> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "city_menu"));
        public static final StreamCodec<ByteBuf, Menu> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Menu::new, Menu::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: the plan itself (packed) with the ground it was drawn on; only sent when it is new. */
    public record Sheet(BlockPos groma, int x0, int z0, byte[] plan, byte[] ground) implements CustomPacketPayload {
        public static final Type<Sheet> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "city_sheet"));
        public static final StreamCodec<ByteBuf, Sheet> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Sheet::groma, ByteBufCodecs.INT, Sheet::x0, ByteBufCodecs.INT, Sheet::z0,
                ByteBufCodecs.byteArray(900_000), Sheet::plan, ByteBufCodecs.byteArray(900_000), Sheet::ground, Sheet::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Order.TYPE, Order.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) CityMenu.run(p, payload.groma(), payload.command());
        }));
        // the handlers only touch client classes when a packet arrives on the client
        r.playToClient(Menu.TYPE, Menu.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.CityPlanScreen.show(payload.data())));
        r.playToClient(Sheet.TYPE, Sheet.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.CitySheet.receive(payload)));
    }
}
