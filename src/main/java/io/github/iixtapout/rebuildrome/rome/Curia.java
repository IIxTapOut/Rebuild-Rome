package io.github.iixtapout.rebuildrome.rome;

import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.capital.RulerService;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** The house of the senate: the second consul on his chair and some of the fathers on their benches. */
public final class Curia {
    private Curia() {}

    private static final int FATHERS = 12;

    /** The senate is meeting: its fathers are there in person (rome/life/SenateShow), only the consuls keep their chairs. */
    public static boolean meeting;

    /** Makes room on the benches for a meeting. */
    public static void rise(ServerLevel level, AABB hall) {
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, hall, e -> e.getPersistentData().contains(RulerService.COURT))) {
            if (e.getPersistentData().getBoolean(CONSUL)) continue;
            e.discard();
        }
    }

    /** On the second consul and his chair. */
    private static final String CONSUL = "rebuildrome_consul";

    /** Where a point of a building of the city lies in the world: {x, y, z, quarter turns}, or null. */
    static double[] place(ServerLevel level, Capital c, String building, double x, double y, double z) {
        CityState.City city = c.settlement == null ? null : CityState.get(level).of(c.settlement);
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().join().get(building);
        for (int i = 0; city != null && b != null && i < city.plan.lots.size(); i++) {
            var lot = city.plan.lots.get(i);
            if (!lot.wish().id().equals(building)) continue;
            BlockPos a = CityService.anchor(city, i, b);
            for (int k = 0; k < (lot.turns() & 3); k++) { double n = -z; z = x; x = n; }
            return new double[]{a.getX() + x + 0.5, a.getY() + y, a.getZ() + z + 0.5, lot.turns() & 3};
        }
        return null;
    }

    /** Lets them take their seats, unless they sit there. */
    public static void assemble(ServerLevel level, Capital c) {
        String id = c.definition().palace();
        int[] t = c.definition().throne();
        double[] second = place(level, c, id, -t[0], t[1], t[2]);
        if (second == null || !level.isLoaded(BlockPos.containing(second[0], second[1], second[2]))) return;
        AABB hall = AABB.ofSize(new net.minecraft.world.phys.Vec3(second[0], second[1], second[2]), 64, 20, 64);
        if (!level.getEntitiesOfClass(WanderingTrader.class, hall, e -> e.isAlive() && e.getPersistentData().contains(RulerService.COURT) && (meeting || !e.getPersistentData().getBoolean(CONSUL))).isEmpty()) return;
        List<String> names = c.definition().rulers();
        String other = names.get((names.indexOf(c.ruler) + 1) % names.size());
        AABB chair = AABB.ofSize(new net.minecraft.world.phys.Vec3(second[0], second[1] + 1, second[2]), 2.5, 4, 2.5);
        var there = level.getEntitiesOfClass(WanderingTrader.class, chair, e -> e.isAlive() && e.getPersistentData().contains(RulerService.COURT));
        WanderingTrader consul = !there.isEmpty() ? there.getFirst() : RulerService.seat(level, second[0], second[1], second[2], RulerService.yaw(2 + (int) second[3]), "senator#1",
                Component.translatable("rebuildrome.ruler.name", Component.translatable(c.definition().title()), other), RulerService.COURT, c.settlement);
        if (consul != null) {
            consul.getPersistentData().putBoolean(CONSUL, true);
            if (consul.getVehicle() != null) consul.getVehicle().getPersistentData().putBoolean(CONSUL, true);
        }
        if (meeting) return;
        CityCatalog.Building b = CityCatalog.INSTANCE.buildings().join().get(id);
        var bp = BlueprintLocator.load(CityCatalog.INSTANCE.path(id) + ".blueprint");
        if (bp.isEmpty() || b == null) return;
        var spots = bp.get().spots();
        int[] o = bp.get().anchor();
        for (int k = 0; k < FATHERS && !spots.isEmpty(); k++) {
            int[] s = spots.get((k * 7 + 3) % spots.size());                          // {kind, x, y, z, yaw}: spread over the benches
            double[] at = place(level, c, id, s[1] - o[0], s[2] - o[1], s[3] - o[2]);
            if (at == null) return;
            RulerService.seat(level, at[0], at[1], at[2], s[4] + 90 * (float) at[3], "senator#" + (2 + k % 6), Component.translatable("rebuildrome.senate.father_of"), RulerService.COURT, c.settlement);
        }
    }
}
