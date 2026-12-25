package io.github.iixtapout.rebuildrome.military;

import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Guard posts and patrol rounds of garrison soldiers. The duty lives in the soldier's persistent entity data, so it
 * survives saving and chunk unloading without extra bookkeeping. A patrol walks its waypoints in a loop, waits briefly
 * at each, pauses while fighting and skips a waypoint it cannot reach within a minute.
 */
public final class Duty {
    public static final String KEY = "rebuildrome_duty";
    private static final int CHECK_INTERVAL = 20;   // ticks
    private static final int WAIT_CHECKS = 3;       // seconds at a waypoint
    private static final int STUCK_CHECKS = 60;     // seconds until a waypoint is skipped
    private static final double REACHED = 2.5;      // blocks (horizontal)
    private static final double WATCH = 20;         // blocks a guard keeps an eye on
    private static final double GUARD_LEASH = 12;   // a guard further away gets its post re-issued

    private Duty() {}

    public static void guard(Mob soldier, BlockPos post) {
        write(soldier, "guard", List.of(post), 0);
        Integrations.units().holdPosition(soldier, post);
    }

    public static void patrol(Mob soldier, List<BlockPos> route, int startIndex) {
        if (route.isEmpty()) return;
        int idx = Math.floorMod(startIndex, route.size());
        write(soldier, "patrol", route, idx);
        Integrations.units().holdPosition(soldier, route.get(idx));
    }

    /** Kind of those who walk through the streets of a town with others (docs/systeme/stadtleben.md). */
    public static final String STREETS = "streets";

    /** From now on he walks his rounds through the town he is in; while nobody is there he stands where he is. */
    public static void streets(Mob soldier) {
        write(soldier, STREETS, List.of(soldier.blockPosition()), 0);
        Integrations.units().holdPosition(soldier, soldier.blockPosition());
    }

    public static void end(Mob soldier) { soldier.getPersistentData().remove(KEY); }

    /** Where he is to stand, or the first point of his round. */
    public static BlockPos post(Mob soldier) {
        long[] r = soldier.getPersistentData().getCompound(KEY).getLongArray("route");
        return r.length == 0 ? soldier.blockPosition() : BlockPos.of(r[0]);
    }

    public static String kind(Mob soldier) {
        return soldier.getPersistentData().getCompound(KEY).getString("kind");
    }

    public static int waypointIndex(Mob soldier) {
        return soldier.getPersistentData().getCompound(KEY).getInt("idx");
    }

    private static void write(Mob soldier, String kind, List<BlockPos> route, int idx) {
        CompoundTag t = new CompoundTag();
        t.putString("kind", kind);
        t.putLongArray("route", route.stream().mapToLong(BlockPos::asLong).toArray());
        t.putInt("idx", idx);
        soldier.getPersistentData().put(KEY, t);
    }

    /** Surface position for a plan point (street or plaza paving). */
    public static BlockPos surface(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        // skip barriers (test ceilings), leaves and plants: stand on the first real ground below
        while (p.getY() > level.getMinBuildHeight()) {
            var below = level.getBlockState(p.below());
            if (below.isAir() || below.is(net.minecraft.world.level.block.Blocks.BARRIER)
                    || below.is(net.minecraft.tags.BlockTags.LEAVES) || !below.blocksMotion()) p.move(0, -1, 0);
            else break;
        }
        return p.immutable();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (level.getGameTime() % CHECK_INTERVAL != 0) continue;
            for (var e : level.getAllEntities()) {
                if (e instanceof Mob mob && mob.isAlive() && mob.getPersistentData().contains(KEY)) tick(mob);
            }
        }
    }

    /** Monsters near the post are attacked before they reach the houses – creepers too, which the Recruits mod would leave alone. */
    private static boolean alarm(Mob mob) {
        net.minecraft.world.entity.LivingEntity best = null;
        double bd = WATCH * WATCH;
        for (var e : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(WATCH, 6, WATCH),
                e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive() && io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.type(e) == null)) {
            double d = e.distanceToSqr(mob);
            if (d < bd && mob.getSensing().hasLineOfSight(e)) { bd = d; best = e; }
        }
        if (best == null) return false;
        mob.setTarget(best);
        return true;
    }

    static void tick(Mob mob) {
        CompoundTag t = mob.getPersistentData().getCompound(KEY);
        long[] route = t.getLongArray("route");
        if (io.github.iixtapout.rebuildrome.military.tactics.FormationService.of(mob) != null) return; // serves in a formation
        if (io.github.iixtapout.rebuildrome.military.patrol.Patrols.on(mob)) return;                                              // walks with a patrol
        if (route.length == 0 || Integrations.units().inCombat(mob)) return;
        if (mob.getPersistentData().getLong(io.github.iixtapout.rebuildrome.settlement.safety.RepairService.WORK) > mob.level().getGameTime()) return;   // mends the village
        if (alarm(mob)) return;
        int idx = Math.floorMod(t.getInt("idx"), route.length);
        BlockPos target = BlockPos.of(route[idx]);
        double dist = Math.hypot(mob.getX() - (target.getX() + 0.5), mob.getZ() - (target.getZ() + 0.5));
        if (!t.getString("kind").equals("patrol")) {
            int since = t.getInt("since") + 1;
            if (dist > GUARD_LEASH && since >= 30) { Integrations.units().holdPosition(mob, target); since = 0; }
            t.putInt("since", since);
            return;
        }
        int wait = t.getInt("wait"), stuck = t.getInt("stuck") + 1;
        if (dist < REACHED) {
            wait++;
            stuck = 0;
        }
        if (wait >= WAIT_CHECKS || stuck >= STUCK_CHECKS) {
            idx = (idx + 1) % route.length;
            wait = 0;
            stuck = 0;
            Integrations.units().holdPosition(mob, BlockPos.of(route[idx]));
        } else if (stuck == 1 || stuck % 20 == 0) {
            Integrations.units().holdPosition(mob, target); // (re-)issue, e.g. after reload or a fight
        }
        t.putInt("idx", idx);
        t.putInt("wait", wait);
        t.putInt("stuck", stuck);
    }
}
