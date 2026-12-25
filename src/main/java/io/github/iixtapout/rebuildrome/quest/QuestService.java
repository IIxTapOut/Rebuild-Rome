package io.github.iixtapout.rebuildrome.quest;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.bandits.BanditState;
import io.github.iixtapout.rebuildrome.hunt.BeastKind;
import io.github.iixtapout.rebuildrome.hunt.HuntService;
import io.github.iixtapout.rebuildrome.hunt.HuntState;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import io.github.iixtapout.rebuildrome.trade.caravan.CaravanState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Random;
import java.util.UUID;

/**
 * Requests of the settlements: deliver goods they buy (hand in at their merchant), clear the bandit camp near them, bring down a beast,
 * or escort their next caravan. One open request per settlement, renewed every few days; the citizens tell a player
 * who comes near; rewards are denarii and reputation.
 */
public final class QuestService {
    private static final int CHECK = 100, LIFETIME_DAYS = 5;

    private QuestService() {}

    public static void onNewDay(ServerLevel level, long day, Random rnd) {
        QuestState qs = QuestState.get(level);
        for (SettlementState s : SettlementManager.get(level).all()) {
            if (io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s)) continue;          // it has the senate for that
            var q = qs.of(s.id());
            if (q != null && day - q.day() < LIFETIME_DAYS && stillValid(level, q)) continue;
            if (q != null && q.type() == QuestState.Type.HUNT) HuntState.get(level).remove(q.camp());
            qs.remove(s.id());
            create(level, s, day, rnd).ifPresent(qs::put);
        }
    }

    private static boolean stillValid(ServerLevel level, QuestState.Quest q) {
        if (q.type() == QuestState.Type.BANDITS)
            return BanditState.get(level).camps().stream().anyMatch(c -> c.id.equals(q.camp()) && !c.cleared);
        if (q.type() == QuestState.Type.ESCORT)
            return CaravanState.get(level).caravans().stream().anyMatch(c -> c.from.equals(q.settlement()));
        if (q.type() == QuestState.Type.HUNT) return HuntState.get(level).of(q.camp()) != null;
        return true;
    }

    public static java.util.Optional<QuestState.Quest> create(ServerLevel level, SettlementState s, long day, Random rnd) {
        var camp = BanditState.get(level).camps().stream().filter(c -> !c.cleared && c.center.distSqr(s.center()) < 500 * 500)
                .min(java.util.Comparator.comparingDouble(c -> c.center.distSqr(s.center())));
        if (camp.isPresent() && rnd.nextDouble() < 0.5)
            return java.util.Optional.of(new QuestState.Quest(s.id(), QuestState.Type.BANDITS, null, 0, camp.get().id, 25 + 5 * s.tier(), 15, day));
        boolean caravanOut = CaravanState.get(level).caravans().stream().anyMatch(c -> c.from.equals(s.id()));
        if (caravanOut && rnd.nextDouble() < 0.4)
            return java.util.Optional.of(new QuestState.Quest(s.id(), QuestState.Type.ESCORT, null, 0, null, 15, 10, day));
        if (rnd.nextDouble() < 0.35) {
            var beast = HuntService.create(level, s, rnd);
            if (beast.isPresent()) {
                int pay = BeastKind.Registry.INSTANCE.all().get(beast.get().kind).reward();
                return java.util.Optional.of(new QuestState.Quest(s.id(), QuestState.Type.HUNT, null, 0, beast.get().id, io.github.iixtapout.rebuildrome.core.Pace.reward(pay), 12, day));
            }
        }
        var culture = CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, s.culture()));
        if (culture.isEmpty() || culture.get().marketBuy().isEmpty()) return java.util.Optional.empty();
        var lot = culture.get().marketBuy().get(rnd.nextInt(culture.get().marketBuy().size()));
        if (BuiltInRegistries.ITEM.getOptional(lot.item()).isEmpty()) return java.util.Optional.empty();
        int count = Math.min(64, lot.count() * (3 + rnd.nextInt(3)));
        int reward = (int) Math.round(lot.price() * (count / (double) lot.count()) * 2) + 4;
        return java.util.Optional.of(new QuestState.Quest(s.id(), QuestState.Type.DELIVER, lot.item(), count, null, io.github.iixtapout.rebuildrome.core.Pace.reward(reward), 10, day));
    }

    // ------------------------------------------------------------------ telling and finishing

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % CHECK != 0) return;
        QuestState qs = QuestState.get(level);
        long day = DiplomacyService.day(level);
        for (ServerPlayer p : level.players()) {
            var s = SettlementManager.get(level).nearest(p.blockPosition(), 48);
            if (s.isEmpty()) continue;
            var q = qs.of(s.get().id());
            if (q == null || !qs.tell(p.getUUID(), s.get().id(), day)) continue;
            p.sendSystemMessage(Component.translatable("rebuildrome.quest.request", s.get().name()).withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(" ")).append(describe(level, q).withStyle(ChatFormatting.YELLOW)));
            var beast = q.type() == QuestState.Type.HUNT ? HuntState.get(level).of(q.camp()) : null;
            if (beast != null && !beast.told) {
                beast.told = true;
                HuntState.get(level).setDirty();
                io.github.iixtapout.rebuildrome.map.MapService.send(p);
            }
        }
    }

    public static MutableComponent describe(ServerLevel level, QuestState.Quest q) {
        return switch (q.type()) {
            case DELIVER -> Component.translatable("rebuildrome.quest.deliver", q.count(),
                    new ItemStack(BuiltInRegistries.ITEM.get(q.item())).getHoverName(), q.reward(), q.reputation());
            case BANDITS -> {
                var camp = BanditState.get(level).camps().stream().filter(c -> c.id.equals(q.camp())).findFirst();
                var s = SettlementManager.get(level).get(q.settlement());
                String dir = camp.isPresent() && s.isPresent() ? compass(camp.get().center.getX() - s.get().center().getX(),
                        camp.get().center.getZ() - s.get().center().getZ()) : "n";
                int dist = camp.isPresent() && s.isPresent() ? (int) Math.sqrt(camp.get().center.distSqr(s.get().center())) : 0;
                yield Component.translatable("rebuildrome.quest.bandits", dist, Component.translatable("rebuildrome.compass." + dir), q.reward(), q.reputation());
            }
            case HUNT -> {
                var b = HuntState.get(level).of(q.camp());
                var s = SettlementManager.get(level).get(q.settlement());
                boolean both = b != null && s.isPresent();
                yield Component.translatable("rebuildrome.quest.hunt", both ? b.title() : "?", both ? (int) Math.sqrt(b.lair.distSqr(s.get().center())) : 0,
                        Component.translatable("rebuildrome.compass." + (both ? compass(b.lair.getX() - s.get().center().getX(), b.lair.getZ() - s.get().center().getZ()) : "n")), q.reward(), q.reputation());
            }
            case ESCORT -> Component.translatable("rebuildrome.quest.escort", q.reward(), q.reputation());
        };
    }

    /** At the settlement's merchant: hand in a delivery. True if it was handed in (the trade screen stays closed). */
    public static boolean tryDeliver(ServerPlayer player, SettlementState s) {
        ServerLevel level = player.serverLevel();
        var q = QuestState.get(level).of(s.id());
        if (q == null || q.type() != QuestState.Type.DELIVER) return false;
        var item = BuiltInRegistries.ITEM.get(q.item());
        if (player.getInventory().countItem(item) < q.count()) return false;
        int left = q.count();
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item)) {
                int n = Math.min(left, st.getCount());
                st.shrink(n);
                left -= n;
            }
        }
        complete(level, player, s, q);
        return true;
    }

    public static void onCampCleared(ServerLevel level, UUID camp, ServerPlayer hero) {
        QuestState qs = QuestState.get(level);
        for (var q : java.util.List.copyOf(qs.all().values())) {
            if (q.type() != QuestState.Type.BANDITS || !camp.equals(q.camp())) continue;
            var s = SettlementManager.get(level).get(q.settlement());
            if (s.isEmpty()) continue;
            if (hero != null) complete(level, hero, s.get(), q);
            else qs.remove(q.settlement());
        }
    }

    public static void onBeastSlain(ServerLevel level, UUID beast, ServerPlayer hero) {
        QuestState qs = QuestState.get(level);
        for (var q : java.util.List.copyOf(qs.all().values())) {
            if (q.type() != QuestState.Type.HUNT || !beast.equals(q.camp())) continue;
            var s = SettlementManager.get(level).get(q.settlement());
            if (hero != null && s.isPresent()) complete(level, hero, s.get(), q);
            else qs.remove(q.settlement());
        }
    }

    public static void onEscort(ServerPlayer player, SettlementState s) {
        var q = QuestState.get(player.serverLevel()).of(s.id());
        if (q != null && q.type() == QuestState.Type.ESCORT) complete(player.serverLevel(), player, s, q);
    }

    private static void complete(ServerLevel level, ServerPlayer player, SettlementState s, QuestState.Quest q) {
        QuestState.get(level).remove(s.id());
        int reward = io.github.iixtapout.rebuildrome.skill.SkillService.more(player, "quest_reward", q.reward()), rep = io.github.iixtapout.rebuildrome.skill.SkillService.more(player, "reputation_gain", q.reputation());
        player.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), reward));
        io.github.iixtapout.rebuildrome.skill.Deeds.count(player, "orders");
        DiplomacyService.playerFaction(player).ifPresent(pf -> {
            if (s.factionId() == null || pf.equals(s.factionId())) return;
            var r = DiplomacyState.get(level).relation(pf, s.factionId());
            DiplomacyService.set(level, pf, s.factionId(), r.withReputation(r.reputation() + rep));
        });
        player.sendSystemMessage(Component.translatable("rebuildrome.quest.done", s.name(), reward, rep).withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.quest_done", player.getGameProfile().getName(), s.name());
    }

    private static String compass(int dx, int dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        String[] n = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return n[(int) Math.round(((a % 360) + 360) % 360 / 45.0) % 8];
    }
}
