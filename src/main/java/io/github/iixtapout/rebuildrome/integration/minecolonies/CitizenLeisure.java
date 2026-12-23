package io.github.iixtapout.rebuildrome.integration.minecolonies;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.ai.statemachine.states.CitizenAIState;
import com.minecolonies.api.entity.ai.statemachine.states.IState;
import com.minecolonies.api.entity.ai.statemachine.tickratestatemachine.TickingTransition;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.colony.jobs.AbstractJobGuard;
import com.minecolonies.core.entity.other.SittingEntity;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.Leisure;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Free time of the colonists. MineColonies lets them wander about at random when they have nothing to do; here two states of
 * our own join their state machine: off to a bench, a fountain or a chat, and staying there. Work, food, sleep, illness and
 * danger still decide first (MineColonies asks for them twice a second and takes the citizen out of any state).
 */
final class CitizenLeisure {
    /** Length of the break at noon and of the stroll in the evening (every third day instead), and when they begin. */
    private static final int BREAK = 480, STROLL = 760, FIRST = 2600, LAST = 9600, EVENING = 11300;

    private enum Free implements IState { GO, STAY }

    private static final class Mind {
        Leisure town;
        Leisure.Seat seat;
        long seen, rest, since, until, day = -1;
        boolean holds;
    }

    private static final Map<EntityCitizen, Mind> MINDS = new WeakHashMap<>();

    private CitizenLeisure() {}

    static void tick(ServerLevel level, IColony colony, Leisure town) {
        long now = level.getGameTime(), time = Math.floorMod(level.getDayTime(), 24000L), day = level.getDayTime() / 24000;
        boolean dry = !level.isRaining();
        for (ICitizenData data : colony.getCitizenManager().getCitizens()) {
            if (!(data.getEntity().orElse(null) instanceof EntityCitizen c)) continue;
            if (!c.isAlive() || c.getCitizenAI() == null) continue;
            Mind m = MINDS.computeIfAbsent(c, CitizenLeisure::teach);
            m.town = town;
            m.seen = now;
            if (m.seat != null && !(c.getCitizenAI().getState() instanceof Free)) stop(c, m);          // something else came first
            if (!dry || m.day == day || data.getJob() == null || data.getJob() instanceof AbstractJobGuard<?> || data.getLeisureTime() > 0) continue;
            boolean stroll = (data.getId() + day) % 3 == 0;
            long at = stroll ? EVENING - data.getId() * 37L % 500 : FIRST + data.getId() * 1723L % (LAST - FIRST);   // never all at once
            if (time < at || time > at + 600 || !data.getJob().canAIBeInterrupted()) continue;
            m.day = day;
            freeTime(data, stroll ? STROLL : BREAK);
        }
    }

    private static Mind teach(EntityCitizen c) {
        Mind m = new Mind();
        var ai = c.getCitizenAI();
        ai.addTransition(new TickingTransition<IState>(CitizenAIState.IDLE, () -> wants(c, m), () -> Free.GO, 30));
        ai.addTransition(new TickingTransition<IState>(Free.GO, () -> true, () -> go(c, m), 20));
        ai.addTransition(new TickingTransition<IState>(Free.STAY, () -> true, () -> stay(c, m), 20));
        return m;
    }

    private static boolean wants(EntityCitizen c, Mind m) {
        long now = c.level().getGameTime(), time = Math.floorMod(c.level().getDayTime(), 24000L);
        if (m.town == null || now - m.seen > 100 || now < m.rest || time > 12300 || c.level().isRaining() || c.getVehicle() != null) return false;
        m.seat = m.town.find(c.blockPosition());
        m.rest = now + 200;
        if (m.seat == null) return false;
        m.town.keep(m.seat, 200);
        m.since = now;
        if (m.seat.kind() == Leisure.Kind.WATER && c.getMainHandItem().isEmpty()) {
            c.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(RRRegistries.AMPHORA.get()));
            m.holds = true;
        }
        return true;
    }

    private static IState go(EntityCitizen c, Mind m) {
        long now = c.level().getGameTime();
        if (m.seat == null || now - m.since > 1500) return home(c, m);
        m.town.keep(m.seat, 60);
        if (!EntityNavigationUtils.walkToPos(c, m.seat.walk(), 2, true)) return Free.GO;
        var rnd = c.getRandom();
        m.until = now + switch (m.seat.kind()) {
            case SIT -> 260 + rnd.nextInt(400);
            case TALK -> 240 + rnd.nextInt(300);
            case WATER, BUY -> 100 + rnd.nextInt(80);
            case VIEW, PRAY -> 120 + rnd.nextInt(140);
        };
        if (m.seat.kind() == Leisure.Kind.SIT && !SittingEntity.sitDown(m.seat.block(), c, (int) (m.until - now) + 20)) return home(c, m);
        return Free.STAY;
    }

    private static IState stay(EntityCitizen c, Mind m) {
        long now = c.level().getGameTime();
        if (m.seat == null || now >= m.until) return home(c, m);
        m.town.keep(m.seat, 60);
        if (m.seat.kind() == Leisure.Kind.SIT) return c.getVehicle() == null ? home(c, m) : Free.STAY;
        double off = Math.hypot(m.seat.x() - c.getX(), m.seat.z() - c.getZ());
        if (off > 0.35 && off < 4) { c.getMoveControl().setWantedPosition(m.seat.x(), m.seat.y(), m.seat.z(), 0.6); return Free.STAY; }
        double a = Math.toRadians(m.seat.yaw());
        c.getLookControl().setLookAt(c.getX() - Mth.sin((float) a) * 3, c.getEyeY() - (m.seat.kind() == Leisure.Kind.WATER ? 1.5 : 0.1), c.getZ() + Mth.cos((float) a) * 3);
        c.setYRot(m.seat.yaw());
        c.yBodyRot = m.seat.yaw();
        if (m.seat.kind() == Leisure.Kind.TALK) {
            int n = m.town.company(m.seat);
            if (n < 2 && m.until - now < 100 && now - m.since < 900) m.until += 20;                    // waits a little for somebody to talk to
            if (n > 1 && (now / 60 + c.getId()) % n == 0) c.swing(InteractionHand.MAIN_HAND);           // speaks with his hands
        } else if (m.seat.kind() == Leisure.Kind.WATER && m.until - now < 60 && m.until - now > 20) c.swing(InteractionHand.MAIN_HAND);
        return Free.STAY;
    }

    private static IState home(EntityCitizen c, Mind m) {
        stop(c, m);
        m.rest = c.level().getGameTime() + 60 + c.getRandom().nextInt(300);
        return CitizenAIState.IDLE;
    }

    private static void stop(EntityCitizen c, Mind m) {
        if (m.seat != null && m.town != null) m.town.leave(m.seat);
        m.seat = null;
        if (m.holds && c.getMainHandItem().is(RRRegistries.AMPHORA.get())) c.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        m.holds = false;
        if (c.getVehicle() instanceof SittingEntity) c.stopRiding();
    }

    // ------------------------------------------------------------------ the break

    private static Field time;
    private static boolean broken;

    /** MineColonies knows free time of its own, but offers no way to give any. */
    private static void freeTime(ICitizenData data, int ticks) {
        if (broken) return;
        try {
            if (time == null) {
                time = com.minecolonies.core.colony.CitizenData.class.getDeclaredField("leisureTime");
                time.setAccessible(true);
            }
            time.setInt(data, ticks);
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            RebuildRome.LOGGER.warn("[Life] no breaks for the citizens, MineColonies has changed: {}", e.toString());
        }
    }

    /** For tests: how many are on their way to a place or at one. */
    static long busy() { return MINDS.entrySet().stream().filter(e -> e.getKey().isAlive() && e.getKey().getCitizenAI().getState() instanceof Free).count(); }
}
