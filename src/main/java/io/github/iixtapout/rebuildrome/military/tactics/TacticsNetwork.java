package io.github.iixtapout.rebuildrome.military.tactics;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Packets of the legion's command menu and the formation display. */
public final class TacticsNetwork {
    private TacticsNetwork() {}

    /** Client → server: "menu" (send me the menu) or an order (see {@link TacticsOrders#order}). */
    public record Order(String command) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "tactic_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = ByteBufCodecs.STRING_UTF8.map(Order::new, Order::command);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: content of the command menu. */
    public record Menu(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Menu> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "tactic_menu"));
        public static final StreamCodec<ByteBuf, Menu> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Menu::new, Menu::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: the player's formation for the display above the hotbar; empty = none. */
    public record Status(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Status> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "tactic_status"));
        public static final StreamCodec<ByteBuf, Status> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Status::new, Status::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Order.TYPE, Order.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (payload.command().equals("menu")) PacketDistributor.sendToPlayer(sp, new Menu(TacticsOrders.menu(sp)));
            else TacticsOrders.order(sp, payload.command());
        }));
        // the handlers only touch client classes when a packet arrives on the client
        r.playToClient(Menu.TYPE, Menu.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.tactics.LegionCommandScreen.show(payload.data())));
        r.playToClient(Status.TYPE, Status.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.tactics.FormationHud.update(payload.data())));
    }
}
