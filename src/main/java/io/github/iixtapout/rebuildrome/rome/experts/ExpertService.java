package io.github.iixtapout.rebuildrome.rome.experts;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.life.Place;
import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.military.raid.RaidService;
import io.github.iixtapout.rebuildrome.military.raid.RaidState;
import io.github.iixtapout.rebuildrome.military.veteran.VeteranService;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Craft;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Mission;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertRules.Trait;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertState.Employer;
import io.github.iixtapout.rebuildrome.rome.experts.ExpertState.Expert;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.places.Haunt;
import io.github.iixtapout.rebuildrome.rome.places.PlaceService;
import io.github.iixtapout.rebuildrome.scout.ScoutService;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Men who know their trade (docs/systeme/fachleute.md): a centurion, a physician, a master builder, a steward and a spy look for work in the taverns of
 * Rome. Each of them makes something better in all cities of his employer, for a daily wage.
 */
public final class ExpertService {
    private ExpertService() {}

    private static final long DAY = 24000;
    private static final Map<Craft, String[]> NAMES = new EnumMap<>(Map.of(
            Craft.CENTURIO, new String[]{"Gaius Crastinus", "Lucius Vorenus", "Titus Pullo", "Marcus Petronius", "Publius Sextius", "Quintus Fufius", "Lucius Siccius"},
            Craft.MEDICUS, new String[]{"Asklepiades", "Archagathos", "Philinos", "Soranos", "Krateuas", "Antonius Musa", "Eudemos"},
            Craft.ARCHITECT, new String[]{"Hermodoros", "Rabirius", "Cossutius", "Severus", "Celer", "Decrianus", "Mustius"},
            Craft.STEWARD, new String[]{"Tiro", "Pallas", "Narcissus", "Eros", "Epaphras", "Philargyrus", "Kallistos"},
            Craft.SPY, new String[]{"Lykos", "Volusius", "Gabinius", "Zosimos", "Maro", "Aper", "Nikias"}));

    public static boolean on(ServerLevel level) { return RRConfig.ROME_EXPERTS.get() && CapitalService.rome(level) != null; }

    public static Employer employer(ServerPlayer p) { return ExpertState.get(p.serverLevel()).of(p.getUUID()); }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.expert." + key, args); }

    // ------------------------------------------------------------------ what a city has of them

    /** How good the man for this is who works for a colony, 0 = there is none. */
    public static int level(ServerLevel level, int colony, Craft craft) {
        if (!RRConfig.ROME_EXPERTS.get()) return 0;
        int best = 0;
        for (Employer e : ExpertState.get(level).employers().values()) {
            boolean his = false;
            for (int c : e.colonies) his |= c == colony;
            Expert x = his ? e.of(craft) : null;
            if (x != null && !x.away() && x.unpaid == 0) best = Math.max(best, x.level);
        }
        return best;
    }

    public static int level(ServerPlayer p, Craft craft) {
        Expert x = RRConfig.ROME_EXPERTS.get() ? employer(p).of(craft) : null;
        return x == null || x.away() || x.unpaid > 0 ? 0 : x.level;
    }

    /** The same for somebody who may be away himself. */
    public static int level(ServerLevel level, UUID player, Craft craft) {
        Employer e = RRConfig.ROME_EXPERTS.get() ? ExpertState.get(level).employers().get(player) : null;
        Expert x = e == null ? null : e.of(craft);
        return x == null || x.away() || x.unpaid > 0 ? 0 : x.level;
    }

    /** A new soldier has been drilled by the centurion already. */
    public static void enlisted(ServerLevel level, int colony, Mob m) { VeteranService.practise(m, ExpertRules.recruit(level(level, colony, Craft.CENTURIO))); }

    /** Warriors are on their way: the spy has heard of it. */
    public static void warn(ServerLevel level, int colony, SettlementState from) {
        if (level(level, colony, Craft.SPY) == 0) return;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
            if (Integrations.colonies().isMember(level, colony, p)) p.sendSystemMessage(t("warns", from.name()).withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------------ the days

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 37) return;
        ServerLevel level = event.getServer().overworld();
        if (!on(level)) return;
        ExpertState st = ExpertState.get(level);
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            Employer e = st.employers().get(p.getUUID());
            if (e == null || e.staff.isEmpty()) continue;
            settle(level, p, e);
            for (Expert x : e.staff) if (x.away() && level.getDayTime() >= x.back) returns(level, p, x);
        }
    }

    private static void settle(ServerLevel level, ServerPlayer p, Employer e) {
        int[] now = Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), p)).mapToInt(c -> c.id()).toArray();
        if (!java.util.Arrays.equals(now, e.colonies)) { e.colonies = now; ExpertState.get(level).setDirty(); }
    }

    public static void onNewDay(ServerLevel level, long day) {
        if (!on(level)) return;
        ExpertState st = ExpertState.get(level);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            Employer e = st.employers().get(p.getUUID());
            if (e == null || e.staff.isEmpty()) continue;
            settle(level, p, e);
            payday(level, p, e);
            for (Expert x : e.staff) if (x.unpaid == 0) {
                x.worked += x.trait.learns;
                if (x.level < ExpertRules.BEST && x.worked >= ExpertRules.learn(x.level)) {
                    x.level++;
                    x.worked = 0;
                    p.sendSystemMessage(t("better", x.name, title(x)).withStyle(ChatFormatting.GOLD));
                }
            }
            int drill = level(p, Craft.CENTURIO), lessons = level(p, Craft.ARCHITECT);
            for (int c : e.colonies) {
                if (drill > 0) for (UUID id : EmpireState.get(level).army(c)) if (level.getEntity(id) instanceof Mob m && VeteranService.xp(m) < ExpertRules.drillMost(drill))
                    VeteranService.practise(m, Math.min(ExpertRules.drill(drill), ExpertRules.drillMost(drill) - VeteranService.xp(m)));
                if (lessons > 0) Integrations.colonies().trainBuilders(level, c, ExpertRules.teach(lessons));
            }
        }
        st.setDirty();
    }

    public static int wage(Expert x) { return ExpertRules.wage(x.level, x.trait, RRConfig.PRICE_FACTOR.get()); }

    /** Out of the storehouse of the city first, then out of his own purse; who gets nothing works no more, and leaves after a while. */
    public static void payday(ServerLevel level, ServerPlayer p, Employer e) {
        var coin = RRRegistries.DENARIUS.get();
        int paid = 0;
        for (Expert x : List.copyOf(e.staff)) {
            int due = wage(x), left = due, store = 0;
            for (int c : e.colonies) store += Integrations.colonies().countInStorage(level, c, coin);
            if (store + p.getInventory().countItem(coin) < due && !p.getAbilities().instabuild) {
                x.unpaid++;
                if (x.unpaid > (x.trait == Trait.LOYAL ? ExpertRules.LOYALTY : ExpertRules.PATIENCE)) {
                    e.staff.remove(x);
                    p.sendSystemMessage(t("leaves", x.name).withStyle(ChatFormatting.RED));
                } else p.sendSystemMessage(t("unpaid", x.name, due).withStyle(ChatFormatting.RED));
                continue;
            }
            for (int c : e.colonies) if (left > 0) left -= Integrations.colonies().takeFromStorage(level, c, coin, left);
            if (left > 0 && !p.getAbilities().instabuild) p.getInventory().clearOrCountMatchingItems(s -> s.is(coin), left, p.inventoryMenu.getCraftSlots());
            x.unpaid = 0;
            paid += due;
        }
        if (paid > 0) p.sendSystemMessage(t("paid", paid).withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ who looks for work

    static int places(ServerPlayer p) {
        if (!SenateService.on(p.server.overworld())) return ExpertRules.places(Math.max(0, SenateService.tier(p)));
        var m = SenateService.member(p);
        return m.emperor ? Craft.values().length : ExpertRules.places(m.office);
    }

    static void offers(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        ExpertState st = ExpertState.get(level);
        Employer e = st.of(p.getUUID());
        long day = DiplomacyService.day(level);
        if (day - e.offered < ExpertRules.OFFER_DAYS && day >= e.offered) return;
        e.offered = day;
        e.offers.clear();
        Random r = new Random(level.getSeed() * 53 + day * 8191 + p.getUUID().getLeastSignificantBits());
        List<Craft> crafts = new ArrayList<>(List.of(Craft.values()));
        java.util.Collections.shuffle(crafts, r);
        crafts.sort(Comparator.comparing(c -> e.of(c) != null));                              // first those he does not have
        int office = places(p) - 1;
        for (int k = 0; k < ExpertRules.OFFERS; k++) {
            Craft c = crafts.get(k);
            String[] names = NAMES.get(c);
            double x = r.nextDouble();
            int best = x < 0.12 + 0.07 * office ? 2 : 1;                                      // the best do not come to a nobody
            if (office >= 3 && r.nextDouble() < 0.15) best = 3;
            e.offers.add(new Expert(st.next++, c, Trait.values()[r.nextInt(Trait.values().length)], names[r.nextInt(names.length)], best, r.nextInt(12)));
        }
        st.setDirty();
    }

    public static Wardrobe wardrobe(Craft c) { return switch (c) { case CENTURIO -> Wardrobe.WATCHMAN; case MEDICUS -> Wardrobe.ELDER; case STEWARD -> Wardrobe.TOGA; default -> Wardrobe.MAN; }; }

    static MutableComponent title(Expert x) { return t("title." + x.level, t("craft." + x.craft.id())); }

    /** Those who look for work sit in the tavern where Syrus is; {@code city} = town hall of a city of his own: there his own men are about. */
    public static List<Place.Regular> regulars(ServerLevel level, ServerPlayer p, String city) {
        if (p == null || !(city == null ? on(level) : RRConfig.ROME_EXPERTS.get())) return List.of();
        if (city == null) offers(p);
        List<Place.Regular> out = new ArrayList<>();
        int t = (int) Math.floorMod(level.getDayTime(), DAY);
        for (Expert x : city == null ? employer(p).offers : employer(p).staff)
            out.add(new Place.Regular("expert:" + x.id, Component.literal(x.name).append(" · ").append(t("craft." + x.craft.id())).withStyle(ChatFormatting.AQUA), wardrobe(x.craft), x.face, t > 13000 || t < 300 || x.away() ? "" : city == null ? Haunt.TAVERN.building : city));
        return out;
    }

    public static boolean addressed(ServerPlayer p, String regular) { return regular.startsWith("expert:") && open(p, regular); }

    public static Component greets(ServerPlayer p, String regular) {
        if (!regular.startsWith("expert:")) return null;
        for (List<Expert> l : List.of(employer(p).offers, employer(p).staff)) for (Expert x : l)
            if (regular.equals("expert:" + x.id)) return t((l == employer(p).offers ? "asks." : "greets.") + x.craft.id());
        return null;
    }

    // ------------------------------------------------------------------ the page

    private static String json(ServerPlayer p, Component c) { return Component.Serializer.toJson(c, p.server.registryAccess()); }

    private static CompoundTag card(ServerPlayer p, Expert x) {
        CompoundTag c = new CompoundTag();
        c.putInt("id", x.id);
        c.putString("craft", x.craft.id());
        c.putString("name", x.name);
        c.putInt("level", x.level);
        c.putString("trait", x.trait.id());
        c.putInt("face", x.face);
        c.putInt("wage", wage(x));
        c.putInt("advance", wage(x) * ExpertRules.ADVANCE);
        c.putInt("unpaid", x.unpaid);
        c.putDouble("learns", x.level >= ExpertRules.BEST ? 1 : Math.min(1, x.worked / ExpertRules.learn(x.level)));
        c.putString("does", json(p, does(x)));
        if (x.away()) {
            c.putString("away", json(p, x.mission == null ? t("hides") : t("mission." + x.mission.id() + ".now", x.where)));
            c.putInt("back", (int) Math.max(1, Math.ceilDiv(x.back - p.server.overworld().getDayTime(), DAY)));
        }
        return c;
    }

    /** What he does, with his numbers. */
    private static Component does(Expert x) {
        int l = x.level;
        return switch (x.craft) {
            case CENTURIO -> t("does.centurio", Math.round(ExpertRules.drill(l)), Math.round(ExpertRules.recruit(l)));
            case MEDICUS -> t("does.medicus", Math.round((ExpertRules.heal(l) - 1) * 100), Math.round((1 - ExpertRules.wound(l)) * 100));
            case ARCHITECT -> t("does.architect", Math.round((1 - ExpertRules.goods(l)) * 100));
            case STEWARD -> t("does.steward", Math.round((ExpertRules.yield(l) - 1) * 100), Math.round((1 - ExpertRules.pay(l)) * 100));
            case SPY -> t("does.spy", Math.round(ExpertRules.success(Mission.BURN, l) * 100));
        };
    }

    public static boolean open(ServerPlayer p, String pick) {
        if (!on(p.server.overworld())) return false;
        return RomeNetwork.page(p, "experts", page(p, pick));
    }

    static CompoundTag page(ServerPlayer p, String pick) {
        ServerLevel level = p.server.overworld();
        offers(p);
        Employer e = employer(p);
        settle(level, p, e);
        CompoundTag t = new CompoundTag();
        ListTag staff = new ListTag(), offers = new ListTag();
        e.staff.stream().sorted(Comparator.comparing(x -> x.craft)).forEach(x -> staff.add(card(p, x)));
        e.offers.forEach(x -> { CompoundTag c = card(p, x); c.putString("no", refused(p, e, x)); offers.add(c); });
        t.put("staff", staff);
        t.put("offers", offers);
        t.putInt("places", places(p));
        t.putBoolean("tavern", PlaceService.near(p, Haunt.TAVERN));
        t.putBoolean("city", e.colonies.length > 0);
        t.putInt("fresh", (int) (ExpertRules.OFFER_DAYS - (DiplomacyService.day(level) - e.offered)));
        t.putInt("denarii", p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        t.putString("pick", pick);
        Expert spy = e.of(Craft.SPY);
        if (spy != null) {
            ListTag l = new ListTag();
            String own = DiplomacyService.playerFaction(p).orElse("");
            targets(p).forEach(s -> {
                CompoundTag c = new CompoundTag();
                c.putUUID("id", s.id());
                c.putString("name", s.name());
                c.putString("culture", s.culture());
                c.putInt("far", (int) Math.sqrt(s.center().distSqr(p.blockPosition())));
                Relation r = s.factionId() == null || own.isEmpty() ? Relation.NEUTRAL : DiplomacyState.get(level).relation(own, s.factionId());
                c.putString("status", r.status().name());
                c.putInt("rep", r.reputation());
                l.add(c);
            });
            t.put("targets", l);
            CompoundTag m = new CompoundTag();
            for (Mission x : Mission.values()) m.putIntArray(x.id(), new int[]{price(x), x.days, (int) Math.round(ExpertRules.success(x, spy.level) * 100)});
            t.put("missions", m);
        }
        return t;
    }

    static int price(Mission m) { return Math.max(1, (int) Math.round(m.price * RRConfig.PRICE_FACTOR.get())); }

    /** Towns the spy can be sent to: strangers, the least friendly first. */
    private static List<SettlementState> targets(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        String own = DiplomacyService.playerFaction(p).orElse("");
        DiplomacyState ds = DiplomacyState.get(level);
        return SettlementManager.get(level).all().stream().filter(s -> s.factionId() != null && !s.factionId().equals(own) && !SenateService.isRome(s) && s.center().closerThan(p.blockPosition(), 6000))
                .sorted(Comparator.comparingDouble(s -> (own.isEmpty() ? 0 : ds.relation(own, s.factionId()).reputation() * 25 - (ds.relation(own, s.factionId()).war() ? 3000 : 0)) + Math.sqrt(s.center().distSqr(p.blockPosition())))).limit(7).toList();
    }

    /** Why he cannot be hired; empty = he can. */
    private static String refused(ServerPlayer p, Employer e, Expert x) {
        if (e.staff.stream().anyMatch(s -> s.craft == x.craft)) return "have";
        if (e.staff.size() >= places(p)) return "full";
        if (!p.getAbilities().instabuild && p.getInventory().countItem(RRRegistries.DENARIUS.get()) < wage(x) * ExpertRules.ADVANCE) return "poor";
        if (!PlaceService.near(p, Haunt.TAVERN)) return "far";
        return "";
    }

    /** {@code expert}, {@code expert hire <id>}, {@code expert fire <id>}, {@code expert send <mission> <town>}. */
    public static boolean act(ServerPlayer p, String[] a) {
        ServerLevel level = p.server.overworld();
        if (!on(level)) return false;
        if (a.length == 1) return open(p, "");
        Employer e = employer(p);
        String pick = "";
        switch (a[1]) {
            case "hire" -> {
                Expert x = e.offers.stream().filter(o -> o.id == Integer.parseInt(a[2])).findFirst().orElse(null);
                if (x == null || !refused(p, e, x).isEmpty()) break;
                if (!p.getAbilities().instabuild) p.getInventory().clearOrCountMatchingItems(s -> s.is(RRRegistries.DENARIUS.get()), wage(x) * ExpertRules.ADVANCE, p.inventoryMenu.getCraftSlots());
                e.offers.remove(x);
                e.staff.add(x);
                settle(level, p, e);
                pick = "expert:" + x.id;
                p.sendSystemMessage(t("hired", x.name, t("craft." + x.craft.id())).withStyle(ChatFormatting.GOLD));
                p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8f, 0.9f);
                RebuildRome.LOGGER.info("[Experts] {} hired {} ({} {})", p.getGameProfile().getName(), x.name, x.craft, x.level);
            }
            case "fire" -> e.staff.removeIf(x -> {
                if (x.id != Integer.parseInt(a[2]) || x.away()) return false;
                p.sendSystemMessage(t("fired", x.name).withStyle(ChatFormatting.GRAY));
                return true;
            });
            case "send" -> { if (!send(p, e, Mission.of(a[2]), UUID.fromString(a[3]))) return false; pick = "expert:" + e.of(Craft.SPY).id; }
            default -> { return false; }
        }
        ExpertState.get(level).setDirty();
        return open(p, pick);
    }

    // ------------------------------------------------------------------ the spy

    private static boolean send(ServerPlayer p, Employer e, Mission m, UUID town) {
        ServerLevel level = p.server.overworld();
        Expert x = e.of(Craft.SPY);
        SettlementState s = targets(p).stream().filter(q -> q.id().equals(town)).findFirst().orElse(null);
        if (x == null || m == null || s == null || x.away() || x.unpaid > 0) return false;
        if (!p.getAbilities().instabuild) {
            if (p.getInventory().countItem(RRRegistries.DENARIUS.get()) < price(m)) { p.displayClientMessage(t("poor").withStyle(ChatFormatting.RED), true); return false; }
            p.getInventory().clearOrCountMatchingItems(c -> c.is(RRRegistries.DENARIUS.get()), price(m), p.inventoryMenu.getCraftSlots());
        }
        x.mission = m;
        x.target = town;
        x.where = s.name();
        x.back = level.getDayTime() + m.days * DAY;
        p.sendSystemMessage(t("sent", x.name, s.name()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** The spy is back: with news, with soot on his hands, or not at all well. */
    public static void returns(ServerLevel level, ServerPlayer p, Expert x) {
        Mission m = x.mission;
        SettlementState s = x.target == null ? null : SettlementManager.get(level).get(x.target).orElse(null);
        x.mission = null;
        x.target = null;
        x.back = 0;
        ExpertState.get(level).setDirty();
        if (m == null) { p.sendSystemMessage(t("back", x.name).withStyle(ChatFormatting.GRAY)); return; }
        x.worked += 2 * x.trait.learns;                                                        // nowhere does one learn as much
        if (s == null) return;
        finish(level, p, x, m, s, level.random.nextDouble(), level.random.nextDouble());
    }

    public static boolean finish(ServerLevel level, ServerPlayer p, Expert x, Mission m, SettlementState s, double luck, double doom) {
        String own = DiplomacyService.playerFaction(p).orElse(null);
        long day = DiplomacyService.day(level);
        if (luck >= ExpertRules.success(m, x.level)) {
            boolean caught = doom < ExpertRules.caught(x.level);
            if (caught && own != null && s.factionId() != null) {
                Relation r = DiplomacyService.relation(p, s);
                DiplomacyService.set(level, own, s.factionId(), r.withReputation(r.reputation() - ExpertRules.SCANDAL));
                x.back = level.getDayTime() + ExpertRules.HIDES * DAY;
            }
            p.sendSystemMessage(t(caught ? "caught" : "failed", x.name, s.name(), ExpertRules.SCANDAL, ExpertRules.HIDES).withStyle(ChatFormatting.RED));
            return false;
        }
        switch (m) {
            case WATCH -> ScoutService.arrived(level, s, p);
            case BURN -> {
                s.setProsperity(s.prosperity() * (1 - ExpertRules.BURNT));
                s.setLastDefeat(day);
                s.setLastMuster(Math.max(s.lastMuster(), level.getGameTime() + 2 * DAY));       // nobody joins an army without bread
                RaidState.get(level).raids().removeIf(r -> !r.started && r.attacker.equals(s.id()));
                SettlementManager.get(level).setDirty();
                p.sendSystemMessage(t("burnt", x.name, s.name()).withStyle(ChatFormatting.GREEN));
            }
            case DISCORD -> {
                DiplomacyState ds = DiplomacyState.get(level);
                SettlementState other = SettlementManager.get(level).all().stream().filter(o -> o.factionId() != null && !o.factionId().equals(s.factionId()) && !o.factionId().equals(own) && !SenateService.isRome(o))
                        .min(Comparator.comparingDouble(o -> o.center().distSqr(s.center()) * (ds.relation(s.factionId(), o.factionId()).war() ? 9 : 1))).orElse(null);
                if (other == null || s.factionId() == null) { p.sendSystemMessage(t("failed", x.name, s.name()).withStyle(ChatFormatting.RED)); return false; }
                Relation r = ds.relation(s.factionId(), other.factionId());
                int rep = r.reputation() - ExpertRules.DISCORD;
                boolean war = r.war() || rep <= -50;
                DiplomacyService.set(level, s.factionId(), other.factionId(), r.withReputation(rep).withFlags(war, !war && r.trade(), !war && r.alliance() && rep > 0));
                p.sendSystemMessage(t(war ? "war" : "discord", x.name, s.name(), other.name()).withStyle(ChatFormatting.GREEN));
            }
        }
        RebuildRome.LOGGER.info("[Experts] spy {} did {} at {}", x.name, m, s.name());
        return true;
    }
}
