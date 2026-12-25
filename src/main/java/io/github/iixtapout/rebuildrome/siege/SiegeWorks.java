package io.github.iixtapout.rebuildrome.siege;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What an army without a player does before a shut gate: it builds a ram and leans ladders against the wall. */
public final class SiegeWorks {
    private SiegeWorks() {}

    /** Ticks an army stands before the gate until the ram is ready, and until it builds another one. */
    static final int BUILD = 200, AGAIN = 2400, LADDER = 260;

    /** Whose gate it is, or null if the place is gone. */
    static String faction(ServerLevel level, TownGate g) {
        if (g.place.startsWith("colony ")) {
            int id = Integer.parseInt(g.place.substring(7));
            return level.players().stream().filter(p -> Integrations.colonies().isMember(level, id, p)).map(p -> DiplomacyState.get(level).playerFaction(p.getUUID()))
                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
        }
        if (g.place.startsWith("test ")) return g.place.substring(5);
        try {
            return SettlementManager.get(level).get(java.util.UUID.fromString(g.place)).map(s -> s.factionId()).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static boolean hostile(ServerLevel level, TownGate g, String army) {
        String f = faction(level, g);
        return f != null && !f.equals(army) && Integrations.factions().getRelation(f, army) == FactionAccess.Relation.ENEMY;
    }

    /** Is there a shut gate of an enemy of this army in the same wall? */
    static boolean besieged(ServerLevel level, BlockPos at, String army) {
        return SiegeState.get(level).gates().stream().anyMatch(g -> g.holds() && Math.hypot(g.foot.getX() - at.getX(), g.foot.getZ() - at.getZ()) < 130 && hostile(level, g, army));
    }

    static void tick(ServerLevel level, long now) {
        SiegeState st = SiegeState.get(level);
        for (TownGate g : List.copyOf(st.gates())) {
            if (!g.holds() || !level.isPositionEntityTicking(g.foot)) { st.works.remove(g.foot); continue; }
            String f = faction(level, g);
            if (f == null) continue;
            List<LivingEntity> men = GateService.enemies(level, f, g.foot, SiegeRules.CLOSE).stream()
                    .filter(e -> e instanceof Mob m && !(m instanceof BatteringRam) && !Integrations.units().owned(m) && !m.isPassenger() && g.outside(m.getX(), m.getZ())).toList();
            if (men.size() < 5) { st.works.remove(g.foot); continue; }
            long since = now - st.works.computeIfAbsent(g.foot, k -> now);
            String army = men.getFirst().getTeam().getName();
            if (since >= BUILD && (since - BUILD) % AGAIN < 20 && SiegeRules.rams(men.size()) > 0) build(level, g, army);
            if (since >= LADDER && (since - LADDER) % 400 < 20) {
                long up = st.ladders.stream().filter(l -> l.army.equals(army) && l.foot.distSqr(g.foot) < 40 * 40).count();
                if (up < SiegeRules.ladders(men.size())) lean(level, g, army, (int) up);
            }
        }
    }

    private static void build(ServerLevel level, TownGate g, String army) {
        if (!level.getEntitiesOfClass(BatteringRam.class, new AABB(g.foot).inflate(60), r -> r.army().equals(army)).isEmpty()) return;
        for (int ahead = 20; ahead >= 10; ahead -= 2) {
            Vec3 p = g.before(ahead);
            BlockPos at = Duty.surface(level, (int) Math.floor(p.x), (int) Math.floor(p.z));
            if (Math.abs(at.getY() - g.foot.getY()) > 8 || !level.getFluidState(at.below()).isEmpty()) continue;
            BatteringRam r = BatteringRam.place(level, at.getBottomCenter(), g.out.getOpposite().toYRot(), null, army, BatteringRam.Mode.ATTACK);
            if (r == null) return;
            RebuildRome.LOGGER.info("[Siege] an army builds a ram before the gate at {}", g.foot.toShortString());
            say(level, g, "rebuildrome.siege.ram_built");
            return;
        }
    }

    /** The n-th ladder beside the gate, left and right in turn. */
    static boolean lean(ServerLevel level, TownGate g, String army, int n) {
        Direction right = g.out.getClockWise(), in = g.out.getOpposite();
        for (int k = 9; k <= 16; k++) for (int side : n % 2 == 0 ? new int[]{1, -1} : new int[]{-1, 1}) {
            var foot = foot(level, g.foot.relative(right, side * k).relative(g.out, 9), in);
            if (foot != null && Scaling.raise(level, foot, in, army, null).isPresent()) {
                RebuildRome.LOGGER.info("[Siege] an army leans a ladder against the wall at {}", foot.toShortString());
                if (n == 0) say(level, g, "rebuildrome.siege.ladders");
                return true;
            }
        }
        return false;
    }

    /** Going towards the wall: the last free column before it. */
    static BlockPos foot(ServerLevel level, BlockPos from, Direction in) {
        BlockPos last = null;
        for (int i = 0; i < 14; i++) {
            BlockPos q = from.relative(in, i), g = Duty.surface(level, q.getX(), q.getZ());
            if (last != null && g.getY() - last.getY() >= 3) return level.getBlockState(last.relative(in)).blocksMotion() && level.getBlockState(last.relative(in).above()).blocksMotion() ? last : null;
            last = g;
        }
        return null;
    }

    private static void say(ServerLevel level, TownGate g, String key) {
        level.players().forEach(p -> { if (p.distanceToSqr(g.foot.getCenter()) < 110 * 110) p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW)); });
    }

    /** True if this soldier serves at a ram or is on a ladder; other orders have to wait. */
    public static boolean busy(Mob m) {
        var g = io.github.iixtapout.rebuildrome.military.ai.GoalSwap.active(m);
        return g instanceof CrewGoal || g instanceof ScaleGoal;
    }

    static boolean formation(Mob m) { return FormationService.of(m) != null; }
}
