package io.github.iixtapout.rebuildrome.core;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The world generator's rough surface density for asking about whole columns. Most of that formula (continents, erosion, ridges and the
 * splines over them) depends on x and z only, and the generator marks those parts; outside of its own chunk work it computes them anew
 * for every block of a column. Here they are kept for the last column asked, which makes a look at the ground many times cheaper.
 */
public final class ColumnNoise {
    private ColumnNoise() {}

    private static final Map<RandomState, DensityFunction> PREPARED = Collections.synchronizedMap(new WeakHashMap<>());

    /** Same values as {@code rs.router().initialDensityWithoutJaggedness()}; may be used by several threads. */
    public static DensityFunction surface(RandomState rs) {
        return PREPARED.computeIfAbsent(rs, r -> prepare(r.router().initialDensityWithoutJaggedness()));
    }

    private static DensityFunction prepare(DensityFunction f) {
        Map<DensityFunction, DensityFunction> seen = new HashMap<>();
        return f.mapAll(n -> seen.computeIfAbsent(n, k -> flat(k) ? new Flat(k) : k));
    }

    /** Marked by the generator as depending on x and z only? The marker is not visible to mods, hence the detour. */
    private static boolean flat(DensityFunction f) {
        if (!f.getClass().getName().endsWith("DensityFunctions$Marker")) return false;
        try {
            String type = ((Enum<?>) f.getClass().getMethod("type").invoke(f)).name();
            return type.equals("FlatCache") || type.equals("Cache2D");
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;                                                       // slower, but right
        }
    }

    private static final class Flat implements DensityFunction.SimpleFunction {
        private final DensityFunction of;
        /** {x, z, value} of the last column, for every thread its own. */
        private final ThreadLocal<double[]> last = ThreadLocal.withInitial(() -> new double[]{Double.NaN, Double.NaN, 0});

        Flat(DensityFunction of) { this.of = of; }

        @Override public double compute(FunctionContext c) {
            double[] l = last.get();
            if (l[0] != c.blockX() || l[1] != c.blockZ()) {
                l[2] = of.compute(c);
                l[0] = c.blockX();
                l[1] = c.blockZ();
            }
            return l[2];
        }

        @Override public double minValue() { return of.minValue(); }
        @Override public double maxValue() { return of.maxValue(); }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return of.codec(); }
    }
}
