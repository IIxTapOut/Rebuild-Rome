package io.github.iixtapout.rebuildrome.military.recruit;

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

/** Packets of the recruitment menu: server → client offer, client → server "recruit this role". */
public final class RecruitmentNetwork {
    private RecruitmentNetwork() {}

    /** Full menu content (see {@link RecruitmentService#offer}). */
    public record Offer(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "recruitment_offer"));
        public static final StreamCodec<ByteBuf, Offer> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Offer::new, Offer::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Recruit(BlockPos board, String roleId) implements CustomPacketPayload {
        public static final Type<Recruit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "recruit"));
        public static final StreamCodec<ByteBuf, Recruit> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Recruit::board, ByteBufCodecs.STRING_UTF8, Recruit::roleId, Recruit::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Order for the whole legion: "rally", "follow", "hold". */
    public record ArmyCommand(BlockPos board, String command) implements CustomPacketPayload {
        public static final Type<ArmyCommand> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "army_command"));
        public static final StreamCodec<ByteBuf, ArmyCommand> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, ArmyCommand::board, ByteBufCodecs.STRING_UTF8, ArmyCommand::command, ArmyCommand::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Diplomatic action towards a settlement ("GIFT", "DECLARE_WAR" …) or "COLLECT_TRIBUTE". */
    public record Diplomacy(BlockPos board, java.util.UUID settlement, String action) implements CustomPacketPayload {
        public static final Type<Diplomacy> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "diplomacy"));
        public static final StreamCodec<ByteBuf, Diplomacy> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Diplomacy::board, net.minecraft.core.UUIDUtil.STREAM_CODEC, Diplomacy::settlement,
                ByteBufCodecs.STRING_UTF8, Diplomacy::action, Diplomacy::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        // the lambda body only touches client classes when a packet actually arrives on the client
        r.playToClient(Offer.TYPE, Offer.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.RecruitmentScreen.show(payload.data())));
        r.playToServer(Recruit.TYPE, Recruit.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (payload.roleId().indexOf('/') >= 0) AuxiliaService.recruit(sp, payload.board(), payload.roleId());      // culture/role: an auxiliary
            else RecruitmentService.recruit(sp, payload.board(), payload.roleId());
        }));
        r.playToServer(Diplomacy.TYPE, Diplomacy.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (payload.action().equals("SCOUT")) io.github.iixtapout.rebuildrome.scout.ScoutService.send(sp, payload.settlement());
            else if (payload.action().equals("COLLECT_TRIBUTE")) io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.collectTribute(sp);
            else {
                try {
                    io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.act(sp, payload.settlement(),
                            io.github.iixtapout.rebuildrome.diplomacy.DiplomacyRules.Action.valueOf(payload.action()));
                } catch (IllegalArgumentException ignored) { }
            }
            RecruitmentService.open(sp, payload.board());
        }));
        r.playToServer(ArmyCommand.TYPE, ArmyCommand.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (payload.command().startsWith("captive:")) {
                io.github.iixtapout.rebuildrome.captive.CaptiveService.act(sp, payload.board(), payload.command().substring(8));
                RecruitmentService.open(sp, payload.board());
            } else RecruitmentService.armyCommand(sp, payload.board(), payload.command());
        }));
    }
}
