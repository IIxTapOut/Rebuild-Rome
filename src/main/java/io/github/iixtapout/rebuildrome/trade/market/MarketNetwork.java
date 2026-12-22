package io.github.iixtapout.rebuildrome.trade.market;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.industry.IndustryService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Packets of the city's market. */
public final class MarketNetwork {
    private MarketNetwork() {}

    /** Client → server: "open", "buy group index lots pocket|store", "take item count". */
    public record Order(int colony, String command) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "market_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Order::colony, ByteBufCodecs.stringUtf8(256), Order::command, Order::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: goods, prices and stock. */
    public record Menu(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Menu> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "market_menu"));
        public static final StreamCodec<ByteBuf, Menu> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Menu::new, Menu::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Order.TYPE, Order.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) run(p, payload.colony(), payload.command());
        }));
        // the handler only touches client classes when a packet arrives on the client
        r.playToClient(Menu.TYPE, Menu.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.MarketScreen.show(payload.data())));
    }

    private static void run(ServerPlayer p, int colony, String command) {
        String[] a = command.split(" ");
        try {
            if (a[0].equals("buy") && a.length == 5) CityMarket.buy(p, colony, a[1], Integer.parseInt(a[2]), Integer.parseInt(a[3]), a[4].equals("pocket"));
            if (a[0].equals("take") && a.length == 3 && Integrations.colonies().isMember(p.serverLevel(), colony, p))
                IndustryService.take(p, colony, a[1], Math.clamp(Integer.parseInt(a[2]), 0, 640));
        } catch (NumberFormatException e) {
            return;
        }
        CityMarket.open(p, colony);
    }
}
