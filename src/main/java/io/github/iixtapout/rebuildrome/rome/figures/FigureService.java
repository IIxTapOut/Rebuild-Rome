package io.github.iixtapout.rebuildrome.rome.figures;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.domus.DomusRules;
import io.github.iixtapout.rebuildrome.domus.DomusService;
import io.github.iixtapout.rebuildrome.life.Place;
import io.github.iixtapout.rebuildrome.rome.figures.FigureState.Guest;
import io.github.iixtapout.rebuildrome.rome.figures.FigureState.Memory;
import io.github.iixtapout.rebuildrome.rome.figures.FigureState.Tie;
import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Office;
import io.github.iixtapout.rebuildrome.senate.SenateRules.Party;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState.Member;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The people of Rome one knows by name (docs/systeme/roemer.md): what they think of a player, what he can do for them and they for
 * him, and the one who wants the same offices as he does.
 */
public final class FigureService {
    private FigureService() {}

    /** Are they about at all? */
    public static boolean on(ServerLevel level) { return RRConfig.ROME_FIGURES.get() && CapitalService.rome(level) != null; }

    public static Guest guest(ServerPlayer p) { return FigureState.get(p.server.overworld()).of(p.getUUID()); }

    public static int regard(ServerPlayer p, Figure f) { return guest(p).tie(f).regard; }

    public static Figure rival(ServerPlayer p) { return guest(p).rival; }

    /** Something has come out that does his rival no good. */
    public static void weaken(ServerPlayer p, int by) {
        Guest g = guest(p);
        g.power = FigureRules.power(g.power - by);
        dirty(p);
    }

    /** They have spoken with each other in the baths. */
    public static void spoke(ServerPlayer p, Figure f, int by, String topic) {
        meet(p, f);
        remember(p, f, by, "bath", "#rebuildrome.topic." + topic);
    }

    /** A small kindness nobody keeps in mind for long. */
    public static void like(ServerPlayer p, Figure f, int by) {
        Tie t = guest(p).tie(f);
        t.regard = FigureRules.regard(t.regard + by);
        dirty(p);
    }

    public static MutableComponent name(Figure f) { return Component.translatable(f.key("")); }

    private static void dirty(ServerPlayer p) { FigureState.get(p.server.overworld()).setDirty(); }

    /** He will not forget that: {@code by} regard, and a line for his memory ({@code rebuildrome.memory.<what>}). */
    public static void remember(ServerPlayer p, Figure f, int by, String what, String... args) {
        Tie t = guest(p).tie(f);
        int was = FigureRules.mood(t.regard);
        t.regard = FigureRules.regard(t.regard + by);
        t.remember(new Memory(DiplomacyService.day(p.server.overworld()), what, List.of(args), by));
        dirty(p);
        int now = FigureRules.mood(t.regard);
        if (now != was && (now == 3 || now == 0)) p.sendSystemMessage(Component.translatable("rebuildrome.figure.becomes." + (now == 3 ? "friend" : "enemy"), name(f)).withStyle(now == 3 ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    // ------------------------------------------------------------------ where they are

    private static final int MORNING = 700, NOON = 4600, EVENING = 8600, NIGHT = 13000;

    /** Building somebody is near at this hour, "" when he is at home or in the Curia. */
    public static String where(ServerLevel level, Figure f) {
        if (io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.away(level, f) || Oaths.gone(level, f)) return "";
        int t = (int) Math.floorMod(level.getDayTime(), (long) Calendar.DAY);
        if (f.party != null && RomeDays.running(Calendar.Event.SENATE)) return "";
        if (f == Figure.BROCCHUS && RomeDays.running(Calendar.Event.GAMES)) return "rome:ludi/colosseum";
        if (f == Figure.AURELIA && RomeDays.running(Calendar.Event.MARKET)) return "rome:campus/forum_boarium";
        return t < MORNING || t > NIGHT ? "" : f.haunts[t < NOON ? 0 : t < EVENING ? 1 : 2];
    }

    /** For the crowd of Rome: everybody, with the name over his head; the rival's in red. */
    public static List<Place.Regular> regulars(ServerLevel level) {
        if (!on(level)) return List.of();
        ServerPlayer p = RomeDays.somebody(level);
        Figure rival = p == null ? null : guest(p).rival;
        List<Place.Regular> out = new ArrayList<>();
        for (Figure f : Figure.values()) out.add(new Place.Regular(f.id(), name(f).withStyle(f == rival ? ChatFormatting.RED : ChatFormatting.GOLD), f.wardrobe, f.face, where(level, f)));
        return out;
    }

    /** What he says to a player who comes by. */
    public static Component greeting(ServerPlayer p, String id) {
        Figure f = Figure.of(id);
        if (f == null) return null;
        Tie t = guest(p).tie(f);
        return t.met ? Component.translatable(f.key("greet." + FigureRules.mood(t.regard))) : Component.translatable("rebuildrome.figure.unknown." + p.getRandom().nextInt(3));
    }

    // ------------------------------------------------------------------ in the senate

    /** Votes his friends bring him and his enemies cost him. */
    public static int votes(ServerPlayer p) {
        if (!on(p.server.overworld())) return 0;
        Guest g = guest(p);
        int n = g.speech;
        for (Figure f : Figure.values()) if (f.votes > 0 && !io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.away(p.server.overworld(), f)) n += g.sworn.contains(f) ? f.votes : FigureRules.votes(f.votes, g.tie(f).regard);
        return n;
    }

    /** Votes the rival takes from him in an election; 0 if he does not stand. */
    public static int against(ServerPlayer p, Member m) {
        Guest g = guest(p);
        if (!on(p.server.overworld()) || g.rival == null || g.steps || io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.away(p.server.overworld(), g.rival) || RRConfig.ROME_RIVAL.get() <= 0 || g.tie(g.rival).regard >= FigureRules.FRIEND || g.office > m.office + 1) return 0;
        return FigureRules.against(m.office, g.power, RRConfig.ROME_RIVAL.get());
    }

    /** An election or a motion has been decided. */
    public static void decided(ServerPlayer p, boolean election, boolean won) {
        Guest g = guest(p);
        if (!on(p.server.overworld())) return;
        for (Figure f : g.sworn) remember(p, f, won ? 3 : 0, won ? "won" : "lost");
        g.sworn.clear();
        g.speech = 0;
        if (election && g.rival != null && !g.steps && RRConfig.ROME_RIVAL.get() > 0) {
            Member m = SenateService.member(p);
            if (won) {
                g.power = FigureRules.power(g.power - 15);
                remember(p, g.rival, -12, "beaten", "#rebuildrome.office." + Office.of(m.office).key);
            } else if (g.office <= m.office) {
                rise(p, g, m.office + 1);
                g.power = FigureRules.power(g.power + 10);
            }
        }
        g.steps = false;
        dirty(p);
    }

    private static void rise(ServerPlayer p, Guest g, int office) {
        ServerLevel level = p.server.overworld();
        g.office = Math.min(office, Office.CONSUL.ordinal());
        g.since = DiplomacyService.day(level);
        String key = "rebuildrome.office." + Office.of(g.office).key;
        p.sendSystemMessage(Component.translatable("rebuildrome.rival.rises", name(g.rival), Component.translatable(key)).withStyle(ChatFormatting.RED));
        DiplomacyState.get(level).addChronicle(g.since, "rebuildrome.chronicle.rival_office", "#" + g.rival.key(""), "#" + key);
        dirty(p);
    }

    /** Deeds the senate remembers please or annoy them too. */
    public static void deed(ServerPlayer p, String deed, double times) {
        if (!on(p.server.overworld())) return;
        Guest g = guest(p);
        SenateRules.Worth w = SenateRules.worth(deed);
        for (Figure f : Figure.values()) {
            Tie t = g.tie(f);
            if (!t.met) continue;
            int by = f.party != null && w != null ? FigureRules.deed(w.of(f.party), f == g.rival) : switch (f) {
                case AURELIA -> deed.equals("trades") ? 1 : 0;
                case SCAEVA, DENTATUS -> deed.equals("camps") || deed.equals("victories") ? 1 : 0;
                case BROCCHUS -> deed.equals("arena") ? 2 : deed.equals("hunts") ? 1 : 0;
                case CORNELIA -> deed.equals("monuments") || deed.equals("tombs") ? 1 : 0;
                case APOLLONIOS -> deed.equals("monuments") ? 4 : 0;
                case SYRUS -> deed.equals("camps") || deed.equals("hunts") ? 1 : 0;
                default -> 0;
            };
            if (by == 0 || times < 1 && p.getRandom().nextDouble() > times) continue;
            if (Math.abs(by) >= 2) remember(p, f, by, "deed." + deed); else t.regard = FigureRules.regard(t.regard + by);
        }
        dirty(p);
    }

    // ------------------------------------------------------------------ the days

    /** Once a day for everybody who is here. */
    public static void onNewDay(ServerLevel level, long day) {
        if (!on(level)) return;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (!SenateService.on(level)) continue;
            Member m = SenateService.member(p);
            Guest g = guest(p);
            if (!m.met) continue;
            if (g.rival == null) {
                g.rival = Figure.AMBITIOUS[Math.floorMod(level.getSeed() * 31 + p.getUUID().getLeastSignificantBits(), Figure.AMBITIOUS.length)];
                g.since = day;
                g.tie(g.rival).regard = FigureRules.regard(g.tie(g.rival).regard - 15);
            }
            for (Tie t : g.ties.values()) if (day % 6 == 0) t.regard -= Integer.signum(t.regard) * (Math.abs(t.regard) > 10 ? 1 : 0);       // time heals, and time estranges
            if (RRConfig.ROME_RIVAL.get() > 0) {
                g.power = FigureRules.power(g.power + (day % 3 == 0 ? 1 : 0));
                int to = FigureRules.climbs(g.office, m.office, (int) day, (int) g.since);
                if (to != g.office) rise(p, g, to);
            }
            if (g.debt > 0 && day > g.due) {
                g.debt = (int) Math.ceil(g.debt * 1.15);
                g.due = day + 3;
                remember(p, Figure.CORVUS, -14, "debt");
                p.sendSystemMessage(Component.translatable("rebuildrome.figure.corvus.overdue", g.debt).withStyle(ChatFormatting.RED));
            }
            dirty(p);
        }
    }

    // ------------------------------------------------------------------ speaking with them

    /** The player speaks to somebody. */
    public static void open(ServerPlayer p, Figure f) { page(p, f, null); }

    private static void meet(ServerPlayer p, Figure f) {
        Tie t = guest(p).tie(f);
        if (t.met) return;
        t.met = true;
        if (f.party != null && SenateService.on(p.server.overworld())) t.regard = FigureRules.regard(t.regard + SenateService.member(p).favour(f.party) / 4);
        dirty(p);
    }

    static boolean page(ServerPlayer p, Figure f, Component words) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return false;
        meet(p, f);
        Guest g = guest(p);
        Tie t = g.tie(f);
        CompoundTag c = card(p, f);
        int mood = FigureRules.mood(t.regard);
        c.putString("words", json(p, words != null ? words : Component.translatable(f.key("greet." + mood))));
        ListTag l = new ListTag();
        for (Memory m : t.memories) {
            CompoundTag e = new CompoundTag();
            e.putString("text", json(p, Component.translatable("rebuildrome.memory." + m.key(), m.args().stream().map(s -> s.startsWith("#") ? Component.translatable(s.substring(1)) : Component.literal(s)).toArray())));
            e.putInt("by", m.by());
            e.putLong("ago", DiplomacyService.day(level) - m.day());
            l.add(e);
        }
        c.put("memories", l);
        ListTag choices = new ListTag();
        for (Favours.Choice q : Favours.choices(p, f)) {
            CompoundTag e = new CompoundTag();
            e.putString("id", q.id());
            e.putString("label", json(p, q.label()));
            e.putString("hint", json(p, q.hint()));
            e.putBoolean("on", q.on());
            choices.add(e);
        }
        c.put("choices", choices);
        c.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        return RomeNetwork.page(p, "figure", c);
    }

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.server.registryAccess()); }

    /** What one sees of somebody in the list and on his page. */
    static CompoundTag card(ServerPlayer p, Figure f) {
        ServerLevel level = p.server.overworld();
        Guest g = guest(p);
        Tie t = g.tie(f);
        CompoundTag c = new CompoundTag();
        c.putString("id", f.id());
        c.putInt("regard", t.regard);
        c.putBoolean("met", t.met);
        c.putBoolean("rival", f == g.rival);
        c.putInt("votes", g.sworn.contains(f) ? f.votes : FigureRules.votes(f.votes, t.regard));
        c.putBoolean("sworn", g.sworn.contains(f));
        c.putInt("office", f == g.rival ? g.office : -1);
        String where = where(level, f);
        c.putString("where", Oaths.sworn(p, f) ? "retinue" : io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.away(level, f) ? "province" : where.isEmpty() ? f.party != null && RomeDays.running(Calendar.Event.SENATE) ? "curia" : "home" : where.substring(where.lastIndexOf('/') + 1));
        var at = where.isEmpty() ? null : RomeDays.find(level, f.id());
        if (at != null) {
            c.putInt("far", (int) Math.hypot(at.x - p.getX(), at.z - p.getZ()));
        }
        return c;
    }

    /** Everybody at a glance. */
    public static boolean list(ServerPlayer p) {
        if (!on(p.server.overworld())) return false;
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (Figure f : Figure.values()) l.add(card(p, f));
        t.put("people", l);
        t.putBoolean("here", SenateService.inRome(p));
        t.putInt("votes", votes(p));
        return RomeNetwork.page(p, "people", t);
    }

    /** He has chosen something on somebody's page. */
    public static boolean act(ServerPlayer p, String id, String choice) {
        Figure f = Figure.of(id);
        if (f == null || !on(p.server.overworld())) return false;
        if (choice.equals("find")) return RomeDays.point(p, f.id());
        var man = RomeDays.find(p.server.overworld(), f.id());
        if (!p.getAbilities().instabuild && (man == null || man.distanceTo(p.position()) > 12)) {
            p.displayClientMessage(Component.translatable("rebuildrome.figure.gone", name(f)).withStyle(ChatFormatting.RED), true);
            return false;
        }
        for (Favours.Choice c : Favours.choices(p, f)) if (c.id().equals(choice) && c.on()) {
            Component said = c.deed().get();
            return said == null || page(p, f, said);                                        // null: another page has been opened
        }
        return page(p, f, null);
    }

    // ------------------------------------------------------------------ small things

    static Item item(Figure f) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(f.likes)); }

    static ItemStack gift(Figure f) { return new ItemStack(item(f), f.amount); }

    static int room(ServerPlayer p, DomusRules.Piece r) { return DomusService.room(p, r); }

    static int price(ServerPlayer p, int denarii) { return Math.max(1, Pace.price(denarii)); }

    /** What his friendship with the master builder takes off the price of his house. */
    public static double builder(ServerPlayer p) {
        if (!on(p.server.overworld())) return 1;
        Tie t = guest(p).tie(Figure.APOLLONIOS);
        return !t.met || t.regard < 15 ? 1 : t.regard < FigureRules.FRIEND ? 0.9 : 0.8;
    }
}
