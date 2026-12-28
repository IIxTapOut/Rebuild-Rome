package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Calendar, bets and the senate's questions: what the player sees and what he answers. */
public final class RomeNetwork {
    private RomeNetwork() {}

    /** Opens or refreshes a page: calendar, bets, counsel. */
    public record Page(String kind, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Page> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "rome_page"));
        public static final StreamCodec<ByteBuf, Page> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Page::kind, ByteBufCodecs.COMPOUND_TAG, Page::data, Page::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Act(String command) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "rome_act"));
        public static final StreamCodec<ByteBuf, Act> CODEC = ByteBufCodecs.stringUtf8(256).map(Act::new, Act::command);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Act.TYPE, Act.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer p) act(p, payload.command()); }));
        r.playToClient(Page.TYPE, Page.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> io.github.iixtapout.rebuildrome.client.RomeScreen.show(payload.kind(), payload.data())));
    }

    /** {@code calendar}, {@code bets}, {@code bet <runner> <stake>}, {@code seat <where>}, … */
    public static boolean act(ServerPlayer p, String command) {
        String[] a = command.split(" ");
        try {
            switch (a[0]) {
                case "calendar" -> { return page(p, "calendar", calendar(p)); }
                case "affair" -> { return a.length > 1 ? io.github.iixtapout.rebuildrome.rome.affairs.AffairService.decide(p, a[1]) : io.github.iixtapout.rebuildrome.rome.affairs.AffairService.open(p); }
                case "ride" -> { return io.github.iixtapout.rebuildrome.rome.travel.CarriageService.ride(p, Integer.parseInt(a[1])); }
                case "sail" -> { return io.github.iixtapout.rebuildrome.sea.ShipPassage.act(p, a); }
                case "place" -> { return io.github.iixtapout.rebuildrome.rome.places.PlaceService.act(p, a); }
                case "trace" -> { return io.github.iixtapout.rebuildrome.rome.traces.TraceService.act(p, a); }
                case "ludus" -> { return io.github.iixtapout.rebuildrome.rome.ludus.LudusService.act(p, a); }
                case "civil" -> { return io.github.iixtapout.rebuildrome.rome.civil.CivilService.act(p, a); }
                case "province" -> { return io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.act(p, a); }
                case "expert" -> { return io.github.iixtapout.rebuildrome.rome.experts.ExpertService.act(p, a); }
                case "desk" -> { return io.github.iixtapout.rebuildrome.rome.desk.DeskService.open(p); }
                case "board" -> { return io.github.iixtapout.rebuildrome.rome.desk.DeskService.board(p); }
                case "trade" -> { return io.github.iixtapout.rebuildrome.rome.trade.TradeService.act(p, a); }
                case "people" -> { return io.github.iixtapout.rebuildrome.rome.figures.FigureService.list(p); }
                case "figure" -> { return io.github.iixtapout.rebuildrome.rome.figures.FigureService.act(p, a[1], a.length > 2 ? a[2] : ""); }
                case "bets" -> {
                    CompoundTag t = Bets.tag(p);
                    if (t.isEmpty()) { p.displayClientMessage(net.minecraft.network.chat.Component.translatable("rebuildrome.rome.bet.none").withStyle(net.minecraft.ChatFormatting.RED), true); return false; }
                    return page(p, "bets", t);
                }
                case "bet" -> { if (Bets.place(p, Integer.parseInt(a[1]), Integer.parseInt(a[2]))) return page(p, "bets", Bets.tag(p)); }
                case "drive" -> { return RomeDays.show(Calendar.Event.RACES) instanceof CircusShow s && s.volunteer(p); }
                case "stable" -> { if (join(p, Integer.parseInt(a[1]))) return page(p, "bets", Bets.tag(p)); }
                case "rat" -> { return RomeDays.show(Calendar.Event.SENATE) instanceof SenateShow s && s.page(p); }
                case "advise" -> { return RomeDays.show(Calendar.Event.SENATE) instanceof SenateShow s && s.advise(p, Integer.parseInt(a[1])); }
                case "triumph" -> { return RomeDays.triumph(p); }
                case "seat" -> { return RomeDays.seat(p, a[1]); }
                default -> { return false; }
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            return false;
        }
        return false;
    }

    /** Becomes a man of the white, red, blue or green stable; one does not change that every day. */
    private static boolean join(ServerPlayer p, int stable) {
        RomeDaysState st = RomeDaysState.get(p.server.overworld());
        var g = st.guest(p.getUUID());
        if (stable < 0 || stable > 3 || g.stable == stable) return false;
        long today = RomeDays.day(p.server.overworld());
        if (g.stable >= 0 && today - g.joined < Calendar.DAYS) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("rebuildrome.rome.stable.wait", Calendar.DAYS - (today - g.joined)).withStyle(net.minecraft.ChatFormatting.RED), true);
            return false;
        }
        g.stable = stable;
        g.joined = today;
        st.setDirty();
        p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("rebuildrome.rome.stable.joined", CircusShow.stable(stable)).withStyle(net.minecraft.ChatFormatting.GOLD));
        return true;
    }

    public static boolean page(ServerPlayer p, String kind, CompoundTag t) {
        PacketDistributor.sendToPlayer(p, new Page(kind, t));
        return true;
    }

    /** The eight days from today on. */
    static CompoundTag calendar(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        RomeDaysState st = RomeDaysState.get(level);
        long today = RomeDays.day(level);
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (int k = 0; k < Calendar.DAYS; k++) {
            CompoundTag c = new CompoundTag();
            c.putString("event", st.on(today + k).name());
            c.putString("sponsor", st.sponsor(today + k));
            l.add(c);
        }
        t.put("days", l);
        t.putInt("time", (int) Math.floorMod(level.getDayTime(), (long) Calendar.DAY));
        t.putBoolean("running", RomeDays.running(st.on(today)));
        t.putBoolean("held", st.held(st.on(today), today));
        t.putBoolean("here", io.github.iixtapout.rebuildrome.senate.SenateService.inRome(p));
        t.putBoolean("desk", io.github.iixtapout.rebuildrome.senate.SenateService.inRome(p) && io.github.iixtapout.rebuildrome.rome.desk.DeskService.level(p) > 0);
        t.putBoolean("affair", io.github.iixtapout.rebuildrome.rome.affairs.AffairService.waiting(p));
        return t;
    }
}
