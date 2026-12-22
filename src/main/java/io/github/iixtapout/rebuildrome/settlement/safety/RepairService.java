package io.github.iixtapout.rebuildrome.settlement.safety;

import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Creepers tear holes into foreign villages; their people close them again. What an explosion breaks there is written
 * down (nothing drops), and when it is quiet a man of the garrison walks over and puts it back block by block.
 */
public final class RepairService {
    private RepairService() {}

    /** On a soldier: game time until which he works on a repair ({@link io.github.iixtapout.rebuildrome.military.Duty} leaves him alone). */
    public static final String WORK = "rebuildrome_work";
    /** Quiet time after the bang, pace, and how long the others wait for the man on his way. */
    private static final int PAUSE = 300, EVERY = 8, PATIENCE = 300;
    private static final double REACH = 6;

    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !RRConfig.VILLAGE_REPAIRS.get() || event.getAffectedBlocks().isEmpty()) return;
        var c = event.getExplosion().center();
        SpawnGuard.Place place = SpawnGuard.at(level, c.x, c.y, c.z, 6);
        if (place == null || place.settlement() == null) return;       // colonies are protected by MineColonies itself
        List<RepairState.Damage> lost = new ArrayList<>();
        for (BlockPos p : event.getAffectedBlocks()) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.is(Blocks.FIRE) || s.is(Blocks.TNT)) continue;
            BlockEntity be = level.getBlockEntity(p);
            lost.add(new RepairState.Damage(p.immutable(), s, be == null ? null : be.saveWithFullMetadata(level.registryAccess())));
        }
        event.getAffectedBlocks().removeIf(p -> lost.stream().anyMatch(d -> d.pos().equals(p)));
        for (var d : lost) {
            level.removeBlockEntity(d.pos());
            level.setBlock(d.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
        RepairState.get(level).add(place.settlement(), lost, level.getGameTime() + PAUSE);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (level.getGameTime() % EVERY != 0) continue;
            RepairState st = RepairState.get(level);
            for (UUID id : st.settlements()) work(level, st, id);
        }
    }

    private static void work(ServerLevel level, RepairState st, UUID id) {
        RepairState.Site site = st.site(id);
        long now = level.getGameTime();
        if (site == null || site.damage.isEmpty() || now < site.from) return;
        RepairState.Damage next = site.damage.getFirst();
        if (!level.isLoaded(next.pos())) return;
        AABB around = new AABB(next.pos()).inflate(20);
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, around, e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive()).isEmpty()) {
            site.from = now + 100;                                     // first the monsters
            return;
        }
        Mob man = worker(level, site, id, next.pos(), now);
        if (man != null) {
            man.getPersistentData().putLong(WORK, now + 60);
            if (man.distanceToSqr(next.pos().getCenter()) > REACH * REACH && now < site.patience) {
                if (now % 40 == 0) {                                   // beside the hole, not into it
                    var way = man.position().subtract(next.pos().getCenter()).multiply(1, 0, 1).normalize().scale(3.5);
                    BlockPos stand = BlockPos.containing(next.pos().getX() + 0.5 + way.x, next.pos().getY() + 1, next.pos().getZ() + 0.5 + way.z);
                    Integrations.units().holdPosition(man, io.github.iixtapout.rebuildrome.military.Duty.surface(level, stand.getX(), stand.getZ()));
                }
                return;
            }
        }
        BlockState there = level.getBlockState(next.pos());
        if (there.canBeReplaced() && !there.is(next.state().getBlock())) {
            if (!level.isUnobstructed(next.state(), next.pos(), CollisionContext.empty())) {     // somebody stands in the hole
                if (site.damage.size() > 3) { site.damage.addLast(site.damage.removeFirst()); return; }
                for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(next.pos()))) m.teleportTo(m.getX(), next.pos().getY() + 1, m.getZ());
                if (!level.isUnobstructed(next.state(), next.pos(), CollisionContext.empty())) return;
            }
            put(level, next);
            if (man != null) {
                man.getLookControl().setLookAt(next.pos().getCenter());
                man.swing(InteractionHand.MAIN_HAND);
            }
            var sound = next.state().getSoundType(level, next.pos(), null);
            level.playSound(null, next.pos(), sound.getPlaceSound(), SoundSource.BLOCKS, 0.8f, sound.getPitch() * 0.9f);
        }
        site.patience = now + PATIENCE;
        st.done(id, next);
    }

    static void put(ServerLevel level, RepairState.Damage d) {
        level.setBlock(d.pos(), d.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (d.tile() != null) {
            CompoundTag t = d.tile();
            BlockEntity be = level.getBlockEntity(d.pos());
            if (be != null) { be.loadWithComponents(t, level.registryAccess()); be.setChanged(); level.sendBlockUpdated(d.pos(), d.state(), d.state(), Block.UPDATE_CLIENTS); }
        }
    }

    /** The man at work: the nearest one of the garrison on foot who has nothing better to do. */
    private static Mob worker(ServerLevel level, RepairState.Site site, UUID settlement, BlockPos at, long now) {
        if (site.worker != null && level.getEntity(site.worker) instanceof Mob m && m.isAlive() && free(m)) return m;
        site.worker = null;
        Mob best = null;
        double bd = Double.MAX_VALUE;
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(70, 24, 70), m -> m.isAlive() && free(m)
                && m.getPersistentData().getCompound(Garrison.GARRISON_KEY).getString("s").equals(settlement.toString()))) {
            double d = m.blockPosition().distSqr(at);
            if (d < bd) { bd = d; best = m; }
        }
        if (best != null) { site.worker = best.getUUID(); site.patience = now + PATIENCE; }
        return best;
    }

    private static boolean free(Mob m) {
        return !m.isPassenger() && !Integrations.units().inCombat(m) && FormationService.of(m) == null;
    }
}
