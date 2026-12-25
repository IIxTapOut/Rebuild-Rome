package io.github.iixtapout.rebuildrome.siege;

import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.city.plan.WallPlan;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.Garrison;
import io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService;
import io.github.iixtapout.rebuildrome.settlement.plan.MainStreets;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Places with a wall round them: hill forts, the capitals of the kings, the player's own city. */
public final class Strongholds {
    private Strongholds() {}

    /**
     * @param faction whose place it is; {@code settlement} null for the player's city
     * @param doors   where its main streets leave: {x, z, side, level or MIN_VALUE}, side as in {@link WallPlan.Gate}
     */
    public record Place(String id, String name, String faction, SettlementState settlement, CityState.City city, BlockPos center, int strength, List<int[]> doors) {
        boolean own() { return settlement == null; }

        /** Men who can hold the walls; the player's city is always held. */
        int defenders(ServerLevel level) {
            if (own()) return 1;
            int[] n = Garrison.count(level, center, settlement.id());
            return n[0] + n[1];
        }
    }

    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** Walled places with somebody in sight of them. */
    static List<Place> near(ServerLevel level, double range) {
        List<Place> out = new ArrayList<>();
        for (SettlementState s : SettlementManager.get(level).all())
            if (s.factionId() != null && watched(level, s.center(), range)) of(level, s).ifPresent(out::add);
        for (CityState.City c : CityState.get(level).cities()) {
            if (c.foreign() || c.colony < 0 || !c.walled || !watched(level, c.groma, range)) continue;
            Place p = of(level, c);
            if (p != null) out.add(p);
        }
        return out;
    }

    private static boolean watched(ServerLevel level, BlockPos at, double range) {
        return level.players().stream().anyMatch(p -> Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < range);
    }

    public static java.util.Optional<Place> of(ServerLevel level, SettlementState s) {
        List<int[]> doors = new ArrayList<>();
        CityState.City city = null;
        if (s.capital()) {
            city = CityState.get(level).of(s.id());
            if (city == null || !city.walled) return java.util.Optional.empty();
            doors.addAll(doors(city));
        } else {
            var layout = CultureRegistry.INSTANCE.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(io.github.iixtapout.rebuildrome.RebuildRome.MOD_ID, s.culture()))
                    .map(CultureDefinition::layout).orElse(null);
            if (layout != CultureDefinition.Layout.HILL_FORT || s.roads() == null) return java.util.Optional.empty();     // nobody else has a wall
            for (var e : MainStreets.gates(SettlementGrowthService.planOf(s)))
                doors.add(new int[]{s.planOrigin().getX() + e.x(), s.planOrigin().getZ() + e.z(), e.dx() == 0 ? e.dz() < 0 ? 0 : 2 : e.dx() > 0 ? 1 : 3, Integer.MIN_VALUE});
        }
        return java.util.Optional.of(new Place(s.id().toString(), s.name(), s.factionId(), s, city, s.center(), SiegeRules.gate(s.tier(), s.capital()), doors));
    }

    private static Place of(ServerLevel level, CityState.City c) {
        var colony = Integrations.colonies().colonies(level).stream().filter(x -> x.id() == c.colony).findFirst();
        if (colony.isEmpty()) return null;
        String faction = level.players().stream().filter(p -> Integrations.colonies().isMember(level, c.colony, p)).map(p -> DiplomacyState.get(level).playerFaction(p.getUUID()))
                .filter(java.util.Objects::nonNull).findFirst().orElse(null);
        return faction == null ? null : new Place("colony " + c.colony, colony.get().name(), faction, null, c, colony.get().center(), SiegeRules.gate(5, true), doors(c));
    }

    private static List<int[]> doors(CityState.City c) {
        List<int[]> out = new ArrayList<>();
        for (WallPlan.Gate g : c.plan.wall.gates()) out.add(new int[]{c.x0 + g.x(), c.z0 + g.z(), g.side(), g.level()});
        return out;
    }

    /** The gate at a door of the place: looks for the opening in the gatehouse; null if there is nothing that could be shut. */
    public static TownGate find(ServerLevel level, Place place, int[] door) {
        Direction out = SIDES[door[2]], right = out.getClockWise();
        BlockPos at = new BlockPos(door[0], floor(level, door[0], door[1], door[3]), door[1]);
        if (at.getY() == Integer.MIN_VALUE) return null;
        List<BlockPos> best = null;
        BlockPos foot = null;
        for (int r : door[3] == Integer.MIN_VALUE ? new int[]{1, 0, -1} : new int[]{0, 1, -1, 2, -2, 3, -3}) {
            List<BlockPos> cells = opening(level, at.relative(out, r), right);
            if (cells != null && (best == null || cells.size() < best.size() - 2)) { best = cells; foot = at.relative(out, r); }
        }
        return best == null ? null : new TownGate(place.id, foot, out, best, place.strength);
    }

    /** The street under the gatehouse: from the roof down to the first room high enough to walk in, or near the known level. */
    private static int floor(ServerLevel level, int x, int z, int known) {
        int top = known == Integer.MIN_VALUE ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : known + 4, free = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean roofed = known != Integer.MIN_VALUE;
        for (int y = top; y > top - 24 && y > level.getMinBuildHeight(); y--) {
            boolean solid = level.getBlockState(p.set(x, y, z)).blocksMotion();
            if (solid && roofed && free >= 3) return y + 1;
            if (solid) { roofed = true; free = 0; } else free++;
        }
        return Integer.MIN_VALUE;
    }

    /** The hole in the wall in the plane across the street, if it is closed all round and no larger than a gate. */
    static List<BlockPos> opening(ServerLevel level, BlockPos foot, Direction right) {
        if (level.getBlockState(foot).blocksMotion()) return null;
        Set<BlockPos> seen = new HashSet<>(Set.of(foot));
        ArrayDeque<BlockPos> q = new ArrayDeque<>(seen);
        while (!q.isEmpty()) {
            BlockPos p = q.poll();
            for (BlockPos n : new BlockPos[]{p.relative(right), p.relative(right, -1), p.above(), p.below()}) {
                if (seen.contains(n)) continue;
                BlockState s = level.getBlockState(n);
                if (s.blocksMotion() && !(s.getBlock() instanceof TownGateBlock)) continue;
                int k = (n.getX() - foot.getX()) * right.getStepX() + (n.getZ() - foot.getZ()) * right.getStepZ(), y = n.getY() - foot.getY();
                if (Math.abs(k) > 4 || y > 8 || y < -2) return null;             // leads out into the open
                seen.add(n);
                q.add(n);
            }
        }
        List<BlockPos> out = new ArrayList<>(seen);
        out.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        return out.size() < 6 ? null : out;
    }
}
