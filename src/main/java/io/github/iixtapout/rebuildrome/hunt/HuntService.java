package io.github.iixtapout.rebuildrome.hunt;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.map.MapService;
import io.github.iixtapout.rebuildrome.quest.QuestService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Big game (docs/systeme/jagd.md): a settlement tells of a named beast that haunts its land. It is there once somebody
 * comes near its lair, larger and stronger than its kin, and attacks. Whoever brings it down has a trophy and the reward.
 */
public final class HuntService {
    private HuntService() {}

    /** Persistent tag on named beasts. */
    public static final String TAG = "rebuildrome_beast";
    private static final int NEAR = 100, SIGHT = 18, ROAM = 55;

    /** Finds a lair in the land around the settlement; empty if no kind of beast lives there. */
    public static Optional<HuntState.Beast> create(ServerLevel level, SettlementState s, Random rnd) {
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        for (int n = 0; n < 16; n++) {
            double w = rnd.nextDouble() * 2 * Math.PI, far = 120 + rnd.nextInt(130);
            int x = s.center().getX() + (int) (Math.cos(w) * far), z = s.center().getZ() + (int) (Math.sin(w) * far);
            var biome = source.getNoiseBiome(x >> 2, (level.getSeaLevel() + 8) >> 2, z >> 2, sampler);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) continue;
            List<BeastKind> fit = BeastKind.Registry.INSTANCE.all().values().stream().filter(k -> k.entity().isPresent() && k.at(biome)).toList();
            if (fit.isEmpty()) continue;
            BeastKind k = fit.get(rnd.nextInt(fit.size()));
            return Optional.of(add(level, k, new BlockPos(x, level.getSeaLevel() + 8, z), rnd));
        }
        return Optional.empty();
    }

    public static HuntState.Beast add(ServerLevel level, BeastKind k, BlockPos lair, Random rnd) {
        var b = new HuntState.Beast(UUID.randomUUID(), k.id(), 1 + rnd.nextInt(k.names()), lair);
        HuntState.get(level).add(b);
        return b;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % 20 != 11) return;
        HuntState st = HuntState.get(level);
        for (HuntState.Beast b : List.copyOf(st.beasts())) {
            ServerPlayer near = level.players().stream().filter(p -> !p.isSpectator() && Math.hypot(p.getX() - b.lair.getX(), p.getZ() - b.lair.getZ()) < NEAR)
                    .min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(b.lair.getX(), p.getY(), b.lair.getZ()))).orElse(null);
            if (near == null || !level.isPositionEntityTicking(b.lair)) continue;
            Mob beast = b.entity == null ? null : level.getEntity(b.entity) instanceof Mob m && m.isAlive() ? m : null;
            if (beast == null) {
                if (b.entity == null || ++b.missing > 20) spawn(level, st, b);
                continue;
            }
            b.missing = 0;
            roam(level, b, beast);
        }
    }

    private static void spawn(ServerLevel level, HuntState st, HuntState.Beast b) {
        BeastKind k = BeastKind.Registry.INSTANCE.all().get(b.kind);
        var type = k == null ? null : k.entity().orElse(null);
        if (type == null) return;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.lair);
        if (!(type.spawn(level, at, MobSpawnType.EVENT) instanceof Mob m)) return;
        if (m instanceof AgeableMob a) a.setAge(0);
        BeastKind.dress(m, k.nbt());
        set(m, Attributes.MAX_HEALTH, k.health());
        m.setHealth(m.getMaxHealth());
        if (m.getAttribute(Attributes.ATTACK_DAMAGE) != null) m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(m.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * k.strength());
        set(m, Attributes.SCALE, k.scale());
        set(m, Attributes.KNOCKBACK_RESISTANCE, 0.7);
        set(m, Attributes.FOLLOW_RANGE, 32);
        m.setPersistenceRequired();
        m.setCustomName(b.title().copy().withStyle(ChatFormatting.RED));
        m.setCustomNameVisible(true);
        m.getPersistentData().putUUID(TAG, b.id);
        b.entity = m.getUUID();
        b.missing = 0;
        st.setDirty();
        RebuildRome.LOGGER.info("Beast {} at {}", b.kind, at);
    }

    private static void set(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        if (m.getAttribute(a) != null) m.getAttribute(a).setBaseValue(v);
    }

    /** It attacks whoever comes too close and otherwise stays near its lair. */
    private static void roam(ServerLevel level, HuntState.Beast b, Mob m) {
        if (m.getTarget() != null && m.getTarget().isAlive()) return;
        LivingEntity prey = level.getNearestPlayer(m.getX(), m.getY(), m.getZ(), SIGHT, p -> p instanceof ServerPlayer q && !q.isCreative() && !q.isSpectator() && !q.isInvisible());
        if (prey != null) {
            m.setTarget(prey);
            level.playSound(null, m.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.2f, 1.3f);
        } else if (Math.hypot(m.getX() - b.lair.getX(), m.getZ() - b.lair.getZ()) > ROAM) {
            BlockPos home = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.lair);
            m.getNavigation().moveTo(home.getX(), home.getY(), home.getZ(), 1);
        }
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob m) || !m.getPersistentData().hasUUID(TAG) || !(m.level() instanceof ServerLevel level)) return;
        UUID id = m.getPersistentData().getUUID(TAG);
        HuntState st = HuntState.get(level);
        HuntState.Beast b = st.of(id);
        if (b == null) return;
        st.remove(id);
        ServerPlayer hero = hunter(level, m, event.getSource().getEntity());
        QuestService.onBeastSlain(level, id, hero);
        if (hero == null) return;
        io.github.iixtapout.rebuildrome.skill.Deeds.count(hero, "hunts");
        hero.sendSystemMessage(Component.translatable("rebuildrome.hunt.slain", b.title()).withStyle(ChatFormatting.GOLD));
        DiplomacyState.get(level).addChronicle(DiplomacyService.day(level), "rebuildrome.chronicle.hunt", hero.getGameProfile().getName());
        MapService.send(hero);
    }

    /** The player himself, the master of the soldier who did it, or whoever is closest. */
    private static ServerPlayer hunter(ServerLevel level, Mob m, net.minecraft.world.entity.Entity by) {
        if (by instanceof ServerPlayer p) return p;
        if (by instanceof Mob s) for (ServerPlayer p : level.players()) if (Integrations.units().isOwnedBy(s, p.getUUID())) return p;
        return level.getNearestPlayer(m, 40) instanceof ServerPlayer p ? p : null;
    }

    /** Trophies: from a named beast for certain, from its kin one time in six. */
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Mob m) || m.isBaby()) return;
        boolean named = m.getPersistentData().hasUUID(TAG);
        if (!named && !(event.getSource().getEntity() instanceof ServerPlayer)) return;
        for (BeastKind k : BeastKind.Registry.INSTANCE.all().values()) {
            if (k.trophy().isEmpty() || k.entity().orElse(null) != m.getType() || !named && m.getRandom().nextInt(6) != 0) continue;
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(k.trophy())).ifPresent(i -> event.getDrops().add(new ItemEntity(m.level(), m.getX(), m.getY() + 0.3, m.getZ(), new ItemStack(i))));
            return;
        }
    }
}
