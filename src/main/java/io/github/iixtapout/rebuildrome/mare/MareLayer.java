package io.github.iixtapout.rebuildrome.mare;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/** What the world generator reads from the drawn map instead of its own noise. */
enum MareLayer implements DensityFunction.SimpleFunction {
    /** Height of the ground: 0 = y 128, one more = 128 blocks. */
    OFFSET(-1, 1.6), FACTOR(0, 24), CONTINENT(-1, 1), EROSION(-1, 1), WEIRD(-1, 1), HEAT(-1, 1), HUMIDITY(-1, 1), ROUGH(0, 1);

    private final double min, max;

    MareLayer(double min, double max) { this.min = min; this.max = max; }

    @Override
    public double compute(FunctionContext c) {
        MareMap m = MareWorld.map();
        double x = c.blockX() + 0.5, z = c.blockZ() + 0.5;
        return switch (this) {
            case OFFSET -> (m.surface(x, z) - 0.8 - 128) / 128;                 // the finished ground lies a little above the formula's own zero (measured)
            case FACTOR -> m.firm(x, z);
            case CONTINENT -> m.continent(x, z);
            case EROSION -> m.erosion(x, z);
            case WEIRD -> m.weird(x, z);
            case HEAT -> m.temperature(x, z);
            case HUMIDITY -> m.humidity(x, z);
            case ROUGH -> Math.max(0.12, Math.min(1, m.rough(x, z)));
        };
    }

    /** Asked for once per column, as the generator does with its own flat functions. */
    DensityFunction flat() { return DensityFunctions.flatCache(DensityFunctions.cache2d(this)); }

    /** What stands in for a named part of the generator, that of Tectonic or, without it, that of the game; null = it stays. */
    static DensityFunction instead(ResourceLocation id, DensityFunction own) {
        return switch (id.toString()) {
            case "tectonic:terrain_spline/offset/final", "minecraft:overworld/offset" -> OFFSET.flat();
            case "tectonic:terrain_spline/factor/continents", "tectonic:terrain_spline/factor/islands", "minecraft:overworld/factor" -> FACTOR.flat();
            case "tectonic:terrain_spline/jaggedness/continents", "tectonic:terrain_spline/jaggedness/islands", "tectonic:terrain_spline/offset/depth_additive", "minecraft:overworld/jaggedness",
                 "tectonic:island_selector" -> DensityFunctions.zero();
            case "tectonic:continent_selector" -> DensityFunctions.constant(1);
            case "tectonic:terrain_spline/roughness" -> DensityFunctions.mul(ROUGH.flat(), own);
            case "tectonic:noise/full_continents", "tectonic:noise/raw_continents", "minecraft:overworld/continents" -> CONTINENT.flat();
            case "tectonic:biome_parameter/erosion", "minecraft:overworld/erosion" -> EROSION.flat();
            case "tectonic:biome_parameter/ridges", "minecraft:overworld/ridges" -> WEIRD.flat();
            case "minecraft:overworld/temperature" -> HEAT.flat();
            case "minecraft:overworld/vegetation" -> HUMIDITY.flat();
            default -> null;
        };
    }

    @Override public double minValue() { return min; }
    @Override public double maxValue() { return max; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { throw new UnsupportedOperationException("the drawn map is not written to data files"); }
}
