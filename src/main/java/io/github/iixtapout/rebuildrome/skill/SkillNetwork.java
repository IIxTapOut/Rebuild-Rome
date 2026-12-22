package io.github.iixtapout.rebuildrome.skill;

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

/** Packets of the skill tree. */
public final class SkillNetwork {
    private SkillNetwork() {}

    /** Client → server: "menu", "learn &lt;id&gt;", "slot &lt;id&gt;" (next key), "use &lt;0-3&gt;" or "reset". */
    public record Request(String command) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "skill_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = ByteBufCodecs.STRING_UTF8.map(Request::new, Request::command);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: the whole tree with the player's ranks. */
    public record Menu(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Menu> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "skill_menu"));
        public static final StreamCodec<ByteBuf, Menu> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Menu::new, Menu::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: the active skills on the four keys with what is left of their pauses. */
    public record Bar(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Bar> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "skill_bar"));
        public static final StreamCodec<ByteBuf, Bar> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Bar::new, Bar::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Request.TYPE, Request.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String c = payload.command();
            if (c.startsWith("use ")) {
                try { ActiveSkills.use(sp, Integer.parseInt(c.substring(4))); } catch (NumberFormatException ignored) { }
                return;
            }
            if (c.startsWith("learn ")) SkillService.learn(sp, c.substring(6));
            else if (c.startsWith("slot ")) SkillService.nextSlot(sp, c.substring(5));
            else if (c.equals("reset")) SkillService.reset(sp);
            PacketDistributor.sendToPlayer(sp, new Menu(SkillService.menu(sp)));
        }));
        // the handler only touches client classes when a packet arrives on the client
        r.playToClient(Menu.TYPE, Menu.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.SkillScreen.show(payload.data())));
        r.playToClient(Bar.TYPE, Bar.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.SkillBar.update(payload.data())));
    }
}
