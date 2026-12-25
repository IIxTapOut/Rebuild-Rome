package io.github.iixtapout.rebuildrome.military.recruit;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.diplomacy.Relation;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Auxilia (docs/systeme/hilfstruppen.md): provinces and allied peoples send their own warriors, with their own arms, for
 * denarii alone. They fight beside the legion in places of their own and go home when the province is lost or the
 * alliance broken.
 */
public final class AuxiliaService {
    private AuxiliaService() {}

    /** A town that sends men. */
    private record Source(SettlementState town, boolean province) {}

    private static List<Source> sources(ServerPlayer player) {
        List<Source> out = new ArrayList<>();
        String own = DiplomacyService.playerFaction(player).orElse(null);
        if (own == null) return out;
        DiplomacyState ds = DiplomacyState.get(player.serverLevel());
        for (SettlementState s : SettlementManager.get(player.serverLevel()).all()) {
            if (io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s)) continue;          // its legions are lent by the senate
            boolean province = own.equals(s.factionId());
            if (province || ds.relation(own, s.factionId()).status() == Relation.Status.ALLIANCE) out.add(new Source(s, province));
        }
        return out;
    }

    private static double today(ServerLevel level) { return level.getServer().overworld().getDayTime() / 24000.0; }

    /** Auxiliaries in the army of a colony. */
    public static int count(ServerLevel level, int colony) {
        AuxiliaState st = AuxiliaState.get(level);
        return (int) EmpireState.get(level).army(colony).stream().filter(st::auxiliary).count();
    }

    static Optional<CultureDefinition> culture(String id) { return CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, id)); }

    private static String path(String culture) { return culture.substring(culture.indexOf(':') + 1); }

    /** What the menu shows: every people that sends men, with its towns, the men ready and its troops. */
    static ListTag offer(RecruitmentService.Context c) {
        Map<String, List<Source>> peoples = new LinkedHashMap<>();
        for (Source s : sources(c.player())) peoples.computeIfAbsent(path(s.town().culture()), k -> new ArrayList<>()).add(s);
        AuxiliaState st = AuxiliaState.get(c.level());
        double day = today(c.level());
        ListTag out = new ListTag();
        peoples.forEach((id, towns) -> culture(id).ifPresent(def -> {
            CompoundTag p = new CompoundTag();
            p.putString("culture", id);
            p.putInt("provinces", (int) towns.stream().filter(Source::province).count());
            p.putInt("allies", (int) towns.stream().filter(s -> !s.province()).count());
            p.putInt("ready", towns.stream().mapToInt(s -> ready(st, s, day)).sum());
            p.putInt("size", towns.stream().mapToInt(s -> AuxiliaRules.contingent(s.town().tier(), s.province())).sum());
            ListTag units = new ListTag();
            for (CultureDefinition.UnitRole role : def.unitRoles()) {
                CompoundTag u = new CompoundTag();
                u.putString("id", role.id());
                u.putString("role", role.role());
                u.putBoolean("elite", role.elite());
                u.putString("icon", role.items().isEmpty() ? "minecraft:iron_sword" : role.items().get(0).toString());
                u.putString("weapon", role.items().stream().filter(i -> Garrison.slotOf(BuiltInRegistries.ITEM.get(i).getDefaultInstance()) == EquipmentSlot.MAINHAND)
                        .findFirst().map(ResourceLocation::toString).orElse(""));
                Source from = best(st, towns, role, day);
                boolean province = from != null ? from.province() : towns.stream().anyMatch(Source::province);
                u.putInt("denarii", RecruitmentService.discounted(c, AuxiliaRules.price(role.role(), role.minTier(), role.elite(), province)));
                u.putInt("needTier", Math.max(role.minTier(), role.elite() ? 4 : 1));
                u.putString("status", status(c, towns, role, from).name());
                units.add(u);
            }
            p.put("units", units);
            out.add(p);
        }));
        return out;
    }

    private enum Status { OK, TOWN_TIER, NOBODY, LIMIT, COST }

    private static int ready(AuxiliaState st, Source s, double day) { return st.ready(s.town().id(), AuxiliaRules.contingent(s.town().tier(), s.province()), day); }

    /** The town that sends him: a province first, then the one with most men left. */
    private static Source best(AuxiliaState st, List<Source> towns, CultureDefinition.UnitRole role, double day) {
        return towns.stream().filter(s -> AuxiliaRules.offers(role.minTier(), role.elite(), s.town().tier()) && ready(st, s, day) > 0)
                .max(Comparator.comparing(Source::province).thenComparingInt(s -> ready(st, s, day))).orElse(null);
    }

    private static Status status(RecruitmentService.Context c, List<Source> towns, CultureDefinition.UnitRole role, Source from) {
        if (towns.stream().noneMatch(s -> AuxiliaRules.offers(role.minTier(), role.elite(), s.town().tier()))) return Status.TOWN_TIER;
        if (from == null) return Status.NOBODY;
        if (count(c.level(), c.colony().id()) >= AuxiliaRules.limit(RecruitmentService.armyLimit(c))) return Status.LIMIT;
        return RecruitmentService.affordable(c, c.player(), cost(role, from)) ? Status.OK : Status.COST;
    }

    private static CultureDefinition.Cost cost(CultureDefinition.UnitRole role, Source from) {
        return new CultureDefinition.Cost(AuxiliaRules.price(role.role(), role.minTier(), role.elite(), from.province()), Map.of());
    }

    /** Hires one man of a people; {@code unit} = "culture/role". */
    public static Optional<Mob> recruit(ServerPlayer player, BlockPos board, String unit) {
        var ctx = RecruitmentService.context(player, board, true);
        int cut = unit.indexOf('/');
        if (ctx.isEmpty() || cut < 0) return Optional.empty();
        var c = ctx.get();
        String people = unit.substring(0, cut);
        var role = culture(people).flatMap(d -> d.unitRoles().stream().filter(r -> r.id().equals(unit.substring(cut + 1))).findFirst());
        if (role.isEmpty()) return Optional.empty();
        List<Source> towns = sources(player).stream().filter(s -> path(s.town().culture()).equals(people)).toList();
        AuxiliaState st = AuxiliaState.get(c.level());
        double day = today(c.level());
        Source from = towns.isEmpty() ? null : best(st, towns, role.get(), day);
        Status status = towns.isEmpty() ? Status.TOWN_TIER : status(c, towns, role.get(), from);
        if (status != Status.OK) {
            player.displayClientMessage(Component.translatable("rebuildrome.auxilia.status." + status.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        Optional<Mob> man = RecruitmentService.enlist(c, player, board, role.get());
        if (man.isEmpty()) return man;
        RecruitmentService.pay(c, player, cost(role.get(), from));
        CompoundTag army = man.get().getPersistentData().getCompound(RecruitmentService.ARMY_KEY);
        army.putUUID("home", from.town().id());
        army.putString("culture", people);
        st.sent(man.get().getUUID(), from.town().id(), AuxiliaRules.contingent(from.town().tier(), from.province()), day);
        player.sendSystemMessage(Component.translatable("rebuildrome.auxilia.success", Component.translatable("rebuildrome.unit." + role.get().id()), from.town().name(), c.colony().name())
                .withStyle(ChatFormatting.GOLD));
        RebuildRome.LOGGER.info("{} hired {} from {} for colony {}", player.getName().getString(), unit, from.town().name(), c.colony().name());
        RecruitmentService.open(player, board);
        return man;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 43) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) loyalty(p);
    }

    /** Sends the men home whose town is neither province nor ally of the player any more; returns how many left. */
    public static int loyalty(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        AuxiliaState st = AuxiliaState.get(level);
        EmpireState empire = EmpireState.get(level);
        java.util.Set<UUID> loyal = null;
        Map<UUID, Integer> gone = new HashMap<>();
        for (int colony : empire.colonyIds()) {
            for (UUID id : List.copyOf(empire.army(colony))) {
                UUID home = st.home(id);
                if (home == null || !(level.getEntity(id) instanceof Mob m) || !m.isAlive() || !Integrations.colonies().isMember(level, colony, player)) continue;
                if (loyal == null) loyal = new java.util.HashSet<>(sources(player).stream().map(s -> s.town().id()).toList());
                if (loyal.contains(home)) continue;
                empire.removeSoldier(colony, id);
                st.left(id);
                if (m.getVehicle() instanceof Mob horse) horse.discard();
                m.discard();
                gone.merge(home, 1, Integer::sum);
            }
        }
        gone.forEach((town, men) -> player.sendSystemMessage(Component.translatable("rebuildrome.auxilia.left",
                SettlementManager.get(level).get(town).map(SettlementState::name).orElse("?"), men).withStyle(ChatFormatting.RED)));
        return gone.values().stream().mapToInt(Integer::intValue).sum();
    }
}
