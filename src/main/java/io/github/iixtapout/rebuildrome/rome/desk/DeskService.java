package io.github.iixtapout.rebuildrome.rome.desk;

import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.domus.DomusRules;
import io.github.iixtapout.rebuildrome.domus.DomusService;
import io.github.iixtapout.rebuildrome.empire.CityTierDefinition;
import io.github.iixtapout.rebuildrome.empire.CityTierRegistry;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.CityTiers;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.industry.IndustryState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.campaign.CampaignService;
import io.github.iixtapout.rebuildrome.military.raid.RaidState;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.military.recruit.Stipendium;
import io.github.iixtapout.rebuildrome.rome.affairs.AffairService;
import io.github.iixtapout.rebuildrome.rome.figures.FigureService;
import io.github.iixtapout.rebuildrome.rome.life.RomeDays;
import io.github.iixtapout.rebuildrome.rome.life.RomeNetwork;
import io.github.iixtapout.rebuildrome.rome.trade.TradeService;
import io.github.iixtapout.rebuildrome.senate.SenateRules;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * The office in the player's house in Rome (docs/systeme/haus-in-rom.md): what goes on in his city and in the realm on one page, and the way to
 * treaties, stores, senate and trade without leaving Rome.
 */
public final class DeskService {
    private DeskService() {}

    /** Colour of a line: all is well, so it is, look at it, danger. */
    private static final int GOOD = 0, PLAIN = 1, WARN = 2, DANGER = 3;

    /** 0 = he has no such room. */
    public static int level(ServerPlayer p) { return DomusService.room(p, DomusRules.Piece.TABULARIUM); }

    public static boolean open(ServerPlayer p) {
        if (!p.getAbilities().instabuild && (level(p) == 0 || !SenateService.inRome(p))) {
            p.displayClientMessage(t(level(p) == 0 ? "none" : "far").withStyle(ChatFormatting.RED), true);
            return false;
        }
        return RomeNetwork.page(p, "desk", page(p));
    }

    /** {@code realms} or {@code works}: the board of his city, as far as one can use it by letter. */
    public static boolean board(ServerPlayer p) {
        if (!p.getAbilities().instabuild && (level(p) == 0 || !SenateService.inRome(p))) return false;
        var c = city(p);
        if (c == null) return false;
        RecruitmentService.open(p, c.center());
        return true;
    }

    /** One of the lecterns in the office. */
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND || p.isShiftKeyDown() || !p.level().getBlockState(event.getPos()).is(Blocks.LECTERN)) return;
        if (p.level() != p.server.overworld() || !DomusService.within(p.serverLevel(), event.getPos(), DomusRules.Piece.TABULARIUM) || level(p) == 0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        open(p);
    }

    private static ColonyAccess.ColonyInfo city(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        return Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), p)).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------ the page

    private static void line(ListTag l, ServerPlayer p, String icon, int mood, Component text, String command) {
        CompoundTag c = new CompoundTag();
        c.putString("icon", icon);
        c.putInt("mood", mood);
        c.putString("text", Component.Serializer.toJson(text, p.server.registryAccess()));
        c.putString("command", command);
        l.add(c);
    }

    static CompoundTag page(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        var c = city(p);
        ListTag city = new ListTag(), realm = new ListTag();
        if (c != null) {
            t.putString("city", c.name());
            home(p, c, city);
        } else line(city, p, "minecraft:map", PLAIN, t("no_city"), "");
        rome(p, realm);
        t.put("home", city);
        t.put("rome", realm);
        t.putInt("level", level(p));
        t.putLong("day", DiplomacyService.day(p.server.overworld()));
        return t;
    }

    private static void home(ServerPlayer p, ColonyAccess.ColonyInfo c, ListTag l) {
        ServerLevel level = p.server.overworld();
        var colonies = Integrations.colonies();
        colonies.wake(level, c.id());
        // danger first
        var raid = RaidState.get(level).raids().stream().filter(r -> r.colony == c.id()).findFirst();
        raid.ifPresent(r -> line(l, p, "minecraft:iron_sword", DANGER, t(r.started ? "raid.now" : "raid.soon", SettlementManager.get(level).get(r.attacker).map(SettlementState::name).orElse("?")), ""));
        boolean army = CampaignService.against(level, c.id());
        if (army) line(l, p, "minecraft:iron_axe", DANGER, t("army"), "");
        var tier = CityTierService.tierOf(level, c);
        CityTierDefinition next = tier.map(x -> CityTiers.next(CityTierRegistry.INSTANCE.all(), x)).orElse(null);
        var s = c.stats();
        line(l, p, "minecraft:player_head", s.citizens() == 0 ? WARN : PLAIN, t("people", s.citizens(), tier.map(x -> (Component) Component.translatable(x.translationKey())).orElse(Component.literal("–"))), "");
        if (next != null) {
            MutableComponent need = Component.empty();
            if (s.citizens() < next.minCitizens()) add(need, t("next.people", next.minCitizens() - s.citizens()));
            if (s.townHallLevel() < next.minTownHall()) add(need, t("next.hall", next.minTownHall()));
            if (s.prestige() < next.minPrestige()) add(need, t("next.prestige", next.minPrestige() - s.prestige()));
            if (!need.getSiblings().isEmpty()) line(l, p, "minecraft:golden_helmet", PLAIN, t("next", Component.translatable(next.translationKey()), need), "");
            else line(l, p, "minecraft:golden_helmet", GOOD, t("next.soon", Component.translatable(next.translationKey())), "");
        }
        int orders = colonies.structureOrders(level, c.id()).size();
        line(l, p, "minecraft:bricks", orders == 0 ? WARN : PLAIN, t(orders == 0 ? "build.none" : "build", orders), "");
        for (CityState.City x : CityState.get(level).cities()) if (x.colony == c.id() && x.opened >= 0) {
            int all = x.plan.lots.size(), built = (int) x.lots.values().stream().filter(q -> q == CityState.Lot.BUILT).count();
            line(l, p, "minecraft:filled_map", PLAIN, t("plan", built, all, x.opened + 1), "");
        }
        int coins = colonies.countInStorage(level, c.id(), RRRegistries.DENARIUS.get()), pay = RRConfig.ARMY_PAY.get() ? Stipendium.due(level, c.id()) : 0;
        line(l, p, "rebuildrome:denarius", pay > 0 && coins < pay * 3 ? WARN : PLAIN, pay > 0 ? t("purse.pay", coins, pay) : t("purse", coins), "");
        int unpaid = EmpireState.get(level).unpaidDays(c.id());
        if (unpaid > 0) line(l, p, "minecraft:barrier", DANGER, t("unpaid", unpaid), "");
        int food = colonies.countMatching(level, c.id(), q -> q.has(DataComponents.FOOD));
        line(l, p, "minecraft:bread", food < s.citizens() * 2 ? WARN : PLAIN, t("food", food), "");
        var goods = IndustryState.get(level).of(c.id()).goods;
        MutableComponent top = Component.empty();
        goods.entrySet().stream().filter(e -> e.getValue() >= 1).sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(3)
                .forEach(e -> add(top, Component.literal((int) Math.floor(e.getValue()) + " ").append(BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getKey())).getDescription())));
        line(l, p, "minecraft:barrel", PLAIN, top.getSiblings().isEmpty() ? t("stores.none") : t("stores", top), "board 3");
        int men = EmpireState.get(level).army(c.id()).size();
        line(l, p, "minecraft:shield", men == 0 ? WARN : PLAIN, t(men == 0 ? "men.none" : "men", men), "");
        BlockPos mid = c.center();
        var camp = BanditState.get(level).camps().stream().filter(q -> !q.cleared && q.center.distSqr(mid) < 500 * 500).min(java.util.Comparator.comparingDouble(q -> q.center.distSqr(mid)));
        camp.ifPresent(q -> line(l, p, "minecraft:campfire", WARN, t("camp", q.center.getX(), q.center.getZ()), ""));
        if (raid.isEmpty() && !army && camp.isEmpty()) line(l, p, "minecraft:lime_dye", GOOD, t("quiet"), "");
    }

    private static void add(MutableComponent to, Component c) { if (!to.getSiblings().isEmpty()) to.append(", "); to.append(c); }

    private static void rome(ServerPlayer p, ListTag l) {
        ServerLevel level = p.server.overworld();
        long day = DiplomacyService.day(level);
        line(l, p, "minecraft:clock", PLAIN, t("calendar", Component.translatable(RomeDays.today(level).key()), Component.translatable(RomeDays.tomorrow(level).key())), "calendar");
        if (AffairService.waiting(p)) line(l, p, "minecraft:bell", WARN, t("affair"), "affair");
        if (SenateService.on(level)) {
            var m = SenateService.member(p);
            if (m.met && !m.crossed) {
                line(l, p, "minecraft:writable_book", PLAIN, t("senate", (int) m.standing, Component.translatable("rebuildrome.office." + SenateRules.Office.of(m.office).key)), "senate");
                var jobs = m.jobs.stream().filter(j -> j.taken).toList();
                long due = jobs.stream().filter(j -> j.until >= 0).mapToLong(j -> j.until - day).min().orElse(-1);
                if (!jobs.isEmpty()) line(l, p, "minecraft:paper", due >= 0 && due <= 1 ? WARN : PLAIN, due < 0 ? t("jobs", jobs.size()) : t("jobs.due", jobs.size(), due), "senate");
                if (m.ballot != null) line(l, p, "minecraft:gold_nugget", WARN, t("ballot"), "senate");
            }
            if (FigureService.on(level) && FigureService.guest(p).rival != null) line(l, p, "minecraft:wither_rose", PLAIN, t("rival", FigureService.name(FigureService.guest(p).rival), Component.translatable("rebuildrome.office." + SenateRules.Office.of(FigureService.guest(p).office).key)), "people");
        }
        if (TradeService.on(level)) {
            int[] n = TradeService.summary(p);
            line(l, p, "minecraft:chest", n[2] >= 0 && n[2] <= 1 ? WARN : PLAIN, n[0] + n[1] == 0 ? t("trade.none") : n[1] == 0 ? t("trade.trains", n[0]) : n[2] >= 0 ? t("trade.orders", n[0], n[1], n[2]) : t("trade.trains", n[0]), "trade");
        }
        var own = DiplomacyService.playerFaction(p).orElse(null);
        if (own == null) return;
        DiplomacyState ds = DiplomacyState.get(level);
        int provinces = 0, friends = 0;
        List<String> war = new java.util.ArrayList<>();
        for (SettlementState s : SettlementManager.get(level).all()) {
            if (s.factionId() == null || SenateService.isRome(s)) continue;
            if (s.factionId().equals(own)) { provinces++; continue; }
            var r = ds.relation(own, s.factionId());
            if (r.war()) war.add(s.name()); else if (r.alliance() || r.status() == io.github.iixtapout.rebuildrome.diplomacy.Relation.Status.TRADE) friends++;
        }
        for (int k = 0; k < Math.min(3, war.size()); k++) line(l, p, "minecraft:red_banner", DANGER, k == 2 && war.size() > 3 ? t("war.more", war.size() - 2) : t("war", war.get(k)), "board 2");
        line(l, p, "minecraft:white_banner", war.isEmpty() ? GOOD : PLAIN, t(war.isEmpty() ? "peace" : "friends", friends), "board 2");
        Component empire = io.github.iixtapout.rebuildrome.rome.civil.CivilService.line(p);
        if (empire != null) line(l, p, "minecraft:golden_helmet", io.github.iixtapout.rebuildrome.rome.civil.CivilService.pressing(p) ? DANGER : PLAIN, empire, "civil");
        int tribute = ds.tribute(own);
        if (provinces > 0 && io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.on()) {
            int[] sum = io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.sum(p);
            int worst = sum[2];
            line(l, p, "minecraft:gold_ingot", worst >= io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceRules.WARNING ? DANGER : tribute > 0 ? WARN : PLAIN, t("governed", sum[0], sum[1], worst, tribute), "province");
        } else if (provinces > 0 || tribute > 0) line(l, p, "minecraft:gold_ingot", tribute > 0 ? WARN : PLAIN, tribute > 0 ? t("tribute", provinces, tribute) : t("provinces", provinces), "board 2");
    }

    private static MutableComponent t(String key, Object... args) { return Component.translatable("rebuildrome.desk." + key, args); }
}
