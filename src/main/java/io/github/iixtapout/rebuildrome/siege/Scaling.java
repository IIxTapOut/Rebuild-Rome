package io.github.iixtapout.rebuildrome.siege;

import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Duty;
import io.github.iixtapout.rebuildrome.military.ai.GoalSwap;
import io.github.iixtapout.rebuildrome.military.campaign.MarchGoal;
import io.github.iixtapout.rebuildrome.military.tactics.FormationService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Scaling ladders: set up against a wall, and the men who go up them, over the top and down on the other side. */
public final class Scaling {
    private Scaling() {}

    /** How long a ladder stands, highest wall it reaches, and the pause between two men. */
    public static final int LIFE = 6000, HIGHEST = 14, PAUSE = 18;
    private static final double CALL = 22;

    /**
     * @param foot first rung, {@code in} = towards the wall, {@code top} = y of the last rung
     * @param down where a man comes down inside
     * @param army realm whose men use it, {@code owner} its player or null
     */
    public static final class Ladder {
        public final BlockPos foot, down;
        public final Direction in;
        public final int top;
        final String army;
        final UUID owner;
        final long until;
        long next;
        public int over;

        Ladder(BlockPos foot, Direction in, int top, BlockPos down, String army, UUID owner, long until) {
            this.foot = foot; this.in = in; this.top = top; this.down = down; this.army = army; this.owner = owner; this.until = until;
        }
    }

    /**
     * Leans a ladder against the wall that stands {@code in} of the column at {@code at}.
     *
     * @return the ladder, or empty if there is no wall, it is too high or there is no ground behind it
     */
    public static Optional<Ladder> raise(ServerLevel level, BlockPos at, Direction in, String army, UUID owner) {
        BlockPos.MutableBlockPos p = at.mutable();
        for (int i = 0; i < 16 && !level.getBlockState(p.below()).blocksMotion(); i++) p.move(Direction.DOWN);
        if (!level.getBlockState(p.below()).blocksMotion() || !free(level, p)) return Optional.empty();
        BlockPos foot = p.immutable();
        int top = foot.getY() - 1;
        // up as long as there is wall before us; a gap of one block (battlements) does not matter
        for (int y = foot.getY(); y <= foot.getY() + HIGHEST; y++) {
            BlockPos here = new BlockPos(foot.getX(), y, foot.getZ());
            if (!free(level, here)) break;                                              // a cornice: from here he swings himself over
            boolean wall = level.getBlockState(here.relative(in)).blocksMotion(), higher = level.getBlockState(here.relative(in).above()).blocksMotion();
            if (!wall && !higher && y > foot.getY() + 1) { top = y; break; }
            top = y;
        }
        int height = top - foot.getY() + 1;
        if (height < 3 || height > HIGHEST || !level.getBlockState(foot.relative(in).above()).blocksMotion() && !level.getBlockState(foot.relative(in)).blocksMotion()) return Optional.empty();
        BlockPos down = null;
        for (int r = 2; r <= 12 && down == null; r++) {
            BlockPos q = foot.relative(in, r);
            BlockPos g = Duty.surface(level, q.getX(), q.getZ());
            if (Math.abs(g.getY() - foot.getY()) <= 3 && level.getFluidState(g.below()).isEmpty()) down = g;
        }
        if (down == null) return Optional.empty();
        BlockState rung = RRRegistries.SCALING_LADDER.get().defaultBlockState().setValue(LadderBlock.FACING, in.getOpposite());
        for (int y = foot.getY(); y <= top; y++) {
            BlockPos q = new BlockPos(foot.getX(), y, foot.getZ());
            level.setBlock(q, rung, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.scheduleTick(q, RRRegistries.SCALING_LADDER.get(), LIFE);
        }
        level.playSound(null, foot, SoundEvents.LADDER_PLACE, SoundSource.BLOCKS, 2f, 0.7f);
        Ladder l = new Ladder(foot, in, top, down, army == null ? "" : army, owner, level.getGameTime() + LIFE);
        SiegeState.get(level).ladders.add(l);
        return Optional.of(l);
    }

    private static boolean free(ServerLevel level, BlockPos p) { return level.getBlockState(p).canBeReplaced() && level.getFluidState(p).isEmpty(); }

    static void tick(ServerLevel level, long now) {
        var ladders = SiegeState.get(level).ladders;
        ladders.removeIf(l -> now > l.until || level.isLoaded(l.foot) && !(level.getBlockState(l.foot).getBlock() instanceof ScalingLadderBlock));
        for (Ladder l : List.copyOf(ladders)) if (now >= l.next && level.isPositionEntityTicking(l.foot)) send(level, l, now);
    }

    /** The next man to the foot of the ladder. */
    static boolean send(ServerLevel level, Ladder l, long now) {
        if (l.army.isEmpty() || !SiegeWorks.besieged(level, l.foot, l.army)) return false;
        List<Mob> men = new ArrayList<>(level.getEntitiesOfClass(Mob.class, new AABB(l.foot).inflate(CALL, 8, CALL), m -> fit(level, l, m)));
        if (men.isEmpty()) return false;
        men.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(l.foot.getCenter())));
        Mob m = men.getFirst();
        if (GoalSwap.active(m) instanceof MarchGoal g) { g.stop(); GoalSwap.giveBack(m, MarchGoal.class); }
        if (!GoalSwap.take(m, new ScaleGoal(m, l))) return false;
        l.next = now + PAUSE;
        return true;
    }

    private static boolean fit(ServerLevel level, Ladder l, Mob m) {
        if (!m.isAlive() || m.isPassenger() || m.isVehicle() || m instanceof BatteringRam || FormationService.of(m) != null) return false;
        String type = io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.type(m);
        if (type == null || type.equals("elephant")) return false;
        boolean own = l.owner != null ? Integrations.units().isOwnedBy(m, l.owner) : m.getTeam() != null && m.getTeam().getName().equals(l.army) && !Integrations.units().owned(m);
        if (!own || !outside(l, m)) return false;
        var busy = GoalSwap.active(m);
        if (busy != null && !(busy instanceof MarchGoal)) return false;
        return m.getTarget() == null || !m.getTarget().isAlive() || m.getTarget().distanceToSqr(m) > 6 * 6 || !m.hasLineOfSight(m.getTarget());
    }

    private static boolean outside(Ladder l, Mob m) {
        return (m.getX() - l.foot.getX() - 0.5) * l.in.getStepX() + (m.getZ() - l.foot.getZ() - 0.5) * l.in.getStepZ() < 0.8;
    }
}
