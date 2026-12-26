package io.github.iixtapout.rebuildrome.rome.figures;

import io.github.iixtapout.rebuildrome.arena.ArenaService;
import io.github.iixtapout.rebuildrome.chronicle.ChronicleText;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.domus.DomusRules;
import io.github.iixtapout.rebuildrome.rome.figures.FigureState.Guest;
import io.github.iixtapout.rebuildrome.rome.figures.FigureState.Tie;
import io.github.iixtapout.rebuildrome.rome.life.Calendar;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.senate.SenateState.Member;
import io.github.iixtapout.rebuildrome.skill.SkillService;
import io.github.iixtapout.rebuildrome.tomb.TombService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** What one can do on somebody's page: talk, give, invite, ask; and what only this one has to offer. */
final class Favours {
    private Favours() {}

    /** @param deed does it and returns what he says to it */
    record Choice(String id, Component label, Component hint, boolean on, Supplier<Component> deed) {}

    private static Component t(String key, Object... args) { return Component.translatable("rebuildrome.figure." + key, args); }

    static List<Choice> choices(ServerPlayer p, Figure f) {
        ServerLevel level = p.server.overworld();
        Guest g = FigureService.guest(p);
        Tie t = g.tie(f);
        long day = DiplomacyService.day(level);
        boolean senate = SenateService.on(level);
        Member m = senate ? SenateService.member(p) : null;
        int office = m == null ? 0 : m.office, coins = p.getInventory().countItem(RRRegistries.DENARIUS.get());
        boolean free = p.getAbilities().instabuild;
        List<Choice> out = new ArrayList<>();
        if (Oaths.sworn(p, f)) return out;                                           // he goes with the player now
        out.add(new Choice("talk", t("talk"), t(day - t.talk >= FigureRules.TALK_DAYS ? "talk.hint" : "talk.again"), true, () -> {
            if (day - t.talk >= FigureRules.TALK_DAYS) { t.talk = day; t.regard = FigureRules.regard(t.regard + FigureRules.TALK); }
            return rumour(p, f, g, m);
        }));
        // gifts
        int price = FigureService.price(p, 10 + 5 * office), wait = (int) (FigureRules.GIFT_DAYS - (day - t.gift));
        int by = FigureRules.gift(t.regard, false, price), liked = FigureRules.gift(t.regard, true, 0);
        out.add(new Choice("gift", t("gift", price), wait > 0 ? t("wait", wait) : t("gift.hint", by), wait <= 0 && (free || coins >= price), () -> {
            take(p, RRRegistries.DENARIUS.get(), price);
            t.gift = day;
            FigureService.remember(p, f, by, "gift", String.valueOf(price));
            return Component.translatable(f.key("thanks"));
        }));
        ItemStack like = FigureService.gift(f);
        int have = p.getInventory().countItem(like.getItem());
        if (g.known.contains(f) || have >= f.amount) out.add(new Choice("like", t("like", f.amount, like.getHoverName()), wait > 0 ? t("wait", wait) : have < f.amount && !free ? t("like.missing", have, f.amount) : t("gift.hint", liked), wait <= 0 && (free || have >= f.amount), () -> {
            take(p, like.getItem(), f.amount);
            t.gift = day;
            g.known.add(f);
            FigureService.remember(p, f, liked, "like", "#" + like.getDescriptionId());
            return Component.translatable(f.key("delighted"));
        }));
        // dinner in the player's own house
        int table = FigureService.room(p, DomusRules.Piece.TRICLINIUM);
        if (table > 0) {
            int meal = FigureService.price(p, 12), rest = (int) (FigureRules.DINNER_DAYS - (day - t.dinner));
            boolean hates = t.regard <= FigureRules.ENEMY;
            out.add(new Choice("dine", t("dine", meal), hates ? t("dine.never") : rest > 0 ? t("wait", rest) : t("gift.hint", FigureRules.DINNER + 3 * table), !hates && rest <= 0 && (free || coins >= meal), () -> {
                take(p, RRRegistries.DENARIUS.get(), meal);
                t.dinner = day;
                FigureService.remember(p, f, FigureRules.DINNER + 3 * table, "dinner");
                return t("dine.done");
            }));
        }
        int next = (int) (FigureRules.FAVOUR_DAYS - (day - t.favour));
        // votes
        if (f.votes > 0 && m != null && m.ballot != null && f != g.rival)
            out.add(new Choice("vote", t("vote", f.votes), g.sworn.contains(f) ? t("vote.sworn") : t.regard < 15 ? t("needs", 15) : next > 0 ? t("wait", next) : t("vote.hint"), !g.sworn.contains(f) && t.regard >= 15 && next <= 0, () -> {
                g.sworn.add(f);
                t.favour = day;
                t.regard = FigureRules.regard(t.regard - 4);
                return Component.translatable(f.key("swears"));
            }));
        if (f == g.rival && m != null && m.ballot != null && m.ballot.motion == null) {
            int cost = FigureService.price(p, (int) ((40 + 25 * office) * (t.regard >= 15 ? 0.6 : 1)));
            out.add(new Choice("steps", t("steps", cost), g.steps ? t("steps.done") : t.regard < -20 ? t("needs", -20) : t("steps.hint", FigureService.against(p, m)), !g.steps && t.regard >= -20 && (free || coins >= cost), () -> {
                take(p, RRRegistries.DENARIUS.get(), cost);
                g.steps = true;
                g.power = FigureRules.power(g.power + 6);
                return t("steps.said");
            }));
        }
        special(p, f, g, t, m, day, next, coins, free, out);
        return out;
    }

    private static Choice favour(String id, Figure f, Tie t, int needs, int next, int price, int coins, boolean free, Supplier<Component> deed, long day, ServerPlayer p, Object... args) {
        Component label = price > 0 ? Component.translatable(f.key(id), price) : Component.translatable(f.key(id));
        return new Choice(id, label, t.regard < needs ? t("needs", needs) : next > 0 ? t("wait", next) : Component.translatable(f.key(id + ".hint"), args), t.regard >= needs && next <= 0 && (free || coins >= price), () -> {
            if (price > 0) take(p, RRRegistries.DENARIUS.get(), price);
            t.favour = day;
            return deed.get();
        });
    }

    private static void special(ServerPlayer p, Figure f, Guest g, Tie t, Member m, long day, int next, int coins, boolean free, List<Choice> out) {
        switch (f) {
            case VARRO, RULLUS, GALLUS -> {
                if (m == null || f == g.rival || m.crossed) return;
                out.add(new Choice("speak", t("speak"), t.regard < 30 ? t("needs", 30) : next > 0 ? t("wait", next) : t("speak.hint"), t.regard >= 30 && next <= 0, () -> {
                    t.favour = day;
                    m.standing(2);
                    m.favour(f.party, 3);
                    return Component.translatable(f.key("speaks"));
                }));
            }
            case SCAEVA, DENTATUS -> Oaths.choices(p, f, coins, free, out);
            case CORVUS -> {
                Oaths.pawned(p, t.regard, coins, free, out);
                if (g.debt > 0) {
                    int debt = g.debt;
                    out.add(new Choice("repay", Component.translatable(f.key("repay"), debt), Component.translatable(f.key("repay.hint"), Math.max(0, g.due - day)), free || coins >= debt, () -> {
                        take(p, RRRegistries.DENARIUS.get(), debt);
                        g.debt = 0;
                        FigureService.remember(p, f, day <= g.due ? 4 : 1, "repaid");
                        return Component.translatable(f.key("repaid"));
                    }));
                } else {
                    int sum = Pace.reward(80 + 40 * (m == null ? 0 : m.office)), back = (int) Math.ceil(sum * (t.regard >= FigureRules.FRIEND ? 1.1 : 1.25));
                    out.add(new Choice("loan", Component.translatable(f.key("loan"), sum), t.regard < -10 ? t("needs", -10) : Component.translatable(f.key("loan.hint"), back), t.regard >= -10, () -> {
                        p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), sum));
                        g.debt = back;
                        g.due = day + 8;
                        return Component.translatable(f.key("lends"), back);
                    }));
                }
            }
            case MESSALLA -> out.add(favour("advice", f, t, 10, next, 0, coins, free, () -> { SkillService.gain(p, 15); return Component.translatable(f.key("advice.said." + p.getRandom().nextInt(4))); }, day, p));
            case NASO -> {
                if (m == null || m.ballot == null) return;
                int price = FigureService.price(p, 25);
                out.add(new Choice("speech", Component.translatable(f.key("speech"), price), Component.translatable(f.key(g.speech > 0 ? "speech.has" : "speech.hint")), g.speech == 0 && (free || coins >= price), () -> {
                    take(p, RRRegistries.DENARIUS.get(), price);
                    g.speech = t.regard >= FigureRules.FRIEND ? 14 : 10;
                    return Component.translatable(f.key("speech.said"));
                }));
            }
            case LIVILLA -> out.add(favour("feast", f, t, 5, next, FigureService.price(p, 35), coins, free, () -> {
                for (Figure o : Figure.values()) if (o.party != null && o != g.rival && o != f) { g.tie(o).met = true; g.tie(o).regard = FigureRules.regard(g.tie(o).regard + 4); }
                return Component.translatable(f.key("feast.said"));
            }, day, p));
            case AURELIA -> {
                if (io.github.iixtapout.rebuildrome.rome.trade.TradeService.on(p.server.overworld())) out.add(new Choice("trade", Component.translatable(f.key("trade")), Component.translatable(f.key("trade.hint")), true, () -> { io.github.iixtapout.rebuildrome.rome.trade.TradeService.act(p, new String[]{"trade"}); return null; }));
                out.add(favour("crate", f, t, 10, next, FigureService.price(p, 14), coins, free, () -> {
                ItemStack[] goods = {new ItemStack(Items.LAPIS_LAZULI, 24), new ItemStack(Items.QUARTZ, 32), new ItemStack(Items.AMETHYST_SHARD, 16), new ItemStack(Items.GLOWSTONE_DUST, 24), new ItemStack(Items.INK_SAC, 24), new ItemStack(Items.HONEYCOMB, 24), new ItemStack(Items.SPONGE, 3), new ItemStack(Items.TERRACOTTA, 48)};
                for (int k = 0; k < 2; k++) p.getInventory().placeItemBackInInventory(goods[(p.getRandom().nextInt(goods.length / 2) * 2 + k)]);
                return Component.translatable(f.key("crate.said"));
            }, day, p));
            }
            case BROCCHUS -> {
                out.add(new Choice("arena", Component.translatable(f.key("arena")), Component.translatable(f.key("arena.hint")), true, () -> { ArenaService.open(p, ArenaService.ROME); return null; }));
                if (io.github.iixtapout.rebuildrome.rome.ludus.LudusService.on(p.server.overworld())) out.add(new Choice("ludus", Component.translatable(f.key("ludus")), Component.translatable(f.key("ludus.hint")), true, () -> { io.github.iixtapout.rebuildrome.rome.ludus.LudusService.open(p); return null; }));
            }
            case CORNELIA -> out.add(favour("bless", f, t, 0, next, FigureService.price(p, 8), coins, free, () -> {
                p.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 1200, 0));
                p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 20 * 1200, t.regard >= FigureRules.FRIEND ? 1 : 0));
                p.heal(8);
                return Component.translatable(f.key("bless.said"));
            }, day, p));
            case APOLLONIOS -> {
                if (io.github.iixtapout.rebuildrome.rome.traces.TraceService.on(p.server.overworld())) out.add(new Choice("traces", Component.translatable(f.key("traces")), Component.translatable(f.key("traces.hint")), true, () -> { io.github.iixtapout.rebuildrome.rome.traces.TraceService.act(p, new String[]{"trace"}); return null; }));
                out.add(new Choice("house", Component.translatable(f.key("house")), Component.translatable(f.key(t.regard < 15 ? "house.none" : t.regard < FigureRules.FRIEND ? "house.some" : "house.most")), false, () -> null));
            }
            case SYRUS -> {
                if (io.github.iixtapout.rebuildrome.rome.places.PlaceService.on(p.server.overworld())) out.add(new Choice("tavern", Component.translatable(f.key("tavern")), Component.translatable(f.key("tavern.hint")), true, () -> { io.github.iixtapout.rebuildrome.rome.places.PlaceService.open(p, io.github.iixtapout.rebuildrome.rome.places.Haunt.TAVERN); return null; }));
                out.add(favour("rumour", f, t, -20, next, FigureService.price(p, 18), coins, free, () -> TombService.reveal(p)
                    .map(at -> (Component) Component.translatable(f.key("rumour.said"), (int) Math.hypot(at.getX() - p.getX(), at.getZ() - p.getZ()), Component.translatable("rebuildrome.compass." + io.github.iixtapout.rebuildrome.military.raid.RaidService.compass(at.getX() - p.getBlockX(), at.getZ() - p.getBlockZ()))))
                    .orElseGet(() -> { p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), FigureService.price(p, 18))); return Component.translatable(f.key("rumour.none")); }), day, p));
            }
        }
    }

    /** Something true: how the senate thinks, what the rival is worth, what pleases somebody else, what tomorrow brings, what has happened in the world. */
    private static Component rumour(ServerPlayer p, Figure f, Guest g, Member m) {
        ServerLevel level = p.server.overworld();
        var rnd = p.getRandom();
        List<Supplier<Component>> can = new ArrayList<>();
        can.add(() -> Component.translatable(f.key("about." + rnd.nextInt(2))));
        can.add(() -> Component.translatable(f.key("about." + rnd.nextInt(2))));
        if (f != g.rival) {
            if (g.rival != null && m != null && !g.steps && FigureService.against(p, m) > 0) can.add(() -> t("hint.rival", FigureService.name(g.rival), FigureService.against(p, m)));
            List<Figure> secret = new ArrayList<>();
            for (Figure o : Figure.values()) if (o != f && !g.known.contains(o)) secret.add(o);
            if (!secret.isEmpty()) for (int k = 0; k < (f == Figure.SYRUS || f == Figure.LIVILLA ? 4 : 1); k++) can.add(() -> {
                Figure o = secret.get(rnd.nextInt(secret.size()));
                g.known.add(o);
                return t("hint.likes", FigureService.name(o), FigureService.gift(o).getHoverName());
            });
            if (f.votes > 0 && m != null && m.ballot != null) can.add(() -> t("hint.votes", SenateService.expected(p)));
        }
        can.add(() -> t("hint.tomorrow", Component.translatable(RomeDays.tomorrow(level).key())));
        List<DiplomacyState.ChronicleEntry> news = DiplomacyState.get(level).chronicle();
        if (!news.isEmpty()) can.add(() -> {
            var e = news.get(news.size() - 1 - rnd.nextInt(Math.min(4, news.size())));
            return Component.translatable("rebuildrome.life.news." + rnd.nextInt(3), ChronicleText.line(e.key(), e.args()));
        });
        return can.get(rnd.nextInt(can.size())).get();
    }

    static void take(ServerPlayer p, Item item, int count) {
        if (p.getAbilities().instabuild) return;
        int left = count;
        for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.is(item)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
    }
}
