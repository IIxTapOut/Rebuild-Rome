package io.github.iixtapout.rebuildrome.rome.ludus;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.arena.Arena;
import io.github.iixtapout.rebuildrome.arena.ArenaMatch;
import io.github.iixtapout.rebuildrome.arena.ArenaService;
import io.github.iixtapout.rebuildrome.arena.ArenaService.Fighter;
import io.github.iixtapout.rebuildrome.arena.Gladiator;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.captive.CaptiveService;
import io.github.iixtapout.rebuildrome.captive.CaptiveState;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.military.veteran.VeteranService;
import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.retinue.RetinueNetwork;
import io.github.iixtapout.rebuildrome.retinue.RetinueService;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertService;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.RomeDaysState;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Craft;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Grade;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusRules.Terms;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState.Man;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState.Offer;
import io.github.iixtapout.rebuildrome.rome.ludus.LudusState.School;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The player's own school of gladiators (docs/systeme/gladiatorenschule.md): he buys the Ludus Magnus from Brocchus, takes men on, has them practise,
 * sends them into the Colosseum and hands the wooden sword to those who have earned it. The sums are in {@link LudusRules}.
 */
public final class LudusService {
    private LudusService() {}

    /** Other schools whose names one knows. */
    private static final int SCHOOLS = 5;
    private static final String[] KINDS = {"thraex", "murmillo", "secutor", "retiarius", "provocator"};
    /** Peoples from whom somebody may come who is for hire; the empty ones are free Romans. */
    private static final String[] PEOPLES = {"", "", "", "thracian", "gallic", "germanic", "illyrian", "greek"};

    public static boolean on(ServerLevel level) { return RRConfig.ROME_LUDUS.get() && CapitalService.rome(level) != null; }

    public static School school(ServerPlayer p) { return LudusState.get(p.serverLevel()).of(p.getUUID()); }

    private static void dirty(ServerPlayer p) { LudusState.get(p.serverLevel()).setDirty(); }

    static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.ludus." + key, args); }

    private static void tell(ServerPlayer p, Component c, ChatFormatting f) { p.sendSystemMessage(Component.empty().append(c).withStyle(f)); }

    private static boolean no(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(t(key, args).withStyle(ChatFormatting.RED), true);
        return false;
    }

    private static int regard(ServerPlayer p) { return FigureService.on(p.server.overworld()) ? FigureService.regard(p, Figure.BROCCHUS) : 10; }

    private static int coins(ServerPlayer p) { return p.getInventory().countItem(RRRegistries.DENARIUS.get()); }

    private static boolean take(ServerPlayer p, int n) {
        if (p.getAbilities().instabuild) return true;
        if (coins(p) < n) return no(p, "no_money");
        p.getInventory().clearOrCountMatchingItems(s -> s.is(RRRegistries.DENARIUS.get()), n, p.inventoryMenu.getCraftSlots());
        return true;
    }

    private static long day(ServerPlayer p) { return DiplomacyService.day(p.server.overworld()); }

    static Gladiator kind(String id) {
        Gladiator g = Gladiator.Registry.INSTANCE.get(id);
        return g != null ? g : Gladiator.Registry.INSTANCE.all().values().stream().filter(x -> !x.beast()).findFirst().orElse(null);
    }

    static double rate(Man m) { Gladiator g = kind(m.kind); return (g == null ? 1 : g.rating()) * LudusRules.strength(m.skill[0], m.skill[1]); }

    private static int worth(Man m) { Gladiator g = kind(m.kind); return Pace.reward(LudusRules.worth(g == null ? 1 : g.rating(), m.skill[0], m.skill[1], m.skill[2], m.fame, m.talent)); }

    /** On his feet today. */
    static boolean fit(Man m, long day) { return day >= m.hurt; }

    private static Fighter fighter(Man m) { return new Fighter(kind(m.kind), m.name, LudusRules.blows(m.skill[0]), LudusRules.body(m.skill[1])); }

    private static Fighter fighter(Offer.Foe f) { return new Fighter(kind(f.kind()), f.name(), LudusRules.blows(f.skill()), LudusRules.body(f.skill())); }

    private static double rate(Offer.Foe f) { Gladiator g = kind(f.kind()); return (g == null ? 1 : g.rating()) * LudusRules.strength(f.skill(), f.skill()); }

    private static double chance(Man m, Offer.Foe f) {
        return LudusRules.chance(Gladiator.chance(kind(m.kind), kind(f.kind())), LudusRules.strength(m.skill[0], m.skill[1]), LudusRules.strength(f.skill(), f.skill()));
    }

    // ------------------------------------------------------------------ what the player does

    /** {@code ludus}, {@code ludus buy|build|collect}, {@code sign <n>}, {@code captive <colony> <id>}, {@code craft <man> <craft>}, {@code games <man>}, {@code fight <offer> <man> [<man>|me]}, {@code pass <man>}, {@code free <man> <how>}. */
    public static boolean act(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        if (!RRConfig.ROME_LUDUS.get()) return no(p, "off");
        if (!on(level)) return no(p, "no_rome");
        School s = school(p);
        if (a.length < 2) return open(p);
        boolean here = SenateService.inRome(p);
        if (!List.of("craft", "games", "collect").contains(a[1]) && !here) return no(p, "far");
        boolean done = switch (a[1]) {
            case "buy" -> buy(p, s);
            case "build" -> {
                int cost = Pace.price(LudusRules.build(s.stage + 1));
                if (s.stage < 1 || s.stage >= LudusRules.STAGES || !take(p, cost)) yield false;
                s.stage++;
                p.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 0.9f);
                yield true;
            }
            case "collect" -> {
                if (s.chest <= 0) yield false;
                for (int left = s.chest; left > 0; left -= 64) p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left)));
                s.chest = 0;
                yield true;
            }
            case "sign" -> sign(p, s, Integer.parseInt(a[2]));
            case "captive" -> captive(p, s, Integer.parseInt(a[2]), a[3]);
            case "craft" -> {
                Man m = s.man(Integer.parseInt(a[2]));
                if (m == null) yield false;
                m.craft = Craft.values()[Math.floorMod(Integer.parseInt(a[3]), 3)];
                yield true;
            }
            case "games" -> {
                Man m = s.man(Integer.parseInt(a[2]));
                if (m == null) yield false;
                m.games = !m.games;
                yield true;
            }
            case "fight" -> fight(p, s, Integer.parseInt(a[2]), Integer.parseInt(a[3]), a.length > 4 ? a[4] : "");
            case "pass" -> {
                Man m = s.man(Integer.parseInt(a[2]));
                if (m == null || busy(p)) yield false;
                int n = worth(m);
                s.men.remove(m);
                s.chest += n;
                tell(p, t("passed", m.name, n), ChatFormatting.GOLD);
                yield true;
            }
            case "free" -> free(p, s, Integer.parseInt(a[2]), a[3]);
            default -> false;
        };
        dirty(p);
        if (!done) return false;
        return a[1].equals("fight") || open(p);
    }

    private static boolean buy(ServerPlayer p, School s) {
        if (s.stage > 0 || !take(p, Pace.price(LudusRules.price(regard(p))))) return false;
        s.stage = 1;
        s.chest = 0;
        market(p, s, day(p));
        // two of his old hands come with the house
        Random r = random(p, 77);
        for (int k = 0; k < 2; k++) s.men.add(newcomer(s, r, k == 0 ? 0.8 : 0, k == 0 ? 1 : 2));
        offers(p, s, day(p));
        if (FigureService.on(p.server.overworld())) FigureService.remember(p, Figure.BROCCHUS, 8, "ludus");
        ArenaMatch.show(p, t("bought").withStyle(ChatFormatting.GOLD), t("bought.sub"), 70);
        p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1);
        DiplomacyState.get(p.serverLevel()).addChronicle(day(p), "rebuildrome.chronicle.ludus", p.getGameProfile().getName());
        return true;
    }

    private static boolean room(ServerPlayer p, School s) { return s.stage > 0 && s.men.size() < LudusRules.cells(s.stage) || no(p, "full"); }

    private static boolean sign(ServerPlayer p, School s, int id) {
        Man m = s.market.stream().filter(x -> x.id == id).findFirst().orElse(null);
        if (m == null || !room(p, s) || !take(p, price(p, m))) return false;
        s.market.remove(m);
        m.price = 0;
        s.men.add(m);
        tell(p, t("signed", m.name), ChatFormatting.GOLD);
        return true;
    }

    private static int price(ServerPlayer p, Man m) { return Math.max(1, (int) Math.round(LudusRules.asks(m.price, regard(p)) * RRConfig.PRICE_FACTOR.get())); }

    /** A captive from one of the player's cities takes the oath of the arena; whoever wins often enough walks free. */
    private static boolean captive(ServerPlayer p, School s, int colony, String id) {
        if (!room(p, s)) return false;
        CaptiveState.Captive c = CaptiveService.release(p, colony, id);
        if (c == null) return false;
        Random r = new Random(c.id().getLeastSignificantBits());
        Man m = newcomer(s, r, 0, LudusRules.talent(r));
        double[] v = LudusRules.captive(r, CaptiveService.rating(c));
        System.arraycopy(v, 0, m.skill, 0, 3);
        m.from = c.culture().substring(c.culture().indexOf(':') + 1);
        if (!c.name().isEmpty()) m.name = c.name();
        s.men.add(m);
        tell(p, t("sworn", m.name), ChatFormatting.GOLD);
        return true;
    }

    // ------------------------------------------------------------------ who comes, who challenges

    private static Random random(ServerPlayer p, long salt) { return new Random(p.serverLevel().getSeed() * 31 + p.getUUID().getLeastSignificantBits() + salt * 7919); }

    private static Man newcomer(School s, Random r, double grown, int talent) {
        Man m = new Man();
        m.id = s.next++;
        m.kind = KINDS[r.nextInt(KINDS.length)];
        m.name = name(s, r);
        m.talent = talent;
        System.arraycopy(LudusRules.talentless(r, grown), 0, m.skill, 0, 3);
        m.craft = Craft.values()[r.nextInt(2)];
        return m;
    }

    /** Nobody in the school, on the market or on the other side has it. */
    private static String name(School s, Random r) {
        Set<String> known = new HashSet<>();
        s.men.forEach(x -> known.add(x.name));
        s.market.forEach(x -> known.add(x.name));
        s.offers.forEach(o -> o.foes.forEach(f -> known.add(f.name())));
        String name = "";
        for (int k = r.nextInt(1000), n = 0; n < 60 && (name.isEmpty() || known.contains(name)); n++) name = ArenaService.name(k + n);
        return name;
    }

    static void market(ServerPlayer p, School s, long day) {
        s.marketed = day;
        s.market.clear();
        Random r = random(p, day);
        List<String> kinds = new ArrayList<>(List.of(KINDS));
        java.util.Collections.shuffle(kinds, r);
        for (int k = 0; k < LudusRules.MARKET; k++) {
            Man m = newcomer(s, r, k == 0 ? 0 : r.nextDouble() * (s.stage + 0.5), LudusRules.talent(r));
            m.kind = kinds.get(k);
            m.from = PEOPLES[r.nextInt(PEOPLES.length)];
            if (k == 2 && s.stage > 1) { m.wins = 1 + r.nextInt(3); m.losses = r.nextInt(3); m.fame = 5 + r.nextInt(15); }          // one who has been at it for some time
            Gladiator g = kind(m.kind);
            m.price = LudusRules.worth(g == null ? 1 : g.rating(), m.skill[0], m.skill[1], m.skill[2], m.fame, m.talent);
            s.market.add(m);
        }
    }

    static void offers(ServerPlayer p, School s, long day) {
        s.offered = day;
        s.offers.clear();
        Random r = random(p, day + 500);
        var fit = s.men.stream().sorted(Comparator.comparingDouble(m -> -rate(m))).toList();
        var beasts = Gladiator.Registry.INSTANCE.all().values().stream().filter(Gladiator::beast).sorted(Comparator.comparing(Gladiator::id)).toList();
        Figure rival = FigureService.on(p.server.overworld()) ? FigureService.rival(p) : null;
        for (int k = 0; k < LudusRules.OFFERS; k++) {
            Offer o = new Offer();
            o.id = s.next++;
            double x = r.nextDouble();
            o.terms = k == 0 ? Terms.DUEL : k == 1 ? x < 0.6 || beasts.isEmpty() ? Terms.PAIR : Terms.BEAST : x < 0.45 ? Terms.LAST : x < 0.7 || beasts.isEmpty() ? Terms.DUEL : Terms.BEAST;
            o.school = rival != null && r.nextInt(4) == 0 && o.terms != Terms.BEAST ? -1 : r.nextInt(SCHOOLS);
            // measured by one of the player's men; the first offer by the weakest, so that there is something for everybody
            double own = fit.isEmpty() ? 0.8 : rate(k == 0 ? fit.getLast() : fit.get(r.nextInt(Math.min(3, fit.size()))));
            double sum = 0;
            for (int n = 0; n < (o.terms == Terms.PAIR ? 2 : 1); n++) {
                Gladiator g = o.terms == Terms.BEAST ? beasts.get(r.nextInt(beasts.size())) : kind(KINDS[r.nextInt(KINDS.length)]);
                if (g == null) continue;
                double skill = LudusRules.skill(g.rating(), LudusRules.opponent(own, r));
                String called = g.beast() ? "" : name(s, r);
                if (o.foes.stream().anyMatch(f -> f.name().equals(called))) { n--; continue; }
                o.foes.add(new Offer.Foe(g.id(), called, skill));
                sum += g.rating() * LudusRules.strength(skill, skill);
            }
            if (o.foes.isEmpty()) continue;
            o.purse = LudusRules.purse(sum / o.foes.size(), o.terms, 0, 30, false);
            s.offers.add(o);
        }
    }

    static Component school(ServerPlayer p, int n) {
        Figure rival = n < 0 && FigureService.on(p.server.overworld()) ? FigureService.rival(p) : null;
        return rival != null ? t("school.rival", FigureService.name(rival)) : t("school." + Math.floorMod(n, SCHOOLS));
    }

    // ------------------------------------------------------------------ into the Colosseum

    /** Agreed, but the men are not on the sand yet: the player has just been led to his seat and the place around him is still being loaded. */
    private record Pending(ServerPlayer player, Offer offer, List<Integer> men, boolean self, int since) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, ArenaMatch> RUNNING = new HashMap<>();

    static boolean busy(ServerPlayer p) {
        ArenaMatch m = RUNNING.get(p.getUUID());
        return PENDING.containsKey(p.getUUID()) || m != null && ArenaService.runs(m);
    }

    private static boolean fight(ServerPlayer p, School s, int offer, int first, String second) {
        ServerLevel level = p.server.overworld();
        long day = day(p);
        Offer o = s.offers.stream().filter(x -> x.id == offer).findFirst().orElse(null);
        Man m = s.man(first);
        boolean self = second.equals("me");
        Man n = second.isEmpty() || self ? null : s.man(Integer.parseInt(second));
        if (o == null || m == null) return false;
        if ((o.terms == Terms.PAIR) != (self || n != null) || n == m) return no(p, "need_two");
        for (Man x : n == null ? List.of(m) : List.of(m, n)) {
            if (!fit(x, day)) return no(p, "is_hurt", x.name);
            if (x.fought == day) return no(p, "is_tired", x.name);
        }
        if (busy(p) || ArenaService.running(ArenaService.ROME) != null || RomeDays.running(Calendar.Event.GAMES)) return no(p, "taken");
        long time = Math.floorMod(level.getDayTime(), 24000L);
        if (time > 13000 && time < 23000) return no(p, "night");
        if (io.github.iixtapout.rebuildrome.rome.civil.CivilService.fighting(level)) return no(p, "war");
        Arena arena = RomeDays.colosseum(level);
        if (arena == null) return no(p, "no_arena");
        p.closeContainer();
        if (self) {
            p.stopRiding();
            var c = arena.centre();
            p.teleportTo(level, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, p.getYRot(), 0);
        } else if (!RomeDays.seat(p, "colosseum")) return false;
        PENDING.put(p.getUUID(), new Pending(p, o, n == null ? List.of(m.id) : List.of(m.id, n.id), self, p.server.getTickCount()));
        return true;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        LudusYard.tick(event.getServer());
        if (PENDING.isEmpty()) return;
        ServerLevel level = event.getServer().overworld();
        for (Pending q : List.copyOf(PENDING.values())) {
            int age = event.getServer().getTickCount() - q.since;
            Arena arena = RomeDays.colosseum(level);
            boolean gone = q.player.isRemoved() || arena == null || age > 600 || age > 60 && q.player.distanceToSqr(arena.centre().getCenter()) > 100 * 100;
            if (!gone && (age < 15 || !level.isPositionEntityTicking(arena.centre()) || !level.isPositionEntityTicking(arena.lanista()))) continue;
            PENDING.remove(q.player.getUUID());
            if (gone) { no(q.player, "called_off"); continue; }
            begin(level, q, arena);
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
        RUNNING.clear();
        LudusYard.clear();
    }

    private static void begin(ServerLevel level, Pending q, Arena arena) {
        School s = school(q.player);
        List<Man> men = q.men.stream().map(s::man).filter(java.util.Objects::nonNull).toList();
        if (men.size() < q.men.size() || !s.offers.remove(q.offer)) return;
        List<Fighter> a = men.stream().map(LudusService::fighter).toList(), b = q.offer.foes.stream().map(LudusService::fighter).toList();
        ArenaMatch[] m = new ArenaMatch[1];
        java.util.function.Consumer<Boolean> after = won -> over(q.player, s, q.offer, men, won, m[0], q.self);
        m[0] = q.self ? ArenaService.together(level, arena, q.player, a, b, after) : ArenaService.exhibit(level, arena, q.player, a, b, after);
        m[0].audience = RomeDays.gather(level, 0.35 + 0.5 * men.stream().mapToDouble(x -> x.fame).max().orElse(0) / 100);
        RUNNING.put(q.player.getUUID(), m[0]);
        dirty(q.player);
    }

    private static void over(ServerPlayer p, School s, Offer o, List<Man> men, boolean won, ArenaMatch m, boolean self) {
        double foe = o.foes.stream().mapToDouble(LudusService::rate).average().orElse(1);
        double fame = men.stream().mapToDouble(x -> x.fame).max().orElse(0), show = men.stream().mapToDouble(x -> x.skill[2]).average().orElse(30);
        int purse = Pace.reward(LudusRules.purse(foe, o.terms, fame, show, false));
        boolean rival = o.school < 0 && FigureService.on(p.server.overworld()) && FigureService.rival(p) != null;
        if (!won) purse = LudusRules.consolation(purse);
        s.chest += purse;
        MutableComponent told = Component.empty();
        for (int k = 0; k < men.size(); k++) {
            Man x = men.get(k);
            double left = m == null ? won ? 0.5 : 0 : m.left(0, k);
            if (k > 0) told.append(" ");
            told.append(result(p, s, x, won, left, foe, o.terms, p.getRandom().nextDouble()));
        }
        ArenaMatch.show(p, t(won ? "won" : "lost").withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED), t(won ? "won.sub" : "lost.sub", purse), 70);
        tell(p, told, won ? ChatFormatting.GOLD : ChatFormatting.GRAY);
        if (won) win(p, s, rival);
        else if (rival) FigureService.weaken(p, -2);
        if (self && won) SkillService.gain(p, 8 + 10 * foe);
        dirty(p);
    }

    /** What a fight makes of a man, and what is told about it. */
    private static Component result(ServerPlayer p, School s, Man m, boolean won, double left, double foe, Terms terms, double fate) {
        long day = day(p);
        double own = rate(m), was = m.fame;
        Grade before = m.grade();
        m.fought = day;
        if (won) { m.wins++; s.wins++; } else m.losses++;
        for (int i = 0; i < 3; i++) m.skill[i] += LudusRules.lesson(m.skill[i], m.talent, foe / Math.max(0.2, own));
        m.fame = LudusRules.fame(m.fame, won, foe, own, m.skill[2], terms);
        if (!won && terms == Terms.LAST && fate < LudusRules.death(m.skill[1], was)) {
            s.men.remove(m);
            return t("died", m.name);
        }
        int days = LudusRules.hurt(won, left, m.skill[1], ExpertService.level(p, ExpertRules.Craft.MEDICUS));
        if (days > 0) m.hurt = day + 1 + days;
        MutableComponent c = t(won ? "result.won" : "result.lost", m.name, Math.round(m.fame), signed(Math.round(m.fame - was)));
        if (days > 0) c.append(" ").append(t("result.hurt", days));
        if (m.grade().ordinal() > before.ordinal()) c.append(" ").append(t("risen", t("grade." + m.grade().id())));
        return c;
    }

    private static String signed(long n) { return n >= 0 ? "+" + n : "−" + -n; }

    /** The people love whoever gives them good fights. */
    private static void win(ServerPlayer p, School s, boolean rival) {
        ServerLevel level = p.server.overworld();
        if (SenateService.on(level) && s.thanked != day(p)) {
            s.thanked = day(p);
            SenateService.member(p).favour(Party.POPULARES, 1);
            SenateState.get(level).setDirty();
        }
        if (!FigureService.on(level)) return;
        FigureService.like(p, Figure.BROCCHUS, 1);
        if (rival) { FigureService.weaken(p, 4); tell(p, t("rival.beaten", FigureService.name(FigureService.rival(p))), ChatFormatting.GREEN); }
    }

    // ------------------------------------------------------------------ the public games

    /** A man of a player's school in the games of the day, and whom he meets. */
    public record Entry(ServerPlayer player, int man, Fighter own, Fighter foe, double chance, double strength) {}

    /** Who of the guests' schools fights next, null if nobody is ready. */
    public static Entry entry(List<ServerPlayer> guests, long seed) {
        for (ServerPlayer p : guests) {
            if (!on(p.server.overworld())) return null;
            School s = school(p);
            Man m = ready(s, day(p));
            if (m != null) return entry(p, m, new Random(seed));
        }
        return null;
    }

    /** Best known first: that is whom they have come for. */
    private static Man ready(School s, long day) {
        return s.men.stream().filter(m -> m.games && fit(m, day) && m.fought != day).max(Comparator.comparingDouble(m -> m.fame * 2 + rate(m))).orElse(null);
    }

    private static Entry entry(ServerPlayer p, Man m, Random r) {
        Gladiator g = kind(KINDS[r.nextInt(KINDS.length)]);
        double skill = LudusRules.skill(g.rating(), LudusRules.opponent(rate(m), r));
        Offer.Foe f = new Offer.Foe(g.id(), name(school(p), r), skill);
        return new Entry(p, m.id, fighter(m), fighter(f), chance(m, f), rate(f));
    }

    /** @param left what is left of his health, {@code great}: a player pays for these games */
    public static void fought(Entry e, boolean won, double left, boolean great) {
        School s = school(e.player);
        Man m = s.man(e.man);
        if (m == null) return;
        int purse = Pace.reward(LudusRules.purse(e.strength, Terms.DUEL, m.fame, m.skill[2], great));
        if (!won) purse = LudusRules.consolation(purse);
        s.chest += purse;
        Component c = result(e.player, s, m, won, left, e.strength, Terms.DUEL, 1);
        tell(e.player, Component.empty().append(c).append(" ").append(t("chest.plus", purse)), won ? ChatFormatting.GOLD : ChatFormatting.GRAY);
        if (won) win(e.player, s, false);
        dirty(e.player);
    }

    // ------------------------------------------------------------------ the days

    public static void onNewDay(ServerLevel level, long day) {
        if (!on(level)) return;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) day(level, p, day, RomeDaysState.get(level).on(day - 1) == Calendar.Event.GAMES);
    }

    /** @param games yesterday there were public games; whoever has not been seen there has fought all the same */
    static void day(ServerLevel level, ServerPlayer p, long day, boolean games) {
        School s = school(p);
        if (s.stage < 1) return;
        Random r = random(p, day + 90000);
        if (games && s.games != day) {
            s.games = day;
            for (int k = 0; k < 2; k++) {
                Man m = s.men.stream().filter(x -> x.games && fit(x, day - 1) && x.fought < day - 1).max(Comparator.comparingDouble(x -> x.fame * 2 + rate(x))).orElse(null);
                if (m == null) break;
                Entry e = entry(p, m, r);
                boolean won = r.nextDouble() < e.chance;
                fought(e, won, won ? 0.2 + r.nextDouble() * 0.7 : 0, false);
                m.fought = day - 1;
            }
        }
        int due = 0;
        for (Man m : s.men) due += LudusRules.keep(m.grade());
        due = Pace.price(due);
        boolean paid = s.chest >= due;
        if (paid) s.chest -= due;
        else if (due > 0 && coins(p) >= due - s.chest) { take(p, due - s.chest); s.chest = 0; paid = true; }
        if (!paid) tell(p, t("unpaid", due), ChatFormatting.RED);
        for (Man m : s.men) {
            m.fame = LudusRules.faded(m.fame);
            if (day < m.hurt) continue;
            if (day == m.hurt && m.fought >= 0) tell(p, t("well", m.name), ChatFormatting.GREEN);
            Grade before = m.grade();
            for (Craft c : Craft.values()) m.skill[c.ordinal()] += LudusRules.practice(m.skill(c), m.talent, s.lessons, c == m.craft, paid);
            if (m.grade().ordinal() > before.ordinal()) tell(p, Component.literal(m.name + ": ").append(t("risen", t("grade." + m.grade().id()))), ChatFormatting.GOLD);
        }
        if (day - s.marketed >= LudusRules.MARKET_DAYS) market(p, s, day);
        if (day - s.offered >= LudusRules.OFFER_DAYS) offers(p, s, day);
        dirty(p);
    }

    // ------------------------------------------------------------------ the wooden sword

    private static boolean free(ServerPlayer p, School s, int id, String how) {
        Man m = s.man(id);
        if (m == null || busy(p)) return false;
        if (!LudusRules.earned(m.wins, m.fame)) return no(p, "not_yet");
        switch (how) {
            case "guard" -> { if (!RetinueService.freed(p, m.name, LudusRules.glory(m.skill[0], m.skill[1], m.skill[2]), m.kind, look(m))) return false; }
            case "teacher" -> { s.teacher = m.name; s.lessons = LudusRules.lessons(m.skill[0], m.skill[1], m.skill[2], m.wins); }
            case "soldier" -> { if (!soldier(p, m)) return false; }
            case "home" -> { }
            default -> { return false; }
        }
        s.men.remove(m);
        s.freed++;
        freed(p, m, how.equals("home") ? 1.6 : 1);
        ArenaMatch.show(p, t("rudis").withStyle(ChatFormatting.GOLD), t("rudis." + how, how.equals("guard") ? io.github.iixtapout.rebuildrome.retinue.Legend.in("rudiarius", m.kind).called : m.name), 80);
        return true;
    }

    private static void freed(ServerPlayer p, Man m, double by) {
        ServerLevel level = p.server.overworld();
        int thanks = (int) Math.round(LudusRules.thanks(m.fame) * by);
        if (SenateService.on(level)) { SenateService.member(p).favour(Party.POPULARES, thanks); SenateState.get(level).setDirty(); }
        if (FigureService.on(level)) FigureService.like(p, Figure.GALLUS, 3);
        SkillService.gain(p, 10 + m.fame / 4);
        DiplomacyState.get(level).addChronicle(day(p), "rebuildrome.chronicle.freed", m.name, p.getGameProfile().getName());
        tell(p, t("thanks", m.name, thanks), ChatFormatting.GOLD);
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1, 1);
    }

    /** He follows the player as a soldier who has seen more fights than most. */
    private static boolean soldier(ServerPlayer p, Man m) {
        Gladiator g = kind(m.kind);
        Mob mob = g == null ? null : RecruitmentService.lend(p, g.unit(), p.blockPosition()).orElse(null);
        if (mob == null) return no(p, "no_soldier");
        mob.setCustomName(Component.literal(m.name).withStyle(ChatFormatting.GOLD));
        People.set(mob, look(m));
        mob.getPersistentData().putString(People.KEY, look(m));
        Integrations.units().followOwner(mob);
        VeteranService.practise(mob, LudusRules.glory(m.skill[0], m.skill[1], m.skill[2]));
        return true;
    }

    // ------------------------------------------------------------------ others who need them

    /** On a man of the school who fights somewhere else: his number. */
    public static final String MAN = "rebuildrome_ludus_man";

    /** Men who stand by him when it is about Rome itself: the strongest who can walk, at most four. */
    public static List<Man> companions(ServerPlayer p) {
        if (!on(p.server.overworld())) return List.of();
        long day = day(p);
        return school(p).men.stream().filter(m -> fit(m, day)).sorted(Comparator.comparingDouble(m -> -rate(m))).limit(4).toList();
    }

    /** Puts one of them into the world, armed and as strong as he is. */
    public static Mob appear(ServerLevel level, Man m, net.minecraft.core.BlockPos at, String faction) {
        Gladiator g = kind(m.kind);
        Mob mob = g == null ? null : io.github.iixtapout.rebuildrome.military.Garrison.spawnUnit(level, g.unit(), at, faction);
        if (mob == null) return null;
        for (var x : Map.of(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, LudusRules.body(m.skill[1]) * 1.3, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, LudusRules.blows(m.skill[0]) * 1.3).entrySet())
            if (mob.getAttribute(x.getKey()) != null) mob.getAttribute(x.getKey()).setBaseValue(mob.getAttribute(x.getKey()).getBaseValue() * x.getValue());
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomName(Component.literal(m.name).withStyle(ChatFormatting.GOLD));
        mob.setCustomNameVisible(true);
        mob.getPersistentData().putString(People.KEY, look(m));
        People.set(mob, look(m));
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) mob.setDropChance(slot, 0);
        return mob;
    }

    /** He was cut down in the street; his friends carried him home. */
    public static void fallen(ServerPlayer p, int id) {
        Man m = school(p).man(id);
        if (m == null) return;
        m.hurt = day(p) + 6;
        m.fought = day(p);
        dirty(p);
        tell(p, t("carried", m.name), ChatFormatting.GRAY);
    }

    /** Something the people in the streets say about his best man, null if nobody knows him. */
    public static Component gossip(ServerLevel level, ServerPlayer p) {
        if (!on(level)) return null;
        Man m = school(p).star();
        return m == null || m.fame < 25 ? null : t("talk." + level.random.nextInt(4), m.name);
    }

    /** The man the people want to see free, null if there is none. */
    public static Man star(ServerPlayer p) {
        if (!on(p.server.overworld())) return null;
        Man m = school(p).star();
        return m == null || m.fame < 55 || busy(p) ? null : m;
    }

    /** The people have asked for his freedom, or somebody has made an offer for him. */
    public static void star(ServerPlayer p, boolean free) {
        School s = school(p);
        Man m = s.star();
        if (m == null) return;
        s.men.remove(m);
        if (free) { s.freed++; freed(p, m, 1.6); }
        dirty(p);
    }

    static String look(Man m) {
        String who = m.from.isEmpty() ? "gladiator" : People.look(m.from);
        return who + "#" + Math.floorMod(m.id * 5 + m.name.hashCode(), People.VARIANTS);
    }

    // ------------------------------------------------------------------ the menu

    public static boolean open(ServerPlayer p) { return open(p, 0); }

    /** @param man who is looked at first, 0 = whoever was before */
    static boolean open(ServerPlayer p, int man) {
        CompoundTag t = menu(p);
        t.putInt("pick", man);
        return RomeNetwork.page(p, "ludus", t);
    }

    private static final Map<String, CompoundTag> LOOKS = new HashMap<>();

    /** A man of this kind as he stands there, for the picture in the menu. */
    private static CompoundTag picture(ServerPlayer p, String kind, String look) {
        return LOOKS.computeIfAbsent(kind + look, k -> {
            Gladiator g = Gladiator.Registry.INSTANCE.get(kind);
            if (g == null || !(BuiltInRegistries.ENTITY_TYPE.get(g.unit().entity()).create(p.serverLevel()) instanceof Mob m)) return new CompoundTag();
            if (g.beast()) io.github.iixtapout.rebuildrome.hunt.BeastKind.dress(m, g.nbt());
            else UnitOutfitter.outfit(m, g.unit(), 5);
            m.setCustomName(null);
            m.setCustomNameVisible(false);
            CompoundTag t = new CompoundTag();
            m.saveAsPassenger(t);
            return RetinueNetwork.slim(t, g.beast() ? "" : look);
        });
    }

    private static CompoundTag card(ServerPlayer p, Man m, long day) {
        CompoundTag t = new CompoundTag();
        t.putInt("id", m.id);
        t.putString("name", m.name);
        t.putString("kind", m.kind);
        t.putString("from", m.from);
        for (Craft c : Craft.values()) t.putInt(c.id(), (int) Math.round(m.skill(c)));
        t.putInt("most", (int) LudusRules.most(m.talent));
        t.putInt("fame", (int) Math.round(m.fame));
        t.putInt("talent", m.talent);
        t.putInt("wins", m.wins);
        t.putInt("losses", m.losses);
        t.putInt("craft", m.craft.ordinal());
        t.putString("grade", m.grade().id());
        t.putInt("hurt", (int) Math.max(0, m.hurt - day));
        t.putBoolean("tired", m.fought == day);
        t.putBoolean("games", m.games);
        t.putDouble("rate", rate(m));
        t.putInt("worth", worth(m));
        t.putBoolean("earned", LudusRules.earned(m.wins, m.fame));
        t.put("look", picture(p, m.kind, look(m)));
        return t;
    }

    public static CompoundTag menu(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        School s = school(p);
        long day = day(p);
        if (s.stage > 0 && day - s.marketed >= LudusRules.MARKET_DAYS) market(p, s, day);
        if (s.stage > 0 && day - s.offered >= LudusRules.OFFER_DAYS) offers(p, s, day);
        var reg = p.server.registryAccess();
        CompoundTag t = new CompoundTag();
        t.putInt("stage", s.stage);
        t.putInt("cells", LudusRules.cells(s.stage));
        t.putInt("price", Pace.price(LudusRules.price(regard(p))));
        t.putInt("build", s.stage >= LudusRules.STAGES ? 0 : Pace.price(LudusRules.build(s.stage + 1)));
        t.putInt("chest", s.chest);
        t.putInt("keep", Pace.price(s.men.stream().mapToInt(m -> LudusRules.keep(m.grade())).sum()));
        t.putString("teacher", s.teacher);
        t.putDouble("lessons", s.lessons);
        t.putInt("denarii", coins(p));
        t.putInt("wins", s.wins);
        t.putInt("freed", s.freed);
        t.putBoolean("here", SenateService.inRome(p));
        t.putBoolean("busy", busy(p));
        t.putBoolean("guard", RetinueService.hasFreed(p));
        long time = Math.floorMod(level.getDayTime(), 24000L);
        t.putBoolean("night", time > 13000 && time < 23000);
        t.putBoolean("games", RomeDays.running(Calendar.Event.GAMES));
        RomeDaysState days = RomeDaysState.get(level);
        int until = 0;
        while (until < Calendar.DAYS && (days.on(day + until) != Calendar.Event.GAMES || until == 0 && time > Calendar.Event.GAMES.to)) until++;
        t.putInt("until", until);
        ListTag men = new ListTag(), market = new ListTag(), offers = new ListTag(), captives = new ListTag();
        for (Man m : s.men) men.add(card(p, m, day));
        for (Man m : s.market) { CompoundTag c = card(p, m, day); c.putInt("price", price(p, m)); market.add(c); }
        for (Offer o : s.offers) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", o.id);
            c.putInt("purse", Pace.reward(o.purse));
            c.putString("terms", o.terms.id());
            c.putString("school", Component.Serializer.toJson(school(p, o.school), reg));
            c.putBoolean("rival", o.school < 0);
            ListTag foes = new ListTag();
            for (Offer.Foe f : o.foes) {
                CompoundTag x = new CompoundTag();
                x.putString("kind", f.kind());
                x.putString("name", f.name());
                x.putDouble("rate", rate(f));
                x.put("look", picture(p, f.kind(), "gladiator#" + Math.floorMod(f.name().hashCode(), People.VARIANTS)));
                foes.add(x);
            }
            c.put("foes", foes);
            c.putIntArray("odds", s.men.stream().mapToInt(m -> (int) Math.round(100 * chance(m, o.foes.getFirst()))).toArray());
            c.putIntArray("death", o.terms == Terms.LAST ? s.men.stream().mapToInt(m -> (int) Math.round(100 * LudusRules.death(m.skill[1], m.fame))).toArray() : new int[0]);
            offers.add(c);
        }
        if (s.stage > 0) for (var c : Integrations.colonies().colonies(level)) if (Integrations.colonies().isMember(level, c.id(), p)) for (var x : CaptiveState.get(level).of(c.id())) {
            if (captives.size() >= 8) break;
            CompoundTag q = new CompoundTag();
            q.putInt("colony", c.id());
            q.putString("id", x.id().toString());
            q.putString("name", x.name());
            q.putString("culture", x.culture().substring(x.culture().indexOf(':') + 1));
            q.putString("unit", x.unit());
            captives.add(q);
        }
        if (s.stage < 1) {
            ListTag samples = new ListTag();
            samples.add(picture(p, "murmillo", "gladiator#1"));
            samples.add(picture(p, "thraex", "gladiator#4"));
            t.put("samples", samples);
        }
        t.put("men", men);
        t.put("market", market);
        t.put("offers", offers);
        t.put("captives", captives);
        return t;
    }
}
