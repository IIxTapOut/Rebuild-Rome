package io.github.iixtapout.rebuildrome.rome.affairs;

import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.raid.RaidService;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairState.Desk;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairState.Later;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairState.Pledge;
import io.github.iixtapout.rebuildrome.rome.affairs.Option.Kind;
import io.github.iixtapout.rebuildrome.rome.affairs.Option.Line;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureRules;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.figures.FigureState.Guest;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState;
import io.github.iixtapout.rebuildrome.senate.SenateState.Member;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Things happen in Rome (docs/systeme/ereignisse.md): every three or four days a messenger brings one that asks for a decision. What
 * comes of it is written in {@link Affair}; here it is carried out, and affairs are chosen that fit the state of the world.
 */
public final class AffairService {
    private AffairService() {}

    public static boolean on(ServerLevel level) { return RRConfig.ROME_AFFAIRS.get() > 0 && FigureService.on(level) && SenateService.on(level); }

    private static Desk desk(ServerPlayer p) { return AffairState.get(p.server.overworld()).of(p.getUUID()); }

    // ------------------------------------------------------------------ when something happens

    public static void onNewDay(ServerLevel level, long day) {
        if (!on(level)) return;
        AffairState st = AffairState.get(level);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            Desk d = st.of(p.getUUID());
            Member m = SenateService.member(p);
            if (!m.met || m.crossed) continue;
            if (d.now != null && day > d.until) finish(p, d, d.now.last(), true);
            for (Pledge q : List.copyOf(d.pledges)) if (day > q.until) {
                d.pledges.remove(q);
                Option o = q.of.option(q.option);
                apply(p, o.failed, q.of, d);
                tell(p, Component.translatable("rebuildrome.affair.pledge.late", Component.translatable(q.of.key("title"))).withStyle(ChatFormatting.RED));
            }
            if (d.now != null) continue;
            Later due = d.later.stream().filter(l -> day >= l.day()).findFirst().orElse(null);
            if (due != null) { d.later.remove(due); begin(p, due.affair()); continue; }
            if (d.next < 0) { d.next = day + 2; st.setDirty(); continue; }
            if (day < d.next) continue;
            choose(p, d, new Random(level.getSeed() ^ day * 7919 ^ p.getUUID().getLeastSignificantBits())).ifPresent(a -> begin(p, a));
            d.next = day + AffairRules.pause(RRConfig.ROME_AFFAIRS.get(), level.random.nextInt(2));
            st.setDirty();
        }
    }

    /** One that fits the world as it is, and has not been there lately. */
    static Optional<Affair> choose(ServerPlayer p, Desk d, Random rnd) {
        List<Affair> can = new ArrayList<>();
        for (Affair a : Affair.values()) if (!a.later() && !d.recent.contains(a) && fits(p, d, a, rnd)) can.add(a);
        return can.isEmpty() ? Optional.empty() : Optional.of(can.get(rnd.nextInt(can.size())));
    }

    private static boolean fits(ServerPlayer p, Desk d, Affair a, Random rnd) {
        Guest g = FigureService.guest(p);
        Member m = SenateService.member(p);
        boolean rival = g.rival != null && RRConfig.ROME_RIVAL.get() > 0;
        return switch (a) {
            case ACCUSED -> !m.emperor && rival && g.tie(g.rival).regard < FigureRules.FRIEND && m.standing > 14;
            case TRUCE -> rival && !g.steps && g.tie(g.rival).regard > FigureRules.ENEMY && m.office < 4;
            case ENVOY -> realm(p, d, false, rnd);
            case BORDER -> !colonies(p).isEmpty() && realm(p, d, true, rnd);
            case STAR -> io.github.iixtapout.rebuildrome.rome.ludus.LudusService.star(p) != null;
            default -> true;
        };
    }

    /** Another people for the affair: an unfriendly one, or any that is not at war with him. */
    private static boolean realm(ServerPlayer p, Desk d, boolean unfriendly, Random rnd) {
        ServerLevel level = p.server.overworld();
        var own = DiplomacyService.playerFaction(p);
        if (own.isEmpty()) return false;
        List<SettlementState> l = new ArrayList<>();
        for (SettlementState s : SettlementManager.get(level).all()) {
            if (s.factionId() == null || SenateService.isRome(s) || s.factionId().equals(own.get())) continue;
            Relation r = DiplomacyState.get(level).relation(own.get(), s.factionId());
            if (unfriendly ? r.war() || r.reputation() < 0 : !r.war() && !r.alliance()) l.add(s);
        }
        if (l.isEmpty()) return false;
        SettlementState s = l.get(rnd.nextInt(l.size()));
        d.realm = s.id();
        d.realmName = s.name();
        return true;
    }

    private static List<ColonyAccess.ColonyInfo> colonies(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        return Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), p)).toList();
    }

    /** Begins one now. */
    public static void begin(ServerPlayer p, Affair a) {
        ServerLevel level = p.server.overworld();
        Desk d = desk(p);
        if ((a == Affair.ENVOY || a == Affair.BORDER) && d.realm == null && !realm(p, d, a == Affair.BORDER, new Random())) return;
        d.now = a;
        d.until = DiplomacyService.day(level) + AffairRules.TIME;
        d.recent.addFirst(a);
        while (d.recent.size() > 5) d.recent.removeLast();
        AffairState.get(level).setDirty();
        p.sendSystemMessage(Component.translatable("rebuildrome.affair.news", title(p, a)).withStyle(ChatFormatting.GOLD).append(" ").append(button()));
        p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 0.9f);
    }

    /** Something about a province; not if he has another matter before him. */
    public static void province(ServerPlayer p, Affair a, SettlementState s) {
        if (!on(p.server.overworld()) || !SenateService.member(p).met || desk(p).now != null || desk(p).pledges.stream().anyMatch(q -> q.of == a)) return;
        Desk d = desk(p);
        d.realm = s.id();
        d.realmName = s.name();
        begin(p, a);
    }

    static MutableComponent button() {
        return Component.translatable("rebuildrome.affair.open").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rom ereignis"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("rebuildrome.affair.open.hint"))));
    }

    private static MutableComponent rival(ServerPlayer p) {
        Figure f = FigureService.guest(p).rival;
        return f == null ? Component.literal("?") : FigureService.name(f);
    }

    /** Texts get the rival (1) and the other people (2). */
    private static MutableComponent words(ServerPlayer p, Affair a, String what) { return Component.translatable(a.key(what), rival(p), a == Affair.STAR ? star(p) : desk(p).realmName); }

    /** Name of the gladiator everybody talks about; it stays the same after he has gone. */
    private static String star(ServerPlayer p) {
        var m = io.github.iixtapout.rebuildrome.rome.ludus.LudusService.school(p).star();
        if (m != null && desk(p).now == Affair.STAR) desk(p).realmName = m.name;
        return desk(p).realmName;
    }

    private static MutableComponent title(ServerPlayer p, Affair a) { return words(p, a, "title"); }

    // ------------------------------------------------------------------ the page

    public static boolean waiting(ServerPlayer p) { return on(p.server.overworld()) && desk(p).now != null; }

    public static boolean open(ServerPlayer p) {
        Desk d = desk(p);
        if (!on(p.server.overworld()) || d.now == null) { p.displayClientMessage(Component.translatable("rebuildrome.affair.none").withStyle(ChatFormatting.YELLOW), true); return false; }
        return page(p, d.now, null);
    }

    private static boolean page(ServerPlayer p, Affair a, Component result) {
        Desk d = desk(p);
        CompoundTag t = new CompoundTag();
        t.putString("title", json(p, title(p, a)));
        Figure from = a.from != null ? a.from : FigureService.guest(p).rival;
        t.putString("from", from == null ? "" : from.id());
        t.putString("text", json(p, result != null ? result : words(p, a, "text")));
        t.putInt("days", (int) Math.max(0, d.until - DiplomacyService.day(p.server.overworld())));
        ListTag l = new ListTag();
        if (result == null) for (Option o : a.options) {
            CompoundTag c = new CompoundTag();
            c.putString("id", o.id);
            c.putString("label", json(p, words(p, a, o.id)));
            MutableComponent s = Component.empty();
            boolean on = true, first = true;
            for (Line q : o.lines) {
                boolean ok = able(p, q);
                on &= ok;
                Component part = describe(p, d, q, ok);
                if (part == null) continue;
                if (!first) s.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
                s.append(part);
                first = false;
            }
            for (Line q : o.done) {                                      // what a kept promise brings
                Component part = describe(p, d, q, true);
                if (part != null) s.append(Component.literal(q == o.done.getFirst() ? " → " : " · ").withStyle(ChatFormatting.DARK_GRAY)).append(part);
            }
            if (first) s.append(Component.translatable("rebuildrome.affair.line.none").withStyle(ChatFormatting.DARK_GRAY));
            c.putString("lines", json(p, s));
            c.putBoolean("on", on);
            l.add(c);
        }
        t.put("options", l);
        return RomeNetwork.page(p, "affair", t);
    }

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.server.registryAccess()); }

    private static int scaled(ServerPlayer p, int denarii, boolean cost) {
        double n = denarii * AffairRules.scale(SenateService.member(p).office);
        return Math.max(1, cost ? Pace.price((int) Math.round(n)) : Pace.reward((int) Math.round(n)));
    }

    private static int stock(ServerPlayer p, Item item) {
        int n = p.getInventory().countItem(item);
        for (var c : colonies(p)) n += Integrations.colonies().countInStorage(p.server.overworld(), c.id(), item);
        return n;
    }

    /** Can he do this? Only needs and costs can fail. */
    private static boolean able(ServerPlayer p, Line q) {
        boolean free = p.getAbilities().instabuild;
        return switch (q.kind()) {
            case NEEDS_STANDING -> SenateService.member(p).standing >= q.by();
            case NEEDS_REGARD -> FigureService.regard(p, Figure.of(q.what())) >= q.by();
            case NEEDS_CITY -> !colonies(p).isEmpty();
            case COST -> free || p.getInventory().countItem(RRRegistries.DENARIUS.get()) >= scaled(p, q.by(), true);
            case GOODS -> free || stock(p, BuiltInRegistries.ITEM.get(ResourceLocation.parse(q.what()))) >= q.by();
            case LENT -> SenateService.member(p).loan == null;
            default -> true;
        };
    }

    private static String signed(int n) { return (n > 0 ? "+" : "") + n; }

    /** Inks that can be read on parchment. */
    private static final int GOOD = 0x2E6B1F, BAD = 0xA01E14, COSTS = 0x7A4E10, LACKS = 0xD0483A;

    /** One line as the player reads it; null for what he only finds out later. */
    private static Component describe(ServerPlayer p, Desk d, Line q, boolean ok) {
        String key = "rebuildrome.affair.line." + q.kind().name().toLowerCase(java.util.Locale.ROOT);
        int good = q.by() >= 0 ? GOOD : BAD, need = ok ? COSTS : LACKS;
        return switch (q.kind()) {
            case NEEDS_STANDING -> Component.translatable(key, q.by()).withColor(need);
            case NEEDS_REGARD -> Component.translatable(key, FigureService.name(Figure.of(q.what())), q.by()).withColor(need);
            case NEEDS_CITY -> Component.translatable(key).withColor(need);
            case COST -> Component.translatable(key, scaled(p, q.by(), true)).withColor(need);
            case GOODS -> Component.translatable(key, q.by(), new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(q.what()))).getHoverName(), stock(p, BuiltInRegistries.ITEM.get(ResourceLocation.parse(q.what())))).withColor(need);
            case STANDING, GLORY -> Component.translatable(key, signed(q.by())).withColor(good);
            case FAVOUR -> Component.translatable("rebuildrome.senate.party." + q.what().toLowerCase(java.util.Locale.ROOT)).append(" " + signed(q.by())).withColor(good);
            case REGARD -> Component.translatable(Figure.of(q.what()).key("short")).append(" " + signed(q.by())).withColor(good);
            case RIVAL -> FigureService.guest(p).rival == null ? null : Component.translatable(key + (q.by() > 0 ? ".up" : ".down"), rival(p)).withColor(q.by() > 0 ? BAD : GOOD);
            case RIVAL_REGARD -> FigureService.guest(p).rival == null ? null : rival(p).append(" " + signed(q.by())).withColor(good);
            case MONEY -> Component.translatable(key, scaled(p, q.by(), false)).withColor(GOOD);
            case PRICES -> Component.translatable(key, signed(q.by()), q.more()).withColor(q.by() > 0 ? BAD : GOOD);
            case RELATION -> Component.literal(d.realmName + " " + signed(q.by())).withColor(good);
            case MEN, LENT, ESCAPED -> Component.translatable(key, q.by()).withColor(q.kind() == Kind.ESCAPED ? COSTS : ok ? GOOD : LACKS);
            case STEPS, RAID -> Component.translatable(key).withColor(q.kind() == Kind.RAID ? BAD : GOOD);
            case CHEER, MILD, RECALL, FREED -> Component.translatable(key).withColor(GOOD);
            case UNREST -> Component.translatable(key, signed(q.by())).withColor(q.by() < 0 ? GOOD : BAD);
            case LOYALTY -> Component.translatable(key, signed(q.by())).withColor(good);
            case DEED -> Component.translatable(key + "." + q.what(), q.more()).withColor(COSTS);
            case CROSS, LISTS, SOLD -> Component.translatable(key).withColor(BAD);
            case FOLLOW, DAGGERS -> null;
        };
    }

    // ------------------------------------------------------------------ the decision

    public static boolean decide(ServerPlayer p, String id) {
        Desk d = desk(p);
        if (!on(p.server.overworld()) || d.now == null) return false;
        Option o = d.now.option(id);
        if (o == null || !o.lines.stream().allMatch(q -> able(p, q))) return page(p, d.now, null);
        finish(p, d, o, false);
        return true;
    }

    private static void finish(ServerPlayer p, Desk d, Option o, boolean late) {
        Affair a = d.now;
        ServerLevel level = p.server.overworld();
        d.now = null;
        apply(p, o.lines, a, d);
        Component words = words(p, a, o.id + ".done");
        if (late) tell(p, Component.translatable("rebuildrome.affair.late", title(p, a)).withStyle(ChatFormatting.RED).append(" ").append(words.copy().withStyle(ChatFormatting.YELLOW)));
        else page(p, a, words);
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), a.key("chronicle"), p.getGameProfile().getName(), "#" + (FigureService.guest(p).rival == null ? "?" : FigureService.guest(p).rival.key("")), d.realmName);
        AffairState.get(level).setDirty();
        SenateState.get(level).setDirty();
    }

    private static void apply(ServerPlayer p, List<Line> lines, Affair a, Desk d) {
        ServerLevel level = p.server.overworld();
        long day = DiplomacyService.day(level);
        Member m = SenateService.member(p);
        Guest g = FigureService.guest(p);
        for (Line q : lines) switch (q.kind()) {
            case NEEDS_STANDING, NEEDS_REGARD, NEEDS_CITY -> {}
            case COST -> take(p, RRRegistries.DENARIUS.get(), scaled(p, q.by(), true));
            case GOODS -> take(p, BuiltInRegistries.ITEM.get(ResourceLocation.parse(q.what())), q.by());
            case STANDING -> m.standing(q.by() * (q.by() > 0 ? RRConfig.SENATE_SPEED.get() : RRConfig.SENATE_LENIENT.get() ? 0.5 : 1));
            case FAVOUR -> m.favour(Party.valueOf(q.what()), q.by());
            case REGARD -> FigureService.remember(p, Figure.of(q.what()), q.by(), "affair", "#" + a.key("title"));
            case RIVAL -> g.power = FigureRules.power(g.power + q.by());
            case RIVAL_REGARD -> { if (g.rival != null) FigureService.remember(p, g.rival, q.by(), "affair", "#" + a.key("title")); }
            case MONEY -> p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), scaled(p, q.by(), false)));
            case PRICES -> { AffairState st = AffairState.get(level); st.percent = q.by(); st.prices = day + q.more(); }
            case RELATION -> { if (d.realm != null) SettlementManager.get(level).get(d.realm).ifPresent(s -> DiplomacyService.playerFaction(p).ifPresent(own -> {
                Relation r = DiplomacyState.get(level).relation(own, s.factionId());
                DiplomacyService.set(level, own, s.factionId(), r.withReputation(r.reputation() + q.by()));
            })); }
            case MEN -> men(p, q.by());
            case LENT -> SenateService.lend(p, m, q.by());
            case STEPS -> g.steps = true;
            case GLORY -> SkillService.gain(p, q.by());
            case CHEER -> colonies(p).forEach(c -> Integrations.colonies().cheer(level, c.id(), q.more()));
            case RAID -> { if (d.realm != null && !colonies(p).isEmpty()) SettlementManager.get(level).get(d.realm).ifPresent(s -> RaidService.announce(level, colonies(p).getFirst().id(), s, day)); }
            case DEED -> d.pledges.add(new Pledge(a, option(a, lines), q.what(), day + q.more()));
            case ESCAPED -> hunt(p, d, a, option(a, lines), q.by(), day);
            case UNREST, LOYALTY, MILD, RECALL -> io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.change(level, d.realm, q.kind().name().toLowerCase(java.util.Locale.ROOT), q.by());
            case CROSS -> io.github.iixtapout.rebuildrome.senate.Rubicon.refuse(p);
            case LISTS -> io.github.iixtapout.rebuildrome.rome.civil.CivilService.lists(p);
            case FREED, SOLD -> io.github.iixtapout.rebuildrome.rome.ludus.LudusService.star(p, q.kind() == Kind.FREED);
            case DAGGERS -> io.github.iixtapout.rebuildrome.rome.civil.CivilService.daggers(p, q.by());
            case FOLLOW -> d.later.add(new Later(Affair.valueOf(q.what()), day + q.more()));
        }
        d.realm = lines.stream().anyMatch(q -> q.kind() == Kind.DEED) ? d.realm : null;
    }

    private static String option(Affair a, List<Line> lines) { return a.options.stream().filter(o -> o.lines == lines).findFirst().map(o -> o.id).orElse(""); }

    private static void take(ServerPlayer p, Item item, int count) {
        if (p.getAbilities().instabuild) return;
        int left = count;
        for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.is(item)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        for (var c : colonies(p)) if (left > 0) left -= Integrations.colonies().takeFromStorage(p.server.overworld(), c.id(), item, left);
    }

    /** Old soldiers who stay with him. */
    private static void men(ServerPlayer p, int count) {
        var roles = RecruitmentService.playerCulture().map(CultureDefinition::unitRoles).orElse(List.of()).stream().filter(r -> List.of("hastati", "principes", "triarii").contains(r.id())).toList();
        for (int i = 0; i < count && !roles.isEmpty(); i++)
            if (RecruitmentService.lend(p, roles.get(i % roles.size()), Duty.surface(p.serverLevel(), p.getBlockX() + i * 2 - count, p.getBlockZ() + 3)).isEmpty()) {
                tell(p, Component.translatable("rebuildrome.affair.no_room").withStyle(ChatFormatting.RED));
                break;
            }
    }

    // ------------------------------------------------------------------ promises and the hunt

    /** The player has done something that counts as a deed. */
    public static void deed(ServerPlayer p, String deed) {
        if (!on(p.server.overworld())) return;
        Desk d = desk(p);
        for (Pledge q : List.copyOf(d.pledges)) if (q.deed.equals(deed)) kept(p, d, q);
    }

    private static void kept(ServerPlayer p, Desk d, Pledge q) {
        d.pledges.remove(q);
        Option o = q.of.option(q.option);
        apply(p, o.done, q.of, d);
        tell(p, Component.translatable("rebuildrome.affair.pledge.kept", Component.translatable(q.of.key("title"))).withStyle(ChatFormatting.GOLD).append(" ").append(words(p, q.of, o.id + ".kept").withStyle(ChatFormatting.YELLOW)));
        p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.5f, 1.1f);
        AffairState.get(p.server.overworld()).setDirty();
    }

    /** They were seen some way outside one of the gates. */
    private static void hunt(ServerPlayer p, Desk d, Affair a, String option, int men, long day) {
        ServerLevel level = p.server.overworld();
        var rome = CapitalService.rome(level);
        CityState.City city = rome == null || rome.settlement == null ? null : CityState.get(level).of(rome.settlement);
        if (city == null || city.plan.wall.gates().isEmpty()) return;
        var gate = city.plan.wall.gates().get(level.random.nextInt(city.plan.wall.gates().size()));
        int dx = new int[]{0, 1, 0, -1}[gate.side()], dz = new int[]{-1, 0, 1, 0}[gate.side()], far = 62;
        Pledge q = new Pledge(a, option, "", day + AffairRules.TIME);
        q.at = new BlockPos(city.x0 + gate.x() + dx * far + dz * 14, level.getSeaLevel(), city.z0 + gate.z() + dz * far + dx * 14);
        q.men = men;
        d.pledges.add(q);
        tell(p, Component.translatable("rebuildrome.affair.hunt", Component.translatable("rebuildrome.compass." + new String[]{"n", "e", "s", "w"}[gate.side()]), q.at.getX(), q.at.getZ()).withStyle(ChatFormatting.YELLOW));
    }

    /** Every second: whoever goes where the gladiators were seen meets them. */
    public static void tick(ServerLevel level) {
        if (!on(level)) return;
        for (ServerPlayer p : level.players()) {
            Desk d = desk(p);
            for (Pledge q : List.copyOf(d.pledges)) {
                if (q.at == null) continue;
                if (q.foes.isEmpty()) {
                    if (Math.hypot(p.getX() - q.at.getX(), p.getZ() - q.at.getZ()) > 42) continue;
                    var c = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(io.github.iixtapout.rebuildrome.RebuildRome.MOD_ID, "thracian")).orElse(null);
                    if (c == null) continue;
                    var roles = c.unitRoles().stream().filter(r -> !r.mounted() && r.officer() == 0 && !r.role().equals("archer")).toList();
                    for (int i = 0; i < q.men; i++) {
                        BlockPos at = Duty.surface(level, q.at.getX() + i % 3 * 2, q.at.getZ() + i / 3 * 2);
                        Mob mob = Garrison.spawnUnit(level, roles.get(i % roles.size()), at, null);
                        if (mob == null) continue;
                        mob.setCustomName(Component.translatable("rebuildrome.affair.gladiator"));
                        Integrations.units().setAggressive(mob);
                        mob.setTarget(p);
                        q.foes.add(mob.getUUID());
                    }
                    AffairState.get(level).setDirty();
                } else if (level.isPositionEntityTicking(p.blockPosition()) && Math.hypot(p.getX() - q.at.getX(), p.getZ() - q.at.getZ()) < 60 && q.foes.removeIf(u -> !(level.getEntity(u) instanceof Mob m) || !m.isAlive()) && q.foes.isEmpty()) kept(p, d, q);
            }
        }
    }

    // ------------------------------------------------------------------ prices

    /** What the merchants of Rome take at the moment, 1 = as always. */
    public static double prices(ServerLevel level) {
        AffairState st = AffairState.get(level);
        return st.percent == 0 || DiplomacyService.day(level) > st.prices || !on(level) ? 1 : 1 + st.percent / 100.0;
    }

    private static void tell(ServerPlayer p, Component c) { p.sendSystemMessage(c); }
}
