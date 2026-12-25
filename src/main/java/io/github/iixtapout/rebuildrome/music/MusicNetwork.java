package io.github.iixtapout.rebuildrome.music;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Tells a player whose streets he walks; what is played there is his own computer's business. */
public final class MusicNetwork {
    private MusicNetwork() {}

    /**
     * @param people whose town it is, empty outside of all towns
     * @param size   see {@link Tunes}
     * @param hush   something louder goes on: a fight, a raid, the games
     * @param tune   exactly this piece now, empty = whatever fits
     */
    public record Around(String people, int size, boolean hush, String tune) implements CustomPacketPayload {
        public static final Around NOTHING = new Around("", 0, false, "");
        public static final Type<Around> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "music_around"));
        public static final StreamCodec<ByteBuf, Around> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Around::people, ByteBufCodecs.VAR_INT, Around::size, ByteBufCodecs.BOOL, Around::hush, ByteBufCodecs.STRING_UTF8, Around::tune, Around::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Around.TYPE, Around.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.music.TownMusic.around(payload)));
    }
}
