package io.github.iixtapout.rebuildrome.siege;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Shuts the gates of a walled place when enemies come near and there is somebody to defend it, wears them down blow by blow, breaks
 * them, mends them when it has been quiet for a day.
 */
public final class GateService {
    private GateService() {}

    private static final double WATCH = 150;

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long now = level.getGameTime();
            if (now % 20 != 11) continue;
            if (RRConfig.SIEGES.get()) for (Strongholds.Place p : Strongholds.near(level, WATCH)) watch(level, p, now);
            else for (TownGate g : List.copyOf(SiegeState.get(level).gates())) if (level.isLoaded(g.foot)) { open(level, g); SiegeState.get(level).remove(g); }
            SiegeWorks.tick(level, now);
            Scaling.tick(level, now);
        }
    }

    /** One look round from the walls of a place. */
    public static void watch(ServerLevel level, Strongholds.Place place, long now) {
        SiegeState st = SiegeState.get(level);
        int defenders = -1;
        for (int[] door : place.doors()) {
            BlockPos at = new BlockPos(door[0], place.center().getY(), door[1]);
            if (!level.isPositionEntityTicking(at)) continue;
            TownGate g = st.near(at);
            List<LivingEntity> foes = enemies(level, place.faction(), at, SiegeRules.OPEN);
            boolean near = foes.stream().anyMatch(e -> Math.hypot(e.getX() - at.getX(), e.getZ() - at.getZ()) < SiegeRules.CLOSE);
            if (g == null) {
                if (!near) continue;
                g = Strongholds.find(level, place, door);
                if (g == null) continue;
                st.add(g);
            }
            if (g.full != place.strength()) { g.left = Math.max(1, g.left * place.strength() / Math.max(1, g.full)); g.full = place.strength(); }
            if (!foes.isEmpty()) g.enemy = now;
            if (g.broken) {
                if (now - Math.max(g.enemy, g.struck) > SiegeRules.MEND) { g.broken = false; g.left = g.full; st.setDirty(); }
                continue;
            }
            if (defenders < 0) defenders = place.defenders(level);
            if (defenders == 0 || now - g.enemy > SiegeRules.CALM) {
                if (g.closed) open(level, g);
                if (g.left < g.full && now - g.struck > SiegeRules.MEND) { g.left = g.full; st.setDirty(); }
                continue;
            }
            if (g.closed && now < g.ajar || !g.closed && !near) continue;
            if (g.closed && level.getBlockState(g.cells.getFirst()).getBlock() instanceof TownGateBlock) continue;
            if (close(level, g)) tell(level, place, g, foes, now);
        }
    }

    /** Soldiers and players of realms at war with {@code faction} round a place. */
    static List<LivingEntity> enemies(ServerLevel level, String faction, BlockPos at, double range) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(range, 40, range), e -> e.isAlive() && !e.isSpectator() && enemy(faction, e)
                && Math.hypot(e.getX() - at.getX(), e.getZ() - at.getZ()) < range);
    }

    static boolean enemy(String faction, LivingEntity e) {
        var team = e.getTeam();
        return team != null && !team.getName().equals(faction) && Integrations.factions().getRelation(faction, team.getName()) == FactionAccess.Relation.ENEMY;
    }

    // ------------------------------------------------------------------ open and shut

    /** False while somebody stands in the way. */
    public static boolean close(ServerLevel level, TownGate g) {
        for (BlockPos c : g.cells) if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(c), LivingEntity::isAlive).isEmpty()) return false;
        g.closed = true;
        BlockState leaf = RRRegistries.TOWN_GATE.get().defaultBlockState().setValue(TownGateBlock.AXIS, g.out.getClockWise().getAxis()).setValue(TownGateBlock.WEAR, SiegeRules.wear(g.left, g.full));
        for (BlockPos c : g.cells) if (level.getBlockState(c).canBeReplaced()) level.setBlock(c, leaf.setValue(TownGateBlock.BAND, Math.floorMod(c.getY() - g.foot.getY(), 2) == 0), FLAGS);
        level.playSound(null, g.foot, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 3f, 0.5f);
        level.playSound(null, g.foot, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 2f, 0.6f);
        SiegeState.get(level).setDirty();
        return true;
    }

    public static void open(ServerLevel level, TownGate g) {
        g.closed = false;
        clear(level, g);
        level.playSound(null, g.foot, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 2.5f, 0.5f);
        SiegeState.get(level).setDirty();
    }

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static void clear(ServerLevel level, TownGate g) {
        for (BlockPos c : g.cells) if (level.getBlockState(c).getBlock() instanceof TownGateBlock) level.setBlock(c, Blocks.AIR.defaultBlockState(), FLAGS);
    }

    /** One of the town's own people wants through: open for six seconds, but not in the face of the enemy. */
    static boolean knock(ServerLevel level, BlockPos pos, ServerPlayer p) {
        TownGate g = SiegeState.get(level).at(pos);
        if (g == null) { level.removeBlock(pos, false); return true; }                                   // a leftover that belongs to nothing
        var place = Strongholds.near(level, WATCH + 60).stream().filter(x -> x.id().equals(g.place)).findFirst().orElse(null);
        if (place == null || p.getTeam() == null || !p.getTeam().getName().equals(place.faction())) return false;
        if (!enemies(level, place.faction(), g.foot, 7).isEmpty()) {
            p.displayClientMessage(Component.translatable("rebuildrome.siege.not_now").withStyle(ChatFormatting.RED), true);
            return true;
        }
        g.ajar = level.getGameTime() + 120;
        clear(level, g);
        level.playSound(null, g.foot, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 2f, 0.6f);
        return true;
    }

    // ------------------------------------------------------------------ damage

    public static TownGate at(ServerLevel level, BlockPos pos) { return SiegeState.get(level).at(pos); }

    static void chop(ServerLevel level, BlockPos pos, Player p) {
        TownGate g = at(level, pos);
        if (g == null || !g.holds() || p.getAttackStrengthScale(0.5f) < 0.6f) return;
        p.resetAttackStrengthTicker();
        hit(level, g, SiegeRules.chop(p.getAttributeValue(Attributes.ATTACK_DAMAGE)), p);
    }

    /** Takes strength from the gate; true if it gave way. */
    public static boolean hit(ServerLevel level, TownGate g, int damage, LivingEntity by) {
        if (!g.holds() || damage <= 0) return false;
        int before = SiegeRules.wear(g.left, g.full);
        g.left -= damage;
        g.struck = level.getGameTime();
        SiegeState.get(level).setDirty();
        if (g.left <= 0) { shatter(level, g, by); return true; }
        int wear = SiegeRules.wear(g.left, g.full);
        if (wear != before) for (BlockPos c : g.cells) {
            BlockState s = level.getBlockState(c);
            if (s.getBlock() instanceof TownGateBlock) level.setBlock(c, s.setValue(TownGateBlock.WEAR, wear), FLAGS);
        }
        level.playSound(null, g.foot, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, damage > 6 ? 2.5f : 1f, damage > 6 ? 0.6f : 0.9f);
        bar(level, g);
        return false;
    }

    /** Everybody near sees how much the gate still stands. */
    private static void bar(ServerLevel level, TownGate g) {
        int n = (int) Math.ceil(20.0 * g.left / g.full);
        var word = Component.translatable("rebuildrome.siege.gate").append(" ").append(Component.literal("|".repeat(n)).withStyle(ChatFormatting.GOLD)).append(Component.literal("|".repeat(20 - n)).withStyle(ChatFormatting.DARK_GRAY));
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(g.foot.getCenter()) < 40 * 40) p.displayClientMessage(word, true);
    }

    private static void shatter(ServerLevel level, TownGate g, LivingEntity by) {
        g.left = 0;
        g.broken = true;
        g.closed = false;
        for (BlockPos c : g.cells) if (level.getBlockState(c).getBlock() instanceof TownGateBlock) level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, c, Block.getId(level.getBlockState(c)));
        clear(level, g);
        // the last beams lie about in the way
        Direction right = g.out.getClockWise();
        for (int k = -2; k <= 2; k += 2) {
            BlockPos p = g.foot.relative(right, k).relative(g.out, -1);
            if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.random.nextInt(3) > 0)
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, p, Block.getId(RRRegistries.TOWN_GATE.get().defaultBlockState()));
        }
        level.playSound(null, g.foot, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 4f, 0.5f);
        level.playSound(null, g.foot, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2f, 1.1f);
        for (ServerPlayer p : level.players())
            if (p.distanceToSqr(g.foot.getCenter()) < 90 * 90) p.sendSystemMessage(Component.translatable("rebuildrome.siege.broken").withStyle(ChatFormatting.GOLD));
        RebuildRome.LOGGER.info("[Siege] a gate at {} gives way", g.foot.toShortString());
        SiegeState.get(level).setDirty();
    }

    /** Powder and creepers wear a gate down like everything else, they do not blow single planks out of it. */
    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        java.util.Set<TownGate> hit = new java.util.HashSet<>();
        event.getAffectedBlocks().removeIf(p -> {
            TownGate g = level.getBlockState(p).getBlock() instanceof TownGateBlock ? at(level, p) : null;
            if (g != null) hit.add(g);
            return g != null;
        });
        var c = event.getExplosion().center();
        for (TownGate g : hit) hit(level, g, SiegeRules.blast(event.getExplosion().radius(), Math.sqrt(g.foot.above(2).getCenter().distanceToSqr(c))), event.getExplosion().getIndirectSourceEntity());
    }

    /** A man who was saved on a ladder comes back with both feet on the ground. */
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().isNoGravity() && event.getEntity().getPersistentData().contains(io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.UNIT_KEY))
            event.getEntity().setNoGravity(false);
    }

    private static void tell(ServerLevel level, Strongholds.Place place, TownGate g, List<LivingEntity> foes, long now) {
        SiegeState st = SiegeState.get(level);
        RebuildRome.LOGGER.info("[Siege] {} shuts its gate at {} ({} enemies, {} pieces, strength {})", place.name(), g.foot.toShortString(), foes.size(), g.cells.size(), g.left);
        if (now < st.told.getOrDefault(place.id(), 0L)) return;
        st.told.put(place.id(), now + 6000);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(g.foot.getCenter()) > 130 * 130 || p.getTeam() == null) continue;
            if (enemy(place.faction(), p)) p.sendSystemMessage(Component.translatable("rebuildrome.siege.shut", place.name()).withStyle(ChatFormatting.RED));
            else if (p.getTeam().getName().equals(place.faction())) p.sendSystemMessage(Component.translatable("rebuildrome.siege.shut_own").withStyle(ChatFormatting.YELLOW));
        }
    }
}
