package io.github.iixtapout.rebuildrome.captive;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.arena.ArenaService;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Captives (docs/systeme/gefangene.md): now and then a beaten enemy soldier lays down his arms before the player or his
 * men. He is led to the city, where the player sells him back, takes him into service, sends him into the arena or lets
 * him go.
 */
public final class CaptiveService {
    private CaptiveService() {}

    private static final String TAG = "rebuildrome_captive", GONE = "rebuildrome_surrendered";
    /** Kneeling men and the tick on which they are led away. */
    private static final Map<Mob, Integer> KNEELING = new HashMap<>();
    /** Tests: every beaten man gives up. */
    public static boolean always;

    // ------------------------------------------------------------------ laying down arms

    /** The man is counted as fallen by everybody else (garrison, army, spoils); in his place one kneels who looks like him. */
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof Mob m) || !(m.level() instanceof ServerLevel level)) return;
        CompoundTag unit = m.getPersistentData().getCompound(UnitOutfitter.UNIT_KEY);
        if (unit.isEmpty() || !unit.contains("culture") || Integrations.units().owned(m) || m.getTeam() == null) return;
        Entity by = event.getSource().getEntity();
        ServerPlayer p = by instanceof ServerPlayer q ? q : by instanceof Mob s ? level.players().stream().filter(o -> Integrations.units().isOwnedBy(s, o.getUUID())).findFirst().orElse(null) : null;
        if (p == null || !always && m.getRandom().nextDouble() >= CaptiveRules.surrender(unit.getBoolean("elite"), unit.getBoolean("officer"), by == p)) return;
        var colony = Integrations.colonies().colonies(level).stream().filter(c -> Integrations.colonies().isMember(level, c.id(), p)).min(Comparator.comparingDouble(c -> c.center().distSqr(p.blockPosition())));
        var role = role(unit.getString("culture"), unit.getString("id"));
        CaptiveState st = CaptiveState.get(level);
        if (colony.isEmpty() || role.isEmpty() || st.of(colony.get().id()).size() >= CaptiveRules.ROOM) return;
        var r = role.get();
        Mob kneeling = Garrison.spawnUnit(level, r, m.blockPosition(), null);
        if (kneeling == null) return;
        String name = m.getCustomName() != null && !m.getCustomName().getString().equals(Component.translatable("rebuildrome.unit." + r.id()).getString()) ? m.getCustomName().getString() : "";
        var captive = new CaptiveState.Captive(UUID.randomUUID(), name.length() > 24 ? "" : name, unit.getString("culture"), r.id(), m.getTeam().getName(),
                CaptiveRules.ransom(r.minTier(), r.elite(), r.officer() > 0, r.mounted()), 0);
        st.add(colony.get().id(), captive);
        for (EquipmentSlot s : EquipmentSlot.values()) if (!s.isArmor()) kneeling.setItemSlot(s, ItemStack.EMPTY);
        kneeling.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 25);
        kneeling.setYBodyRot(m.getYRot());
        kneeling.setYHeadRot(m.getYRot());
        kneeling.setNoAi(true);
        kneeling.setInvulnerable(true);
        kneeling.setPose(Pose.CROUCHING);
        kneeling.addTag(TAG);
        kneeling.setCustomName(Component.translatable("rebuildrome.captive.kneels", Component.translatable("rebuildrome.unit." + r.id())).withStyle(ChatFormatting.YELLOW));
        kneeling.setCustomNameVisible(true);
        KNEELING.put(kneeling, level.getServer().getTickCount() + 80);
        m.getPersistentData().putBoolean(GONE, true);
        m.setInvisible(true);
        level.playSound(null, m.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 1.2f, 0.7f);
        p.sendSystemMessage(Component.translatable("rebuildrome.captive.taken", title(captive), captive.ransom()).withStyle(ChatFormatting.GOLD));
    }

    /** His arms stay with him. */
    public static void onDrops(LivingDropsEvent event) { if (event.getEntity().getPersistentData().getBoolean(GONE)) event.setCanceled(true); }

    public static void onJoin(EntityJoinLevelEvent event) { if (event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) event.setCanceled(true); }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<Mob, Integer>> it = KNEELING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (e.getValue() > event.getServer().getTickCount() && !e.getKey().isRemoved()) continue;
            if (e.getKey().level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.POOF, e.getKey().getX(), e.getKey().getY() + 0.8, e.getKey().getZ(), 12, 0.3, 0.5, 0.3, 0.02);
            e.getKey().discard();
            it.remove();
        }
    }

    private static Optional<CultureDefinition.UnitRole> role(String culture, String unit) {
        return CultureRegistry.INSTANCE.get(ResourceLocation.parse(culture)).flatMap(c -> c.unitRoles().stream().filter(r -> r.id().equals(unit)).findFirst());
    }

    private static Component title(CaptiveState.Captive c) {
        Component unit = Component.translatable("rebuildrome.unit." + c.unit());
        return c.name().isEmpty() ? unit : Component.literal(c.name() + " (").append(unit).append(")");
    }

    // ------------------------------------------------------------------ what becomes of them

    /** Menu content: who is held, and what he is worth. */
    public static ListTag offer(ServerLevel level, int colony) {
        ListTag out = new ListTag();
        double day = level.getServer().overworld().getDayTime() / 24000.0;
        for (var c : CaptiveState.get(level).of(colony)) {
            CompoundTag t = new CompoundTag();
            t.putString("id", c.id().toString());
            t.putString("name", c.name());
            t.putString("culture", ResourceLocation.parse(c.culture()).getPath());
            t.putString("unit", c.unit());
            t.putInt("ransom", Pace.reward(c.ransom()));
            t.putBoolean("rests", c.rest() > day);
            role(c.culture(), c.unit()).ifPresent(r -> t.putString("icon", r.items().isEmpty() ? "minecraft:iron_sword" : r.items().get(0).toString()));
            out.add(t);
        }
        return out;
    }

    /** {@code <id>:ransom|serve|arena|free}; returns whether it was done. */
    public static boolean act(ServerPlayer p, BlockPos board, String order) {
        ServerLevel level = p.serverLevel();
        var colony = Integrations.colonies().colonyAt(level, board).orElse(null);
        String[] a = order.split(":");
        if (colony == null || a.length != 2 || p.distanceToSqr(board.getCenter()) > 100 || !Integrations.colonies().isMember(level, colony.id(), p)) return false;
        CaptiveState st = CaptiveState.get(level);
        var c = st.find(colony.id(), a[0]);
        if (c == null) return false;
        boolean done = switch (a[1]) {
            case "ransom" -> {
                for (int left = Pace.reward(c.ransom()); left > 0; left -= 64) p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), Math.min(64, left)));
                thank(p, c, CaptiveRules.RANSOM_REP);
                p.sendSystemMessage(Component.translatable("rebuildrome.captive.ransomed", title(c), Pace.reward(c.ransom())).withStyle(ChatFormatting.GOLD));
                yield true;
            }
            case "free" -> {
                thank(p, c, CaptiveRules.FREED_REP);
                p.sendSystemMessage(Component.translatable("rebuildrome.captive.freed", title(c)).withStyle(ChatFormatting.GREEN));
                yield true;
            }
            case "serve" -> role(c.culture(), c.unit()).flatMap(r -> RecruitmentService.enlistFree(p, board, r)).map(m -> {
                if (!c.name().isEmpty()) m.setCustomName(Component.literal(c.name()));
                p.sendSystemMessage(Component.translatable("rebuildrome.captive.serves", title(c)).withStyle(ChatFormatting.GOLD));
                return true;
            }).orElse(false);
            case "arena" -> {
                double day = level.getServer().overworld().getDayTime() / 24000.0;
                var r = role(c.culture(), c.unit());
                if (c.rest() > day || r.isEmpty()) yield false;
                boolean began = ArenaService.captive(p, colony.id(), r.get(), c.name(), CaptiveRules.rating(r.get().minTier(), r.get().elite()), won -> {
                    if (won) {
                        st.remove(colony.id(), c);
                        thank(p, c, CaptiveRules.FREED_REP);
                        p.sendSystemMessage(Component.translatable("rebuildrome.captive.won", title(c)).withStyle(ChatFormatting.GREEN));
                    } else p.sendSystemMessage(Component.translatable("rebuildrome.captive.lost", title(c)).withStyle(ChatFormatting.GRAY));
                });
                if (began) st.replace(colony.id(), c.resting(day + CaptiveRules.REST));
                yield false;                                                  // he stays until the fight is over
            }
            default -> false;
        };
        if (done) st.remove(colony.id(), c);
        RebuildRome.LOGGER.debug("Captive {}: {} {}", c.unit(), a[1], done);
        return done;
    }

    /** He leaves the camp of his city for good, to go where the player sends him; null if there is no such man. */
    public static CaptiveState.Captive release(ServerPlayer p, int colony, String id) {
        if (!Integrations.colonies().isMember(p.server.overworld(), colony, p)) return null;
        CaptiveState st = CaptiveState.get(p.serverLevel());
        var c = st.find(colony, id);
        if (c != null) st.remove(colony, c);
        return c;
    }

    /** How strong somebody is in the arena, as {@link CaptiveRules#rating}. */
    public static double rating(CaptiveState.Captive c) { return role(c.culture(), c.unit()).map(r -> CaptiveRules.rating(r.minTier(), r.elite())).orElse(1.0); }

    private static void thank(ServerPlayer p, CaptiveState.Captive c, int reputation) {
        var own = DiplomacyService.playerFaction(p);
        if (own.isEmpty() || own.get().equals(c.faction()) || !Integrations.factions().factionExists(c.faction())) return;
        var r = DiplomacyState.get(p.serverLevel()).relation(own.get(), c.faction());
        DiplomacyService.set(p.serverLevel(), own.get(), c.faction(), r.withReputation(r.reputation() + reputation));
    }
}
