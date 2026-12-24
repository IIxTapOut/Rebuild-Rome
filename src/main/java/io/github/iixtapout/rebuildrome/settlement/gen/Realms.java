package io.github.iixtapout.rebuildrome.settlement.gen;

import io.github.iixtapout.rebuildrome.capital.CapitalDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Which people a new village belongs to. The land decides first (no Egyptians in the taiga), the capital second: around the seat of a
 * king the villages are his, as far as his people can live there. That makes realms out of what would be a patchwork of biomes.
 */
public final class Realms {
    private Realms() {}

    /** So far from its capital a people settles by preference; the pull fades towards the border. */
    public static final int REACH = 2600;
    /** The land a people likes best among all, land of its kind, and land it can live on. */
    static final double HOME = 1, KIN = 0.6, BEARABLE = 0.4, PULL = 1.7;

    /** Every cell so near to a capital gets a village, and looks for a place its people can live at. */
    public static final int CORE = 1700;
    /** Ground rougher than this is not taken for the sake of the people (see {@link SiteScout#score}). */
    static final double TOO_STEEP = 5;

    /** The seat of a people's ruler. */
    public record Seat(String culture, int x, int z) {}

    /** How much a people wants a place: {@code land} is one of the grades above (0 = cannot live there), {@code distance} that to its capital. */
    public static double worth(double land, double distance) {
        return land <= 0 ? 0 : land + PULL * Math.max(0, 1 - distance / REACH);
    }

    /** The people that founds a village here, or null if nobody can live there. Ties are broken by {@code roll} (0–1). */
    public static String choose(Registry<Biome> registry, Holder<Biome> biome, double roll, int x, int z, Collection<Seat> seats) {
        String home = SettlementSpawner.chooseCulture(registry, biome, roll);
        Map<String, Double> worth = new TreeMap<>();
        for (Map.Entry<ResourceLocation, CultureDefinition> e : CultureRegistry.INSTANCE.all().entrySet()) {
            if (e.getValue().playable()) continue;
            String c = e.getKey().getPath();
            double land = c.equals(home) ? HOME : is(biome, e.getValue().preferredBiomeTags()) ? KIN : bearable(biome, c) ? BEARABLE : 0;
            double d = Double.MAX_VALUE;
            for (Seat s : seats) if (s.culture.equals(c)) d = Math.min(d, Math.hypot(s.x - x, s.z - z));
            // far from its capital nobody takes land that suits somebody else better
            double w = worth(land, d);
            if (w > 0 && (land == HOME || d < REACH)) worth.put(c, w);
        }
        String best = null;
        double most = 0;
        for (var e : worth.entrySet()) if (e.getValue() > most + 1e-9) { most = e.getValue(); best = e.getKey(); }
        return best;
    }

    /** The capital whose villages belong here, or null. */
    public static Seat ruler(int x, int z, Collection<Seat> seats) {
        Seat best = null;
        double least = CORE;
        for (Seat s : seats) {
            double d = Math.hypot(s.x - x, s.z - z);
            if (d < least) { least = d; best = s; }
        }
        return best;
    }

    /** Near a capital those places of a cell come first where the king's people can live, if the ground is not too steep; else the order stays. */
    public static List<int[]> prefer(List<int[]> places, java.util.function.Function<int[], Holder<Biome>> biome, java.util.function.ToDoubleFunction<int[]> steep, Collection<Seat> seats) {
        List<int[]> first = new java.util.ArrayList<>(), then = new java.util.ArrayList<>();
        for (int[] p : places) {
            Seat s = ruler(p[0], p[1], seats);
            (s != null && lives(biome.apply(p), s.culture) > 0 && steep.applyAsDouble(p) < TOO_STEEP ? first : then).add(p);
        }
        first.addAll(then);
        return first;
    }

    /** How well a people could live here: 1 = in land of its own kind, 0.6 = near its capital, 0 = not at all. */
    public static double lives(Holder<Biome> biome, String culture) {
        CultureDefinition d = CultureRegistry.INSTANCE.all().get(ResourceLocation.fromNamespaceAndPath(io.github.iixtapout.rebuildrome.RebuildRome.MOD_ID, culture));
        CapitalDefinition c = CapitalDefinition.Registry.INSTANCE.of(culture);
        return d != null && is(biome, d.preferredBiomeTags()) || c != null && is(biome, c.biomes().subList(0, 1)) ? 1 : bearable(biome, culture) ? KIN : 0;
    }

    /** Land near enough to its own that a people settles there as long as its king is not far: tag {@code <culture>_realm}. */
    private static boolean bearable(Holder<Biome> biome, String culture) {
        return biome.is(TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(io.github.iixtapout.rebuildrome.RebuildRome.MOD_ID, culture + "_realm")));
    }

    private static boolean is(Holder<Biome> biome, List<String> tags) {
        for (String t : tags) if (biome.is(TagKey.create(Registries.BIOME, ResourceLocation.parse(t.startsWith("#") ? t.substring(1) : t)))) return true;
        return false;
    }
}
