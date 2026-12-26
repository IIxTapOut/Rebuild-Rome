package io.github.iixtapout.rebuildrome.rome.figures;

import io.github.iixtapout.rebuildrome.arena.Arena;
import io.github.iixtapout.rebuildrome.arena.ArenaMatch;
import io.github.iixtapout.rebuildrome.arena.ArenaService;
import io.github.iixtapout.rebuildrome.arena.Gladiator;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.retinue.Legend;
import io.github.iixtapout.rebuildrome.retinue.RetinueRegistry;
import io.github.iixtapout.rebuildrome.retinue.RetinueService;
import io.github.iixtapout.rebuildrome.retinue.RetinueState;
import io.github.iixtapout.rebuildrome.rome.figures.Favours.Choice;
import io.github.iixtapout.rebuildrome.rome.figures.FigureState.Guest;
import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The two bodyguards are men one has to find in Rome and win over (docs/systeme/leibwache.md). Scaeva has pawned his shield, Dentatus only follows
 * somebody who beats him in the Colosseum. Without a Rome in the world both are taken on at home, as before.
 */
public final class Oaths {
    private Oaths() {}

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.oath." + key, args); }

    /** The man for this place in the retinue, null if nobody in Rome belongs there. */
    public static Figure figure(String place) { return place.equals(Legend.SCAEVA.place) ? Figure.SCAEVA : place.equals(Legend.DENTATUS.place) ? Figure.DENTATUS : null; }

    static String place(Figure f) { return f == Figure.SCAEVA ? Legend.SCAEVA.place : f == Figure.DENTATUS ? Legend.DENTATUS.place : ""; }

    /** He is not to be had at home: one has to go to Rome for him. */
    public static boolean inRome(ServerLevel level, String place) { return figure(place) != null && FigureService.on(level); }

    /** He walks beside this player already. */
    public static boolean sworn(ServerPlayer p, Figure f) { return !place(f).isEmpty() && RetinueState.get(p.server).of(p.getUUID(), place(f)) != null; }

    /** He has left the streets of Rome. */
    static boolean gone(ServerLevel level, Figure f) {
        if (place(f).isEmpty()) return false;
        ServerPlayer p = RomeDays.somebody(level);
        return p != null && sworn(p, f);
    }

    public static int step(ServerPlayer p, Figure f) { return FigureService.guest(p).oath.getOrDefault(f, 0); }

    static void step(ServerPlayer p, Figure f, int step) {
        FigureService.guest(p).oath.put(f, step);
        FigureState.get(p.server.overworld()).setDirty();
    }

    /** What the card of the retinue says about somebody one does not have yet. */
    public static Component card(ServerPlayer p, String place) {
        Figure f = figure(place);
        return t("card." + f.id() + "." + step(p, f));
    }

    /** Shows the player where he is; from outside of Rome in which direction it lies. */
    public static void find(ServerPlayer p, String place) {
        Figure f = figure(place);
        ServerLevel level = p.server.overworld();
        if (f == null || !FigureService.on(level)) return;
        if (RomeDays.find(level, f.id()) != null && RomeDays.point(p, f.id())) {
            p.closeContainer();
            p.sendSystemMessage(t("glows", FigureService.name(f)).withStyle(ChatFormatting.GOLD));
            return;
        }
        String where = FigureService.where(level, f);
        if (io.github.iixtapout.rebuildrome.senate.SenateService.inRome(p)) {
            p.sendSystemMessage((where.isEmpty() ? t("asleep", FigureService.name(f)) : t("there", FigureService.name(f), Component.translatable("rebuildrome.figure.at." + where.substring(where.lastIndexOf('/') + 1)))).withStyle(ChatFormatting.GOLD));
            return;
        }
        var c = io.github.iixtapout.rebuildrome.capital.CapitalService.rome(level).site;
        double x = c.getX() - p.getX(), z = c.getZ() - p.getZ();
        p.sendSystemMessage(t("far", FigureService.name(f), (int) Math.hypot(x, z), Component.translatable("rebuildrome.compass." + io.github.iixtapout.rebuildrome.military.raid.RaidService.compass((int) x, (int) z))).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ what one can say to them

    private static Component said(Figure f, String key) { return Component.translatable(f.key(key)); }

    /** On Corvus' page: the shield on his wall. */
    static void pawned(ServerPlayer p, int regard, int coins, boolean free, List<Choice> out) {
        if (step(p, Figure.SCAEVA) != OathRules.TASK || sworn(p, Figure.SCAEVA)) return;
        int price = FigureService.price(p, OathRules.pawn(regard));
        out.add(new Choice("shield", Component.translatable(Figure.CORVUS.key("shield"), price), said(Figure.CORVUS, OathRules.pawn(regard) < OathRules.SHIELD ? "shield.friend" : "shield.hint"), free || coins >= price, () -> {
            Favours.take(p, RRRegistries.DENARIUS.get(), price);
            step(p, Figure.SCAEVA, OathRules.FOUND);
            return said(Figure.CORVUS, "shield.said");
        }));
    }

    static void choices(ServerPlayer p, Figure f, int coins, boolean free, List<Choice> out) {
        int step = step(p, f);
        if (step < OathRules.TASK) {
            out.addFirst(new Choice("tale", said(f, "tale." + step), said(f, "tale." + step + ".hint"), true, () -> { step(p, f, step + 1); return said(f, "tale." + step + ".said"); }));
            return;
        }
        if (step == OathRules.READY) { out.addFirst(join(p, f, coins, free)); return; }
        if (f == Figure.SCAEVA) {
            boolean has = step == OathRules.FOUND;
            out.addFirst(new Choice("shield", said(f, has ? "give" : "shield"), has ? Component.translatable("rebuildrome.figure.gift.hint", OathRules.THANKS) : said(f, "shield.hint"), has, () -> {
                step(p, f, OathRules.READY);
                FigureService.remember(p, f, OathRules.THANKS, "shield");
                return said(f, "give.said");
            }));
            return;
        }
        String no = obstacle(p);
        out.addFirst(new Choice("duel", said(f, "duel"), no == null ? said(f, "duel.hint") : Component.translatable(no), no == null, () -> { challenge(p); return null; }));
    }

    private static Choice join(ServerPlayer p, Figure f, int coins, boolean free) {
        var d = RetinueRegistry.INSTANCE.byId(place(f));
        int price = f == Figure.DENTATUS ? FigureService.price(p, OathRules.WIDOWS) : 0;
        boolean town = d != null && (free || RetinueService.cityTier(p) >= d.cityTier());
        return new Choice("join", Component.translatable(f.key("join"), price), town ? said(f, "join.hint") : Component.translatable(f.key("join.town"), d == null ? "" : Component.translatable(RetinueService.tierKey(d))), town && (free || coins >= price), () -> {
            var at = RomeDays.find(p.server.overworld(), f.id());
            var c = RetinueService.sworn(p, place(f));
            if (c.isEmpty()) return said(f, "greet.2");
            if (price > 0) Favours.take(p, RRRegistries.DENARIUS.get(), price);
            if (at != null) {
                RomeDays.leave(p.server.overworld(), f.id());
                var e = RetinueService.live(p.server, c.get());
                if (e != null && e.level() == p.level() && at.distanceTo(p.position()) < 16) e.moveTo(at.x, at.y, at.z, e.getYRot(), 0);
            }
            return said(f, "join.said");
        });
    }

    // ------------------------------------------------------------------ the ninth duel

    private static final String KIND = "dentatus";
    /** Challenged, but not on the sand yet: the place around the player is still being loaded. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();
    private static final Map<UUID, ServerPlayer> WHO = new HashMap<>();
    private static final Map<UUID, ArenaMatch> RUNNING = new HashMap<>();

    /** Why he cannot be fought right now, null if he can. */
    private static String obstacle(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        Guest g = FigureService.guest(p);
        long time = Math.floorMod(level.getDayTime(), 24000L);
        if (g.duel == DiplomacyService.day(level)) return Figure.DENTATUS.key("duel.again");
        if (RomeDays.colosseum(level) == null || Gladiator.Registry.INSTANCE.get(KIND) == null) return "rebuildrome.ludus.no_arena";
        if (WAITING.containsKey(p.getUUID()) || ArenaService.running(ArenaService.ROME) != null || RomeDays.running(Calendar.Event.GAMES)) return "rebuildrome.ludus.taken";
        if (io.github.iixtapout.rebuildrome.rome.civil.CivilService.fighting(level)) return "rebuildrome.ludus.war";
        return time > 13000 && time < 23000 ? "rebuildrome.ludus.night" : null;
    }

    static boolean challenge(ServerPlayer p) {
        if (obstacle(p) != null) return false;
        var c = RomeDays.colosseum(p.server.overworld()).centre();
        p.closeContainer();
        p.stopRiding();
        p.teleportTo(p.server.overworld(), c.getX() + 0.5, c.getY(), c.getZ() + 0.5, p.getYRot(), 0);
        WAITING.put(p.getUUID(), p.server.getTickCount());
        WHO.put(p.getUUID(), p);
        return true;
    }

    /** For tests and the console. */
    public static boolean duelling(ServerPlayer p) {
        ArenaMatch m = RUNNING.get(p.getUUID());
        return WAITING.containsKey(p.getUUID()) || m != null && ArenaService.runs(m);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty()) return;
        ServerLevel level = event.getServer().overworld();
        for (UUID id : List.copyOf(WAITING.keySet())) {
            ServerPlayer p = WHO.get(id);
            int age = event.getServer().getTickCount() - WAITING.get(id);
            Arena arena = RomeDays.colosseum(level);
            boolean off = p.isRemoved() || arena == null || age > 600;
            if (!off && (age < 15 || !level.isPositionEntityTicking(arena.centre()) || !level.isPositionEntityTicking(arena.lanista()))) continue;
            WAITING.remove(id);
            WHO.remove(id);
            if (off) continue;
            double k = OathRules.strength(FigureService.guest(p).tries);
            ArenaMatch m = ArenaService.together(level, arena, p, List.of(), List.of(new ArenaService.Fighter(Gladiator.Registry.INSTANCE.get(KIND), Legend.DENTATUS.called, k, k)), won -> over(p, won));
            m.audience = RomeDays.gather(level, 0.8);
            RUNNING.put(id, m);
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        WAITING.clear();
        WHO.clear();
        RUNNING.clear();
    }

    private static void over(ServerPlayer p, boolean won) {
        ServerLevel level = p.server.overworld();
        Guest g = FigureService.guest(p);
        g.duel = DiplomacyService.day(level);
        if (won) {
            step(p, Figure.DENTATUS, OathRules.READY);
            FigureService.remember(p, Figure.DENTATUS, OathRules.BEATEN, "ninth");
            DiplomacyState.get(level).addChronicle(g.duel, "rebuildrome.chronicle.ninth", p.getGameProfile().getName());
            SkillService.gain(p, 60);
        } else {
            g.tries++;
            FigureService.like(p, Figure.DENTATUS, OathRules.BRAVE);
        }
        ArenaMatch.show(p, t(won ? "won" : "lost").withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED), t(won ? "won.sub" : "lost.sub"), 90);
        p.sendSystemMessage(t(won ? "won.chat" : "lost.chat").withStyle(won ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }
}
