package io.github.iixtapout.rebuildrome.military.recruit;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.ColonyAccess;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.empire.CityTierDefinition;
import io.github.iixtapout.rebuildrome.empire.CityTierRegistry;
import io.github.iixtapout.rebuildrome.empire.CityTierService;
import io.github.iixtapout.rebuildrome.empire.CityTiers;
import io.github.iixtapout.rebuildrome.empire.EmpireState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.military.Garrison;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Recruiting soldiers for the player's colony at a recruitment board: the reached city tier unlocks unit roles of the
 * player's culture, the barracks level gates them, the city tier caps the army size. Goods come from the colony
 * warehouse first, then from the player; denarii from the player first, then from the warehouse.
 */
public final class RecruitmentService {
    public static final String ARMY_KEY = "rebuildrome_army";

    private RecruitmentService() {}

    /** The culture the player builds with (first playable culture, i.e. the Romans). */
    public static Optional<CultureDefinition> playerCulture() {
        return CultureRegistry.INSTANCE.all().values().stream().filter(CultureDefinition::playable).findFirst();
    }

    public static void open(ServerPlayer player, BlockPos board) {
        offer(player, board).ifPresent(tag -> PacketDistributor.sendToPlayer(player, new RecruitmentNetwork.Offer(tag)));
    }

    /** Context shared by the menu and the actual recruitment. */
    record Context(ServerLevel level, ColonyAccess.ColonyInfo colony, CityTierDefinition tier, CultureDefinition culture,
                           int armySize, ServerPlayer player) {}

    static Optional<Context> context(ServerPlayer player, BlockPos board, boolean tell) {
        ServerLevel level = player.serverLevel();
        var colony = Integrations.colonies().colonyAt(level, board);
        if (colony.isEmpty()) {
            if (tell) player.displayClientMessage(Component.translatable("rebuildrome.recruit.no_colony").withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        if (!Integrations.colonies().isMember(level, colony.get().id(), player)) {
            if (tell) player.displayClientMessage(Component.translatable("rebuildrome.recruit.not_member").withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        var tier = CityTierService.tierOf(level, colony.get());
        var culture = playerCulture();
        if (tier.isEmpty() || culture.isEmpty()) return Optional.empty();
        int army = EmpireState.get(level).army(colony.get().id()).size() - AuxiliaService.count(level, colony.get().id());
        return Optional.of(new Context(level, colony.get(), tier.get(), culture.get(), army, player));
    }

    /** Menu content: colony, tier, army, and every unit role with status and costs (have/need). */
    public static Optional<CompoundTag> offer(ServerPlayer player, BlockPos board) {
        var ctx = context(player, board, true);
        if (ctx.isEmpty()) return Optional.empty();
        Context c = ctx.get();
        CompoundTag t = new CompoundTag();
        t.putLong("board", board.asLong());
        t.putBoolean("remote", remote(player, board));
        t.putString("colony", c.colony().name());
        t.putString("tier", c.tier().translationKey());
        var next = CityTiers.next(CityTierRegistry.INSTANCE.all(), c.tier());
        t.putString("next", next == null ? "" : next.translationKey());
        if (next != null) {
            t.putInt("nextCitizens", next.minCitizens());
            t.putInt("nextTownHall", next.minTownHall());
            t.putInt("nextPrestige", next.minPrestige());
        }
        t.putInt("citizens", c.colony().stats().citizens());
        t.putInt("army", c.armySize());
        t.putInt("armyLimit", armyLimit(c));
        var mb = io.github.iixtapout.rebuildrome.monument.MonumentService.bonuses(c.level(), c.colony().id());
        t.putInt("prestige", mb.getOrDefault(io.github.iixtapout.rebuildrome.monument.Bonus.PRESTIGE, 0));
        t.putInt("monuments", io.github.iixtapout.rebuildrome.monument.MonumentState.get(c.level()).built(c.colony().id()).size());
        t.putInt("barracks", c.colony().stats().level("barracks"));
        t.putInt("denarii", have(c, player, RRRegistries.DENARIUS.get()));
        ListTag units = new ListTag();
        for (CultureDefinition.UnitRole role : c.culture().unitRoles()) {
            CompoundTag u = new CompoundTag();
            u.putString("id", role.id());
            u.putString("role", role.role());
            u.putString("icon", role.items().isEmpty() ? "minecraft:iron_sword" : role.items().get(0).toString());
            u.putString("weapon", role.items().stream().filter(id -> {
                var it = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
                return Garrison.slotOf(it) == net.minecraft.world.entity.EquipmentSlot.MAINHAND;
            }).findFirst().map(ResourceLocation::toString).orElse(""));
            u.putInt("denarii", discounted(c, role.cost().denarii()));
            u.putString("needTier", CityTierRegistry.INSTANCE.byOrder(RecruitmentRules.requiredTierOrder(role.minTier()))
                    .map(CityTierDefinition::translationKey).orElse(""));
            u.putInt("needBarracks", RecruitmentRules.requiredBarracks(role.minTier()));
            ListTag items = new ListTag();
            for (var e : role.cost().items().entrySet()) {
                CompoundTag it = new CompoundTag();
                it.putString("id", e.getKey().toString());
                it.putInt("count", io.github.iixtapout.rebuildrome.core.Pace.price(e.getValue()));
                it.putInt("have", BuiltInRegistries.ITEM.getOptional(e.getKey()).map(item -> have(c, player, item)).orElse(0));
                items.add(it);
            }
            u.put("items", items);
            u.putString("status", status(c, player, role).name());
            units.add(u);
        }
        t.put("units", units);
        t.put("peoples", AuxiliaService.offer(c));
        t.put("captives", io.github.iixtapout.rebuildrome.captive.CaptiveService.offer(c.level(), c.colony().id()));
        t.putInt("auxilia", AuxiliaService.count(c.level(), c.colony().id()));
        t.putInt("auxiliaLimit", AuxiliaRules.limit(armyLimit(c)));
        // legion overview: every recruited soldier of this colony (loaded ones with health, distance and rations)
        ListTag legion = new ListTag();
        for (var id : EmpireState.get(c.level()).army(c.colony().id())) {
            CompoundTag s = new CompoundTag();
            if (c.level().getEntity(id) instanceof Mob m && m.isAlive()) {
                CompoundTag man = m.getPersistentData().getCompound(ARMY_KEY);
                s.putString("role", man.getString("role"));
                if (man.contains("culture")) {                                          // an auxiliary: his people, and his helmet as the picture
                    s.putString("culture", man.getString("culture"));
                    s.putString("icon", BuiltInRegistries.ITEM.getKey(m.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem()).toString());
                }
                s.putInt("rank", io.github.iixtapout.rebuildrome.military.veteran.VeteranService.rank(m));
                s.putDouble("progress", io.github.iixtapout.rebuildrome.military.veteran.VeteranRules.progress(io.github.iixtapout.rebuildrome.military.veteran.VeteranService.xp(m)));
                s.putString("name", m.getPersistentData().getCompound(io.github.iixtapout.rebuildrome.military.veteran.VeteranService.TAG).getString("name"));
                var focus = io.github.iixtapout.rebuildrome.military.training.TrainingService.focus(m);
                s.putString("focus", focus == null ? "" : focus.id);
                s.putInt("mastery", (int) Math.round(100 * io.github.iixtapout.rebuildrome.military.training.TrainingService.mastery(m)));
                s.putBoolean("drilling", io.github.iixtapout.rebuildrome.military.training.TrainingService.drilling(m));
                s.putFloat("health", m.getHealth());
                s.putFloat("maxHealth", m.getMaxHealth());
                s.putInt("dist", (int) Math.sqrt(m.blockPosition().distSqr(board)));
                s.putInt("food", Integrations.units().foodCount(m));
                s.putBoolean("loaded", true);
            } else {
                s.putBoolean("loaded", false);
            }
            legion.add(s);
        }
        legion.sort((a, b) -> Integer.compare(((CompoundTag) b).getInt("rank"), ((CompoundTag) a).getInt("rank")));      // veterans first
        t.put("legion", legion);
        t.putBoolean("campus", io.github.iixtapout.rebuildrome.military.training.TrainingService.campus(c.level(), c.colony().id()).isPresent());
        t.put("tactics", io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders.menu(player).getList("tactics", net.minecraft.nbt.Tag.TAG_COMPOUND));
        if (io.github.iixtapout.rebuildrome.core.RRConfig.ARMY_PAY.get()) {
            t.putInt("pay", Stipendium.due(c.level(), c.colony().id()));
            t.putInt("unpaid", EmpireState.get(c.level()).unpaidDays(c.colony().id()));
        }
        t.putInt("warehouseFood", Integrations.colonies().countMatching(c.level(), c.colony().id(),
                st -> st.has(net.minecraft.core.component.DataComponents.FOOD)));
        t.merge(io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.realmsTag(player));
        t.merge(io.github.iixtapout.rebuildrome.industry.IndustryService.menu(c.level(), c.colony()));
        return Optional.of(t);
    }

    private static RecruitmentRules.Status status(Context c, ServerPlayer player, CultureDefinition.UnitRole role) {
        var s = RecruitmentRules.check(role.minTier(), c.tier().order(), c.colony().stats().level("barracks"), c.armySize(), armyLimit(c));
        if (s != RecruitmentRules.Status.OK) return s;
        return affordable(c, player, role.cost()) ? s : RecruitmentRules.Status.COST;
    }

    private static int have(Context c, ServerPlayer player, Item item) {
        return player.getInventory().countItem(item) + Integrations.colonies().countInStorage(c.level(), c.colony().id(), item);
    }

    /** Army limit of the city tier plus the bonus of the prestige buildings and of the player's skills. */
    static int armyLimit(Context c) {
        return c.tier().armyLimit() + io.github.iixtapout.rebuildrome.monument.MonumentService.bonus(c.level(), c.colony().id(),
                io.github.iixtapout.rebuildrome.monument.Bonus.ARMY_LIMIT) + io.github.iixtapout.rebuildrome.skill.SkillService.armyLimit(c.player());
    }

    /** Denarii after the recruiting discount of the colony's prestige buildings (castellum, amphitheatre …). */
    static int discounted(Context c, int denarii) {
        return io.github.iixtapout.rebuildrome.monument.MonumentRules.reduce(io.github.iixtapout.rebuildrome.core.Pace.price(denarii), io.github.iixtapout.rebuildrome.monument.MonumentService
                .bonus(c.level(), c.colony().id(), io.github.iixtapout.rebuildrome.monument.Bonus.RECRUIT_DISCOUNT)
                + io.github.iixtapout.rebuildrome.skill.SkillService.recruitDiscount(c.player()));
    }

    private static Map<Item, Integer> needs(Context c, CultureDefinition.Cost cost) {
        Map<Item, Integer> m = new LinkedHashMap<>();
        if (cost.denarii() > 0) m.put(RRRegistries.DENARIUS.get(), discounted(c, cost.denarii()));
        cost.items().forEach((id, n) -> BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> m.merge(item, io.github.iixtapout.rebuildrome.core.Pace.price(n), Integer::sum)));
        return m;
    }

    static boolean affordable(Context c, ServerPlayer player, CultureDefinition.Cost cost) {
        for (var e : needs(c, cost).entrySet()) if (have(c, player, e.getKey()) < e.getValue()) return false;
        return true;
    }

    /** Pays the cost; denarii from the player first, goods from the warehouse first. */
    static void pay(Context c, ServerPlayer player, CultureDefinition.Cost cost) {
        for (var e : needs(c, cost).entrySet()) {
            Item item = e.getKey();
            int left = e.getValue();
            boolean playerFirst = item == RRRegistries.DENARIUS.get();
            if (!playerFirst) left -= Integrations.colonies().takeFromStorage(c.level(), c.colony().id(), item, left);
            left -= takeFromPlayer(player, item, left);
            if (left > 0) left -= Integrations.colonies().takeFromStorage(c.level(), c.colony().id(), item, left);
        }
    }

    public static int takeFromPlayer(ServerPlayer player, Item item, int count) {
        int taken = 0;
        var inv = player.getInventory();
        for (int s = 0; s < inv.getContainerSize() && taken < count; s++) {
            ItemStack st = inv.getItem(s);
            if (st.is(item)) {
                int n = Math.min(count - taken, st.getCount());
                st.shrink(n);
                taken += n;
            }
        }
        return taken;
    }

    /** He writes from Rome: treaties and stores are possible, men are not hired by letter. */
    static boolean remote(ServerPlayer player, BlockPos board) { return player.blockPosition().distSqr(board) > 200 * 200; }

    /** Recruits one soldier of the role; returns the soldier or empty (reason told to the player). */
    public static Optional<Mob> recruit(ServerPlayer player, BlockPos board, String roleId) {
        var ctx = remote(player, board) ? Optional.<Context>empty() : context(player, board, true);
        if (ctx.isEmpty()) return Optional.empty();
        Context c = ctx.get();
        var role = c.culture().unitRoles().stream().filter(r -> r.id().equals(roleId)).findFirst();
        if (role.isEmpty()) return Optional.empty();
        var status = status(c, player, role.get());
        if (status != RecruitmentRules.Status.OK) {
            player.displayClientMessage(Component.translatable("rebuildrome.recruit.status." + status.name().toLowerCase()).withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        Optional<Mob> man = enlist(c, player, board, role.get());
        if (man.isEmpty()) return man;
        pay(c, player, role.get().cost());
        player.sendSystemMessage(Component.translatable("rebuildrome.recruit.success",
                Component.translatable("rebuildrome.unit." + role.get().id()), c.colony().name()).withStyle(ChatFormatting.GOLD));
        RebuildRome.LOGGER.info("{} recruited {} for colony {}", player.getName().getString(), role.get().id(), c.colony().name());
        open(player, board); // refresh the menu
        return man;
    }

    /** A man who joins without pay (a captive taken into service); empty and a word to the player if the army is full. */
    public static Optional<Mob> enlistFree(ServerPlayer player, BlockPos board, CultureDefinition.UnitRole role) {
        var ctx = context(player, board, true);
        if (ctx.isEmpty()) return Optional.empty();
        if (ctx.get().armySize() >= armyLimit(ctx.get())) {
            player.displayClientMessage(Component.translatable("rebuildrome.captive.army_full").withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        return enlist(ctx.get(), player, board, role);
    }

    /** A soldier of somebody else who obeys the player for a while: he belongs to no colony, costs nothing and counts for no army. */
    public static Optional<Mob> lend(ServerPlayer player, CultureDefinition.UnitRole role, BlockPos at) {
        ServerLevel level = player.serverLevel();
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(role.entity());
        if (type.isEmpty() || !(type.get().spawn(level, at, MobSpawnType.MOB_SUMMONED) instanceof Mob mob)) return Optional.empty();
        if (!Integrations.units().hire(mob, player)) { mob.discard(); return Optional.empty(); }
        io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.outfit(mob, role, level.getRandom().nextLong());
        mob.setPersistenceRequired();
        mob.setCustomName(Component.translatable("rebuildrome.unit." + role.id()));
        Garrison.provide(level, mob, role, new java.util.Random());
        return Optional.of(mob);
    }

    /** A new soldier of the role steps up in front of the board, equipped and in the colony's army; not paid for yet. */
    static Optional<Mob> enlist(Context c, ServerPlayer player, BlockPos board, CultureDefinition.UnitRole role) {
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(role.entity());
        if (type.isEmpty()) return Optional.empty();
        var state = c.level().getBlockState(board);
        var facing = state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.getValue(HorizontalDirectionalBlock.FACING)
                : net.minecraft.core.Direction.NORTH;
        BlockPos at = Duty.surface(c.level(), board.getX() + facing.getStepX() * 2, board.getZ() + facing.getStepZ() * 2);
        Entity e = type.get().spawn(c.level(), at, MobSpawnType.MOB_SUMMONED);
        if (!(e instanceof Mob mob)) return Optional.empty();
        if (!Integrations.units().hire(mob, player)) {
            mob.discard();
            player.displayClientMessage(Component.translatable("rebuildrome.recruit.recruits_limit").withStyle(ChatFormatting.RED), true);
            return Optional.empty();
        }
        io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.outfit(mob, role, c.level().getRandom().nextLong());
        mob.setPersistenceRequired();
        mob.setCustomName(Component.translatable("rebuildrome.unit." + role.id()));
        CompoundTag army = new CompoundTag();
        army.putInt("colony", c.colony().id());
        army.putString("role", role.id());
        mob.getPersistentData().put(ARMY_KEY, army);
        EmpireState.get(c.level()).addSoldier(c.colony().id(), mob.getUUID());
        io.github.iixtapout.rebuildrome.rome.experts.ExpertService.enlisted(c.level(), c.colony().id(), mob);
        Garrison.provide(c.level(), mob, role, new java.util.Random());
        return Optional.of(mob);
    }

    /**
     * Orders for the whole legion of the board's colony: "rally" = form up in rows of five in front of the board,
     * "follow" = follow the player, "hold" = stand where they are. Only loaded soldiers hear the order.
     */
    public static int armyCommand(ServerPlayer player, BlockPos board, String command) {
        var ctx = context(player, board, true);
        if (ctx.isEmpty()) return 0;
        Context c = ctx.get();
        var state = c.level().getBlockState(board);
        var facing = state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.getValue(HorizontalDirectionalBlock.FACING)
                : net.minecraft.core.Direction.NORTH;
        var side = facing.getClockWise();
        if (command.startsWith("take:")) {                                                  // goods from the storehouse: take:<count>:<item id>
            String[] a = command.split(":", 3);
            int n = a.length < 3 ? 0 : io.github.iixtapout.rebuildrome.industry.IndustryService.take(player, c.colony().id(), a[2], Math.min(640, Integer.parseInt(a[1])));
            open(player, board);
            return n;
        }
        if (command.startsWith("drill:")) {
            var focus = io.github.iixtapout.rebuildrome.military.training.TrainingRules.Focus.byId(command.substring(6));
            int men = focus == null ? 0 : io.github.iixtapout.rebuildrome.military.training.TrainingService.send(c.level(), c.colony().id(), focus);
            player.displayClientMessage(Component.translatable(men == 0 ? "rebuildrome.drill.nobody" : "rebuildrome.drill.sent", men,
                    Component.translatable("rebuildrome.drill." + (focus == null ? "shield" : focus.id))).withStyle(men == 0 ? ChatFormatting.RED : ChatFormatting.GOLD), true);
            open(player, board);
            return men;
        }
        for (var id : EmpireState.get(c.level()).army(c.colony().id()))                    // every other order ends the drill
            if (c.level().getEntity(id) instanceof Mob m) io.github.iixtapout.rebuildrome.military.training.TrainingService.dismiss(m);
        // formations: line up on the drill ground in front of the board; "rally" ends a formation, the rest steers it
        var tactic = io.github.iixtapout.rebuildrome.military.tactics.Tactic.byId(command);
        var formation = io.github.iixtapout.rebuildrome.military.tactics.FormationState.get(c.level()).ownedBy(player.getUUID());
        if (tactic.isPresent() || formation != null) {
            var ground = net.minecraft.world.phys.Vec3.atBottomCenterOf(board.relative(facing, 8));
            int men = io.github.iixtapout.rebuildrome.military.tactics.TacticsOrders.order(player, command.equals("rally") ? "loose" : command, ground, facing.toYRot());
            if (!command.equals("rally")) {
                open(player, board);
                return men;
            }
        }
        int n = 0;
        for (var id : EmpireState.get(c.level()).army(c.colony().id())) {
            if (!(c.level().getEntity(id) instanceof Mob m) || !m.isAlive()) continue;
            switch (command) {
                case "rally" -> {
                    int row = n / 5, col = n % 5 - 2;
                    int dx = facing.getStepX() * (3 + row * 2) + side.getStepX() * col * 2;
                    int dz = facing.getStepZ() * (3 + row * 2) + side.getStepZ() * col * 2;
                    Integrations.units().holdPosition(m, Duty.surface(c.level(), board.getX() + dx, board.getZ() + dz));
                }
                case "follow" -> Integrations.units().followOwner(m);
                case "hold" -> Integrations.units().holdPosition(m, m.blockPosition());
                default -> { return 0; }
            }
            n++;
        }
        player.displayClientMessage(Component.translatable("rebuildrome.legion.ordered." + command, n).withStyle(ChatFormatting.GOLD), true);
        open(player, board);
        return n;
    }

    /** Fallen soldiers leave the army (frees a slot of the army limit). */
    public static void onDeath(LivingDeathEvent event) {
        var data = event.getEntity().getPersistentData();
        if (!data.contains(ARMY_KEY) || !(event.getEntity().level() instanceof ServerLevel level)) return;
        EmpireState.get(level).removeSoldier(data.getCompound(ARMY_KEY).getInt("colony"), event.getEntity().getUUID());
        AuxiliaState.get(level).left(event.getEntity().getUUID());
    }
}
