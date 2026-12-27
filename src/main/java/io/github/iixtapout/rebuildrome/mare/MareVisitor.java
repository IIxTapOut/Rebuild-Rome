package io.github.iixtapout.rebuildrome.mare;

import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Set;
import java.util.TreeSet;

/** Walks through the world generator's formulas and puts the drawn map in place of the noise that shapes the land. Used by {@code HolderHolderMixin}. */
public final class MareVisitor implements DensityFunction.Visitor {
    /** For the log: what has been replaced. */
    final Set<String> replaced = new TreeSet<>();

    @Override public DensityFunction apply(DensityFunction f) { return f; }

    /** The replacement for a named function, or null. */
    public DensityFunction instead(Holder<DensityFunction> named) {
        var id = named.unwrapKey();
        if (id.isEmpty()) return null;
        DensityFunction f = MareLayer.instead(id.get().location(), named.value());
        if (f != null) replaced.add(id.get().location().toString());
        return f;
    }
}
