package io.github.iixtapout.rebuildrome.rome.civil;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.ConquestService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.campaign.ArmyCamp;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignService;
import io.github.iixtapout.rebuildrome.military.raid.RaidService;
import io.github.iixtapout.rebuildrome.road.RoadService;
import io.github.iixtapout.rebuildrome.road.RoadState;
import io.github.iixtapout.rebuildrome.rome.affairs.Affair;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules.Side;
import io.github.iixtapout.rebuildrome.rome.civil.CivilRules.Want;
import io.github.iixtapout.rebuildrome.rome.civil.CivilState.Army;
import io.github.iixtapout.rebuildrome.rome.civil.CivilState.Tie;
import io.github.iixtapout.rebuildrome.rome.civil.CivilState.War;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertService;
import io.github.iixtapout.rebuildrome.rome.figures.Figure;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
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
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * The civil war (docs/systeme/buergerkrieg.md): generals who have to be won over, the war against the senate from the first march on the
 * player's city to the fight on the forum, and the reign of an emperor with its cares. Battles: {@link CivilBattle}, numbers: {@link CivilRules}.
 */
public final class CivilService {
    private CivilService() {}

    /** Off: whoever crosses the Rubicon only has to beat the garrison of Rome, as it was in the beginning. */
    public static boolean on(ServerLevel level) { return RRConfig.CIVIL_WAR.get() && RRConfig.SENATE_RUBICON.get() && SenateService.on(level); }

    public static War war(ServerPlayer p) { return CivilState.get(p.server.overworld()).of(p.getUUID()); }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.civil." + key, args); }

    static MutableComponent name(General g) { return g == null ? Component.translatable("rebuildrome.general.legate") : g.figure != null ? FigureService.name(g.figure) : Component.translatable(g.key("")); }

    static Component names(List<General> l) {
        MutableComponent c = Component.empty();
        for (int i = 0; i < l.size(); i++) c.append(i == 0 ? Component.empty() : i == l.size() - 1 ? t("and") : Component.literal(", ")).append(name(l.get(i)));
        return c;
    }

    private static void tell(ServerPlayer p, Component c) { p.sendSystemMessage(c); }

    static MutableComponent button() {
        return t("open").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rom feldherren"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, t("open.hint"))));
    }

    // ------------------------------------------------------------------ who stands where

    private static SettlementState rome(ServerLevel level) {
        Capital c = CapitalService.rome(level);
        return c == null || c.settlement == null ? null : SettlementManager.get(level).get(c.settlement).orElse(null);
    }

    /** Faction of the men of the senate. */
    static String romans(ServerLevel level) { SettlementState s = rome(level); return s == null ? null : s.factionId(); }

    private static boolean rival(ServerPlayer p, General g) { return g.figure != null && FigureService.on(p.server.overworld()) && g.figure == FigureService.rival(p); }

    private static double lean(ServerPlayer p, War w, General g, double share) {
        Member m = SenateService.member(p);
        int regard = g.figure == null || !FigureService.on(p.server.overworld()) ? 0 : FigureService.regard(p, g.figure);
        return CivilRules.lean(g, w.tie(g).own, m.favour(Party.MILITARES), m.favour(g.party), regard, share, rival(p, g));
    }

    static Map<General, Double> leans(ServerPlayer p, War w) {
        Map<General, Double> out = new EnumMap<>(General.class);
        double yours = 0, all = 0;
        for (General g : General.values()) if (g != General.CAECINA) {
            double v = lean(p, w, g, 0.5);
            out.put(g, v);
            Side s = CivilRules.side(v);
            if (s == Side.YOURS) yours += w.tie(g).men;
            if (s != Side.WAITS) all += w.tie(g).men;
        }
        double share = all == 0 ? 0.5 : yours / all;                                            // he looks at the others first, and at how the war goes
        if (w.on) share = Math.clamp(share + 0.12 * (w.won - w.lost), 0, 1);
        out.put(General.CAECINA, lean(p, w, General.CAECINA, share));
        return out;
    }

    static Map<General, Side> sides(ServerPlayer p, War w) {
        Map<General, Side> out = new EnumMap<>(General.class);
        leans(p, w).forEach((g, v) -> out.put(g, CivilRules.side(v)));
        return out;
    }

    private static int men(ServerPlayer p, War w, Side side) {
        int n = 0;
        for (var e : sides(p, w).entrySet()) if (e.getValue() == side) n += w.tie(e.getKey()).men;
        return n;
    }

    /** Who leads the army of the senate: the most determined of its generals. */
    static General captain(ServerPlayer p, War w) {
        var l = leans(p, w);
        return l.entrySet().stream().filter(e -> CivilRules.side(e.getValue()) == Side.ROME).min(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    /** The people open the gate. */
    static boolean friends(ServerPlayer p) { return SenateService.member(p).favour(Party.POPULARES) >= 25; }

    /** Tells of everybody who has changed sides since the player heard of him last. */
    private static void news(ServerPlayer p, War w) {
        for (var e : sides(p, w).entrySet()) {
            Tie q = w.tie(e.getKey());
            if (q.known == e.getValue()) continue;
            if (q.known != null) tell(p, t("side." + e.getValue().name().toLowerCase(java.util.Locale.ROOT), name(e.getKey()), q.men)
                    .withStyle(e.getValue() == Side.YOURS ? ChatFormatting.GREEN : e.getValue() == Side.ROME ? ChatFormatting.RED : ChatFormatting.YELLOW));
            q.known = e.getValue();
        }
        CivilState.get(p.server.overworld()).setDirty();
    }

    // ------------------------------------------------------------------ the war begins and ends

    /** The player has crossed the Rubicon. */
    public static void begin(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return;
        War w = war(p);
        long day = DiplomacyService.day(level);
        w.on = true;
        w.won = w.lost = w.section = 0;
        w.city = new int[0];
        w.fight = -1;
        w.begun = day;
        w.strike = day + 1;
        w.crowned = -1;
        for (General g : General.values()) w.tie(g).known = null;
        news(p, w);
        w.army = new Army();
        w.army.captain = captain(p, w);
        w.army.full = w.army.men = CivilRules.field(men(p, w, Side.ROME), RRConfig.CIVIL_STRENGTH.get());
        w.army.since = day;
        w.army.at = before(level, p);
        CivilState.get(level).setDirty();
        List<General> with = sides(p, w).entrySet().stream().filter(e -> e.getValue() == Side.YOURS).map(Map.Entry::getKey).toList();
        tell(p, with.isEmpty() ? t("begun.alone").withStyle(ChatFormatting.YELLOW) : t("begun.with", names(with)).withStyle(ChatFormatting.GREEN));
        tell(p, t("begun.army", w.army.men, name(w.army.captain), w.army.at.getX(), w.army.at.getZ()).withStyle(ChatFormatting.RED).append(" ").append(button()));
    }

    /** A place before the walls of Rome, on the way to the player's city. */
    private static BlockPos before(ServerLevel level, ServerPlayer p) {
        Capital rome = CapitalService.rome(level);
        double far = rome.definition().radius() + 118;
        List<ColonyAccess.ColonyInfo> own = colonies(p);
        BlockPos to = own.isEmpty() ? p.blockPosition() : own.getFirst().center();
        if (!own.isEmpty()) {
            var road = RoadService.route(level, RoadState.settlementNode(rome.settlement), RoadState.colonyNode(own.getFirst().id()));
            if (road.isPresent()) for (double[] q : road.get())
                if (Math.hypot(q[0] - rome.site.getX(), q[1] - rome.site.getZ()) >= far) return BlockPos.containing(q[0], rome.site.getY(), q[1]);
        }
        double dx = to.getX() - rome.site.getX(), dz = to.getZ() - rome.site.getZ(), l = Math.hypot(dx, dz);
        if (l < 40) { dx = 1; dz = 0; l = 1; }
        return rome.site.offset((int) (dx / l * far), 0, (int) (dz / l * far));
    }

    private static List<ColonyAccess.ColonyInfo> colonies(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        return Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), p)).toList();
    }

    /** The senate has pardoned him. */
    public static void pardoned(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        War w = war(p);
        if (!w.on) return;
        over(level, w);
        w.asked = DiplomacyService.day(level) + 10;
        for (General g : General.values()) {
            Tie q = w.tie(g);
            if (q.known == Side.YOURS) q.own -= 15;                                             // he has made them outlaws for nothing
            q.promised = false;
            q.men = g.men;
        }
        CivilState.get(level).setDirty();
    }

    private static void over(ServerLevel level, War w) {
        CivilBattle.withdraw(level, w);
        if (w.army != null && w.army.camp != null) CivilState.get(level).left.add(w.army.camp);
        w.army = null;
        w.on = false;
        w.section = 0;
        w.city = new int[0];
        SettlementState rome = rome(level);
        if (rome != null && io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.entitiesLoaded(level, rome.center())) io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.reinforce(level, rome);
    }

    public static int mercy(ServerPlayer p, int price) { return on(p.server.overworld()) ? CivilRules.mercy(price, war(p).lost) : price; }

    /** An army has been beaten in the open field. */
    static void fieldWon(ServerLevel level, War w, ServerPlayer p, Army a) {
        int spoils = Pace.reward(a.full * 2);
        p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), spoils));
        SkillService.gain(p, 40);
        long day = DiplomacyService.day(level);
        level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1, 1);
        if (a.faction.isEmpty()) {
            for (General g : General.values()) if (w.tie(g).known == Side.ROME) w.tie(g).men = Math.max(4, w.tie(g).men * (g == a.captain ? 4 : 7) / 10);
            CivilBattle.title(p, t("field.won").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), t("field.won.sub"));
            tell(p, t("field.spoils", spoils).withStyle(ChatFormatting.GOLD));
            DiplomacyState.get(level).addChronicle(day, "rebuildrome.chronicle.civil_field", p.getGameProfile().getName(), "#" + key(a.captain));
            won(p, w);
        } else {
            CivilBattle.title(p, t("usurper.won").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), t("usurper.won.sub", name(a.captain)));
            tell(p, t("field.spoils", spoils).withStyle(ChatFormatting.GOLD));
            DiplomacyState.get(level).addChronicle(day, "rebuildrome.chronicle.usurper_beaten", "#" + key(a.captain), p.getGameProfile().getName());
            if (a.captain != null) {
                Tie q = w.tie(a.captain);
                q.own = Math.max(q.own, -a.captain.base - 5);                                    // he has had enough; his men are few
                q.men = Math.max(6, a.captain.men / 2);
                q.known = Side.WAITS;
            }
            w.trouble = day;
            for (Party q : Party.values()) SenateService.member(p).favour(q, 5);
            SenateState.get(level).setDirty();
        }
        CivilState.get(level).setDirty();
    }

    private static String key(General g) { return g == null ? "rebuildrome.general.legate" : g.figure != null ? g.figure.key("") : g.key(""); }

    /** A battle has gone well: everybody looks at the war with other eyes. */
    static void won(ServerPlayer p, War w) {
        w.won++;
        for (General g : General.values()) w.tie(g).own += g == General.CAECINA ? 2 * CivilRules.WON : CivilRules.WON;
        news(p, w);
    }

    static void lost(ServerPlayer p, War w) {
        w.lost++;
        for (General g : General.values()) w.tie(g).own -= g == General.CAECINA ? 2 * CivilRules.LOST : CivilRules.LOST;
        news(p, w);
        tell(p, t(w.lost >= 3 ? "lost.offer" : "lost").withStyle(ChatFormatting.RED));
    }

    /** The player has fallen; in a battle that means that it is lost. */
    static void fell(ServerLevel level, ServerPlayer p) {
        War w = war(p);
        long now = level.getGameTime();
        if (w.army != null && w.army.here && now - w.army.fought < 600) {
            w.army.men = Math.min(w.army.full, w.army.soldiers.size() + w.army.full / 6);
            int men = w.army.men;
            CivilBattle.withdraw(level, w);
            w.army.men = men;
            if (w.on) lost(p, w);
        } else if (w.on && CivilBattle.fight(w)) {
            CivilBattle.withdraw(level, w);
            w.city = CivilRules.city(RRConfig.CIVIL_STRENGTH.get(), friends(p));
            lost(p, w);
        }
        CivilState.get(level).setDirty();
    }

    /** The army of Rome before the player's city has been beaten off, or has plundered it. */
    public static void march(ServerLevel level, SettlementState attacker, int colony, boolean beaten) {
        if (!on(level) || !SenateService.isRome(attacker)) return;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            War w = war(p);
            if (!w.on || !Integrations.colonies().isMember(level, colony, p)) continue;
            if (beaten) { tell(p, t("march.beaten").withStyle(ChatFormatting.GOLD)); won(p, w); } else lost(p, w);
        }
    }

    /** The last men of the senate have thrown down their arms on the forum. */
    static void romeFalls(ServerLevel level, War w, ServerPlayer p, SettlementState rome) {
        String own = DiplomacyService.playerFaction(p).orElse(null);
        if (own == null) return;
        w.on = false;                                                                          // from here on it is his garrison
        w.section = 0;
        w.city = new int[0];
        ConquestService.conquer(level, rome, p, own);
    }

    /** He is emperor. */
    public static void crowned(ServerLevel level, ServerPlayer p) {
        if (!on(level)) return;
        War w = CivilState.get(level).of(p.getUUID());
        long day = DiplomacyService.day(level);
        if (w.on || w.army != null) over(level, w);
        w.crowned = w.trouble = day;
        w.tax = w.dole = w.pay = w.court = 1;
        w.lists = false;
        boolean owes = false;
        for (General g : General.values()) {
            Tie q = w.tie(g);
            if (q.known == Side.ROME) { q.own = Math.max(q.own, -10); q.men = Math.max(6, g.men / 2); }
            if (q.promised && !q.kept) { q.due = day + CivilRules.DUE; owes = true; }
        }
        CivilState.get(level).setDirty();
        if (owes) tell(p, t("due").withStyle(ChatFormatting.GOLD).append(" ").append(button()));
        if (AffairService.on(level)) AffairService.begin(p, Affair.VICTORY);
    }

    // ------------------------------------------------------------------ what affairs do

    /** The lists of the proscribed hang on the forum. */
    public static void lists(ServerPlayer p) {
        War w = war(p);
        w.lists = true;
        w.trouble = DiplomacyService.day(p.server.overworld());
        CivilState.get(p.server.overworld()).setDirty();
    }

    public static void daggers(ServerPlayer p, int men) {
        War w = war(p);
        w.daggers = men;
        w.night = DiplomacyService.day(p.server.overworld()) + (p.serverLevel().getDayTime() % 24000 < 12000 ? 0 : 1);
        CivilState.get(p.server.overworld()).setDirty();
    }

    static void escaped(ServerPlayer p, War w) {
        Member m = SenateService.member(p);
        m.favour(Party.POPULARES, 5);
        m.favour(Party.MILITARES, 3);
        m.favour(Party.OPTIMATES, 4);
        SenateState.get(p.server.overworld()).setDirty();
        w.lists = false;
        w.trouble = DiplomacyService.day(p.server.overworld());
        tell(p, t("daggers.beaten").withStyle(ChatFormatting.GOLD));
    }

    static void stabbed(ServerPlayer p, War w) {
        for (Party q : Party.values()) SenateService.member(p).favour(q, -4);
        SenateState.get(p.server.overworld()).setDirty();
        w.trouble = DiplomacyService.day(p.server.overworld());
        tell(p, t("daggers.stabbed").withStyle(ChatFormatting.RED));
    }

    /** A faction everybody of the player's fights: usurpers and murderers. */
    static String outlaws(ServerLevel level, ServerPlayer p) {
        String f = Integrations.factions().createAiFaction("Usurpator", "roman").orElse(null);
        if (f == null) return null;
        DiplomacyService.playerFaction(p).ifPresent(own -> {
            var r = DiplomacyState.get(level).relation(own, f);
            if (!r.war()) DiplomacyService.set(level, own, f, r.withFlags(true, false, false).withReputation(-80));
        });
        return f;
    }

    // ------------------------------------------------------------------ the days

    public static void onNewDay(ServerLevel level, long day) {
        if (!on(level)) return;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) day(level, p, day, new Random(level.getSeed() ^ day * 6151 ^ p.getUUID().getLeastSignificantBits()));
        CivilState.get(level).setDirty();
    }

    static void day(ServerLevel level, ServerPlayer p, long day, Random rnd) {
        War w = war(p);
        Member m = SenateService.member(p);
        if (w.on) warDay(level, p, w, day);
        else if (m.emperor) reign(level, p, w, m, day, rnd);
        else if (m.office >= Office.CONSUL.ordinal() && m.met && !m.crossed && day - w.asked >= 9 && soldiers(p) >= 20) {        // so many swords before the gates
            if (AffairService.on(level) && !AffairService.waiting(p)) { w.asked = day; AffairService.begin(p, Affair.ULTIMATUM); }
        }
    }

    private static int soldiers(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        return colonies(p).stream().mapToInt(c -> io.github.iixtapout.rebuildrome.empire.EmpireState.get(level).army(c.id()).size()).sum();
    }

    private static void warDay(ServerLevel level, ServerPlayer p, War w, long day) {
        SettlementState rome = rome(level);
        if (rome == null) return;
        if (w.army != null && !w.army.here) w.army.men = Math.min(w.army.full, w.army.men + Math.max(1, w.army.full / 8));
        if (w.section > 0 && w.fight >= 0 && day - w.fight >= 2) {                               // nobody has come any more
            w.section--;
            w.city = CivilRules.city(RRConfig.CIVIL_STRENGTH.get(), friends(p));
            w.fight = day;
            tell(p, t("regained." + w.section).withStyle(ChatFormatting.RED));
        }
        if (day < w.strike || w.section > 0) return;
        List<ColonyAccess.ColonyInfo> own = colonies(p);
        if (own.isEmpty() || CampaignService.against(level, own.getFirst().id())) return;
        int men = CivilRules.strike(men(p, w, Side.ROME), RRConfig.CIVIL_STRENGTH.get());
        if (CampaignService.launch(level, rome, own.getFirst(), men).isPresent()) w.strike = day + CivilRules.STRIKE_EVERY;
    }

    private static void reign(ServerLevel level, ServerPlayer p, War w, Member m, long day, Random rnd) {
        String own = DiplomacyService.playerFaction(p).orElse(null);
        if (own == null) return;
        if (w.crowned < 0) { w.crowned = w.trouble = day; }                                      // became emperor before all this existed
        // what comes in and what is spent
        DiplomacyState ds = DiplomacyState.get(level);
        int net = net(w);
        if (w.army != null && w.army.near) net = Math.min(net, -CivilRules.spent(w.dole, w.pay, w.court));       // nothing gets into the city
        if (net < 0 && ds.tribute(own) < -net) {
            w.dole = w.pay = w.court = 0;
            tell(p, t("broke").withStyle(ChatFormatting.RED));
        } else ds.addTribute(own, net);
        int[] spent = new int[3];
        spent[Party.OPTIMATES.ordinal()] = w.court;
        spent[Party.POPULARES.ordinal()] = w.dole;
        spent[Party.MILITARES.ordinal()] = w.pay;
        for (Party q : Party.values()) {
            int i = q.ordinal();
            w.mood[i] += CivilRules.mood(w.tax, spent[i], m.favour(q));
            int by = (int) w.mood[i];
            w.mood[i] -= by;
            m.favour(q, by);
        }
        SenateState.get(level).setDirty();
        // promises
        for (General g : General.values()) {
            Tie q = w.tie(g);
            if (q.own > -g.base) q.own -= 0.4;                                                   // gratitude does not last
            q.men = Math.min(g.men, q.men + 1);
            if (!q.promised || q.kept || q.due < 0 || day <= q.due) continue;
            q.promised = false;
            q.own -= 70;
            for (General o : General.values()) if (o != g) w.tie(o).own -= 6;
            tell(p, t("promise.broken", name(g)).withStyle(ChatFormatting.RED));
        }
        news(p, w);
        // trouble
        double factor = RRConfig.CIVIL_USURPERS.get();
        int quiet = (int) (day - w.trouble);
        if (w.army != null) {
            if (!w.army.near && day - w.army.since >= CivilRules.PATIENCE) {
                w.army.near = true;
                w.army.settled = false;
                CivilBattle.withdraw(level, w);
                if (w.army.camp != null) { CivilState.get(level).left.add(w.army.camp); w.army.camp = null; }
                w.army.at = before(level, p);
                for (Party q : Party.values()) m.favour(q, -8);
                tell(p, t("usurper.near", name(w.army.captain), w.army.at.getX(), w.army.at.getZ()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            }
            return;
        }
        var worst = leans(p, w).entrySet().stream().min(Map.Entry.comparingByValue()).orElseThrow();
        if (rnd.nextDouble() < CivilRules.usurper(worst.getValue(), m.favour(Party.MILITARES), quiet, factor)) { rises(level, p, w, worst.getKey(), day, rnd); return; }
        if (!AffairService.on(level) || AffairService.waiting(p)) return;
        if (rnd.nextDouble() < CivilRules.plot(m.favour(Party.OPTIMATES), w.lists, quiet, factor)) { w.trouble = day; AffairService.begin(p, Affair.CONSPIRACY); }
        else if (m.favour(Party.POPULARES) <= -20 && rnd.nextDouble() < 0.12 * factor) { w.trouble = day; AffairService.begin(p, Affair.RIOT); }
    }

    static int net(War w) {
        int shares = 0;
        for (General g : General.values()) if (g.want == Want.PROVINCE && w.tie(g).kept) shares++;
        return CivilRules.income(w.tax, shares) - CivilRules.spent(w.dole, w.pay, w.court);
    }

    /** A general has himself proclaimed emperor by his soldiers, some way from Rome, beside a province if there is one. */
    static void rises(ServerLevel level, ServerPlayer p, War w, General g, long day, Random rnd) {
        Capital rome = CapitalService.rome(level);
        String f = outlaws(level, p);
        if (rome == null || f == null) return;
        Army a = new Army();
        a.captain = g;
        a.faction = f;
        a.since = day;
        a.full = a.men = CivilRules.rising(w.tie(g).men, RRConfig.CIVIL_STRENGTH.get());
        BlockPos c = rome.site;
        String near = "";
        var towns = DiplomacyService.playerFaction(p).map(own -> ProvinceService.of(level, own)).orElse(List.of()).stream()
                .filter(s -> Math.hypot(s.center().getX() - c.getX(), s.center().getZ() - c.getZ()) < 1600).toList();
        if (!towns.isEmpty()) {
            SettlementState s = towns.get(rnd.nextInt(towns.size()));
            double dx = c.getX() - s.center().getX(), dz = c.getZ() - s.center().getZ(), l = Math.max(1, Math.hypot(dx, dz));
            a.at = s.center().offset((int) (dx / l * 150), 0, (int) (dz / l * 150));
            near = s.name();
            ProvinceService.change(level, s.id(), "unrest", 20);
        } else {
            var land = RoadService.land(level);
            for (int i = 0; i < 40; i++) {
                double t = rnd.nextDouble() * Math.PI * 2, r = rome.definition().radius() + 220 + rnd.nextInt(220);
                int x = c.getX() + (int) (Math.cos(t) * r), z = c.getZ() + (int) (Math.sin(t) * r);
                a.at = new BlockPos(x, c.getY(), z);
                if (land.roughWater(x, z) == Integer.MIN_VALUE) break;
            }
        }
        w.army = a;
        w.trouble = day;
        w.tie(g).known = Side.ROME;
        CivilState.get(level).setDirty();
        CivilBattle.title(p, t("usurper.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), name(g));
        tell(p, (near.isEmpty() ? t("usurper", name(g), a.men, a.at.getX(), a.at.getZ(), CivilRules.PATIENCE) : t("usurper.town", name(g), a.men, a.at.getX(), a.at.getZ(), CivilRules.PATIENCE, near)).withStyle(ChatFormatting.RED).append(" ").append(button()));
        level.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.4f, 0.8f);
        DiplomacyState.get(level).addChronicle(day, "rebuildrome.chronicle.usurper", "#" + key(g));
        RebuildRome.LOGGER.info("[Civil] {} rises with {} men at {}", g, a.men, a.at.toShortString());
    }

    // ------------------------------------------------------------------ every second

    /** Tests: a player who is not in the list. */
    public static ServerPlayer observer;

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 3) return;
        ServerLevel level = event.getServer().overworld();
        CivilState st = CivilState.get(level);
        if (!st.left.isEmpty()) st.left.removeIf(b -> {
            if (!ArmyCamp.loaded(level, b)) return false;
            ArmyCamp.strike(level, b);
            st.setDirty();
            return true;
        });
        for (War w : st.all()) {
            ServerPlayer p = observer != null && observer.getUUID().equals(w.player) ? observer : event.getServer().getPlayerList().getPlayer(w.player);
            CivilBattle.tick(level, w, p);
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) { CivilBattle.clear(); }

    /** There is fighting in the streets of Rome. */
    public static boolean fighting(ServerLevel level) { return CivilState.get(level).all().stream().anyMatch(CivilBattle::fight); }

    /** One line for his desk: the war, or the empire; null = neither. */
    public static Component line(ServerPlayer p) {
        if (!on(p.server.overworld())) return null;
        War w = war(p);
        if (w.army != null) return t(w.on ? "line.field" : w.army.near ? "line.near" : "line.usurper", name(w.army.captain), w.army.men, w.army.at.getX(), w.army.at.getZ());
        if (w.on) return t("state.city." + w.section);
        return SenateService.member(p).emperor ? t("line.empire", net(w)) : null;
    }

    public static boolean pressing(ServerPlayer p) { return war(p).army != null; }

    /** Somebody who is here fights against the senate. */
    public static boolean troubled(ServerLevel level) { return CivilState.get(level).all().stream().anyMatch(w -> w.on && level.getServer().getPlayerList().getPlayer(w.player) != null); }

    /** Rome's guards are the business of the war, not of its daily roll call. */
    public static boolean holds(ServerLevel level, SettlementState s) { return SenateService.isRome(s) && CivilState.get(level).all().stream().anyMatch(w -> w.on && (w.gate >= 0 || w.section > 0)); }

    /** As long as the war is on, the forum alone does not make an emperor. */
    public static boolean contested(ServerLevel level, SettlementState s, ServerPlayer p) { return SenateService.isRome(s) && on(level) && war(p).on; }

    // ------------------------------------------------------------------ the page

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.server.registryAccess()); }

    /** He may write to generals from the praetorship on. */
    static boolean known(Member m) { return m.office >= Office.PRAETOR.ordinal() || m.emperor || m.crossed; }

    private static Component want(ServerPlayer p, General g) {
        return switch (g.want) {
            case GOLD -> t("want.gold", Pace.price(CivilRules.GOLD));
            case OFFICE -> t("want.office", CivilRules.OFFICE_OPTIMATES, CivilRules.OFFICE_POPULARES);
            case PROVINCE -> t("want.province", (int) (CivilRules.PROVINCE_SHARE * 100));
            case LAND -> {
                MutableComponent c = Component.empty();
                CivilRules.LAND.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> c.append(c.getSiblings().isEmpty() ? "" : ", ").append(e.getValue() + " ").append(new ItemStack(item(e.getKey())).getHoverName()).append(" (" + stock(p, item(e.getKey())) + ")"));
                yield t("want.land", c);
            }
            case TRIUMPH -> t("want.triumph", Pace.price(CivilRules.TRIUMPH));
        };
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }

    private static int stock(ServerPlayer p, Item item) {
        int n = p.getInventory().countItem(item);
        for (var c : colonies(p)) n += Integrations.colonies().countInStorage(p.server.overworld(), c.id(), item);
        return n;
    }

    private static boolean able(ServerPlayer p, General g) {
        if (p.getAbilities().instabuild) return true;
        return switch (g.want) {
            case GOLD -> stock(p, RRRegistries.DENARIUS.get()) >= Pace.price(CivilRules.GOLD);
            case TRIUMPH -> stock(p, RRRegistries.DENARIUS.get()) >= Pace.price(CivilRules.TRIUMPH);
            case LAND -> CivilRules.LAND.entrySet().stream().allMatch(e -> stock(p, item(e.getKey())) >= e.getValue());
            default -> true;
        };
    }

    private static void take(ServerPlayer p, Item item, int count) {
        if (p.getAbilities().instabuild) return;
        int left = count - p.getInventory().clearOrCountMatchingItems(s -> s.is(item), count, p.inventoryMenu.getCraftSlots());
        for (var c : colonies(p)) if (left > 0) left -= Integrations.colonies().takeFromStorage(p.server.overworld(), c.id(), item, left);
    }

    public static boolean open(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) { p.displayClientMessage(t("off").withStyle(ChatFormatting.YELLOW), true); return false; }
        War w = war(p);
        Member m = SenateService.member(p);
        long day = DiplomacyService.day(level);
        CompoundTag tag = new CompoundTag();
        var leans = leans(p, w);
        boolean spy = ExpertService.level(p, Craft.SPY) > 0;
        ListTag l = new ListTag();
        for (General g : General.values()) {
            Tie q = w.tie(g);
            boolean sure = w.on || m.emperor || spy || g.figure != null && FigureService.regard(p, g.figure) >= 40;
            double noise = sure ? 0 : new Random(level.getSeed() ^ g.ordinal() * 977L ^ day / 3).nextDouble() * 28 - 14, lean = Math.clamp(leans.get(g) + noise, -100, 100);
            CompoundTag c = new CompoundTag();
            c.putString("id", g.id());
            c.putString("name", json(p, name(g)));
            c.putInt("men", q.men);
            c.putInt("lean", (int) Math.round(lean));
            c.putBoolean("sure", sure);
            c.putString("side", CivilRules.side(lean).name());
            c.putBoolean("rival", rival(p, g));
            c.putInt("present", Pace.price(CivilRules.present(q.gifts)));
            c.putInt("wait", (int) Math.max(0, q.letter + CivilRules.LETTERS - day));
            c.putBoolean("promised", q.promised);
            c.putBoolean("kept", q.kept);
            c.putInt("due", q.due < 0 ? -1 : (int) Math.max(0, q.due - day));
            c.putString("want", json(p, want(p, g)));
            c.putBoolean("able", able(p, g));
            c.putBoolean("rises", w.army != null && !w.army.faction.isEmpty() && w.army.captain == g);
            l.add(c);
        }
        tag.put("generals", l);
        tag.putBoolean("known", known(m));
        tag.putBoolean("on", w.on);
        tag.putBoolean("emperor", m.emperor);
        tag.putInt("office", m.office);
        tag.putInt("won", w.won);
        tag.putInt("lost", w.lost);
        tag.putInt("mercy", Pace.price(mercy(p, io.github.iixtapout.rebuildrome.senate.Rubicon.MERCY)));
        tag.putInt("strike", CivilRules.field(men(p, w, Side.ROME), RRConfig.CIVIL_STRENGTH.get()));
        tag.putInt("allies", CivilRules.allies(men(p, w, Side.YOURS)));
        if (w.on || m.emperor) {
            MutableComponent s;
            if (w.army != null) {
                Army a = w.army;
                int far = (int) Math.hypot(a.at.getX() - p.getX(), a.at.getZ() - p.getZ());
                s = t(a.faction.isEmpty() ? "state.field" : a.near ? "state.near" : "state.usurper", name(a.captain), a.men, a.at.getX(), a.at.getZ(), far, Component.translatable("rebuildrome.compass." + RaidService.compass(a.at.getX() - p.getBlockX(), a.at.getZ() - p.getBlockZ())),
                        Math.max(0, a.since + CivilRules.PATIENCE - day));
            } else s = w.on ? t("state.city." + w.section) : t("state.quiet");
            tag.putString("state", json(p, s));
            tag.putInt("section", w.army != null ? -1 : w.section);
        }
        if (m.emperor) {
            tag.putIntArray("rule", new int[]{w.tax, w.dole, w.pay, w.court});
            tag.putInt("net", net(w));
            tag.putIntArray("favour", m.favour);
            tag.putInt("tribute", DiplomacyService.playerFaction(p).map(f -> DiplomacyState.get(level).tribute(f)).orElse(0));
            tag.putInt("reign", (int) Math.max(0, day - w.crowned));
            tag.putBoolean("lists", w.lists);
        }
        tag.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        return RomeNetwork.page(p, "civil", tag);
    }

    /** {@code civil}, {@code civil gift|promise|keep <general>}, {@code civil tax|dole|pay|court <0–2>}, {@code civil collect}. */
    public static boolean act(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return false;
        War w = war(p);
        Member m = SenateService.member(p);
        if (a.length < 2) return open(p);
        long day = DiplomacyService.day(level);
        General g = a.length > 2 ? General.of(a[2]) : null;
        switch (a[1]) {
            case "gift" -> {
                Tie q = g == null ? null : w.tie(g);
                if (q == null || !known(m) || day - q.letter < CivilRules.LETTERS || w.army != null && !w.army.faction.isEmpty() && w.army.captain == g) return false;
                int price = Pace.price(CivilRules.present(q.gifts));
                if (!p.getAbilities().instabuild && p.getInventory().countItem(RRRegistries.DENARIUS.get()) < price) { p.displayClientMessage(Component.translatable("rebuildrome.diplomacy.no_money", price).withStyle(ChatFormatting.RED), true); return false; }
                if (!p.getAbilities().instabuild) p.getInventory().clearOrCountMatchingItems(s -> s.is(RRRegistries.DENARIUS.get()), price, p.inventoryMenu.getCraftSlots());
                q.own += CivilRules.pleased(q.gifts++);
                q.letter = day;
                if (g.figure != null && FigureService.on(level)) FigureService.like(p, g.figure, 3);
                tell(p, Component.translatable(g.key("thanks")).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
                if (w.on) news(p, w);
            }
            case "promise" -> {
                Tie q = g == null ? null : w.tie(g);
                if (q == null || !known(m) || q.promised || q.kept || m.emperor || rival(p, g)) return false;
                q.promised = true;
                q.own += CivilRules.PROMISE;
                tell(p, t("promised", name(g)).withStyle(ChatFormatting.GOLD));
                if (w.on) news(p, w);
            }
            case "keep" -> {
                Tie q = g == null ? null : w.tie(g);
                if (q == null || !m.emperor || !q.promised || q.kept || !able(p, g)) return false;
                switch (g.want) {
                    case GOLD -> take(p, RRRegistries.DENARIUS.get(), Pace.price(CivilRules.GOLD));
                    case TRIUMPH -> take(p, RRRegistries.DENARIUS.get(), Pace.price(CivilRules.TRIUMPH));
                    case LAND -> CivilRules.LAND.forEach((i, n) -> take(p, item(i), n));
                    case OFFICE -> { m.favour(Party.OPTIMATES, -CivilRules.OFFICE_OPTIMATES); m.favour(Party.POPULARES, -CivilRules.OFFICE_POPULARES); SenateState.get(level).setDirty(); }
                    case PROVINCE -> {}
                }
                q.kept = true;
                q.own += 15;
                for (General o : General.values()) if (o != g) w.tie(o).own += 3;
                tell(p, t("kept", name(g)).withStyle(ChatFormatting.GOLD));
            }
            case "tax", "dole", "pay", "court" -> {
                if (!m.emperor || a.length < 3) return false;
                int v = Math.clamp(Integer.parseInt(a[2]), 0, 2);
                switch (a[1]) { case "tax" -> w.tax = v; case "dole" -> w.dole = v; case "pay" -> w.pay = v; default -> w.court = v; }
            }
            case "collect" -> {
                String own = DiplomacyService.playerFaction(p).orElse(null);
                if (own == null) return false;
                int n = DiplomacyState.get(level).takeTribute(own);
                if (n > 0) p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), n));
            }
            default -> { return false; }
        }
        CivilState.get(level).setDirty();
        return open(p);
    }

    /** A victory over a foreign town: soldiers notice. */
    public static void glory(ServerPlayer p) {
        if (!on(p.server.overworld())) return;
        War w = war(p);
        for (General g : General.values()) w.tie(g).own += g.party == Party.MILITARES ? 6 : 3;
        CivilState.get(p.server.overworld()).setDirty();
    }

    static List<UUID> men(War w) {
        List<UUID> l = new ArrayList<>(w.allies);
        if (w.army != null) l.addAll(w.army.soldiers);
        w.guards.values().forEach(l::addAll);
        return l;
    }
}
