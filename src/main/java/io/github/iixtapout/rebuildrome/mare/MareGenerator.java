package io.github.iixtapout.rebuildrome.mare;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iixtapout.rebuildrome.RebuildRome;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

import java.util.function.Predicate;
import java.util.stream.Stream;

/** The ordinary world generator with the drawn land under it: caves, ores, plants and everything other mods add stay as they are. */
public final class MareGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<MareGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.getBiomeSource()),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(g -> ((Drawn) g.generatorSettings()).of)).apply(i, i.stable(MareGenerator::new)));

    public MareGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings) { super(biomes, new Drawn(settings)); }

    @Override protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    @Override
    public void buildSurface(net.minecraft.server.level.WorldGenRegion level, net.minecraft.world.level.StructureManager structures, net.minecraft.world.level.levelgen.RandomState random, net.minecraft.world.level.chunk.ChunkAccess chunk) {
        MareGround.level(chunk);
        super.buildSurface(level, structures, random, chunk);
        MareShore.surface(chunk);
        Volcanoes.surface(chunk);
    }

    /** No ravine through a town. */
    @Override
    public void applyCarvers(net.minecraft.server.level.WorldGenRegion level, long seed, net.minecraft.world.level.levelgen.RandomState random, net.minecraft.world.level.biome.BiomeManager biomes,
                             net.minecraft.world.level.StructureManager structures, net.minecraft.world.level.chunk.ChunkAccess chunk, net.minecraft.world.level.levelgen.GenerationStep.Carving step) {
        if (!MareGround.town(chunk)) super.applyCarvers(level, seed, random, biomes, structures, chunk, step);
        MareShore.dry(chunk);
        MareShore.crumbs(chunk);
    }

    /** Pools of lava in the meadows, and springs that would run down a wall of rock as a curtain. In the high mountains springs of water stay, there they are waterfalls. */
    @SuppressWarnings("deprecation")
    public static boolean unwanted(net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?> f, net.minecraft.core.BlockPos at) {
        if (at.getY() < MareMap.SEA - 6) return false;
        if (f.config() instanceof net.minecraft.world.level.levelgen.feature.LakeFeature.Configuration c) return c.fluid().getState(net.minecraft.util.RandomSource.create(0), at).is(net.minecraft.world.level.block.Blocks.LAVA);
        if (!(f.config() instanceof net.minecraft.world.level.levelgen.feature.configurations.SpringConfiguration c)) return false;
        return c.state.is(net.minecraft.world.level.material.Fluids.LAVA) || MareWorld.map().steep(at.getX(), at.getZ(), 24) || MareWorld.map().high(at.getX(), at.getZ()) < 70;
    }

    /** The settings of the ordinary world under their own name, with the formulas exchanged. */
    private static final class Drawn implements Holder<NoiseGeneratorSettings> {
        private final Holder<NoiseGeneratorSettings> of;
        private NoiseGeneratorSettings from, drawn;

        Drawn(Holder<NoiseGeneratorSettings> of) { this.of = of; }

        @Override
        public synchronized NoiseGeneratorSettings value() {
            NoiseGeneratorSettings s = of.value();
            if (drawn == null || from != s || !drawn.surfaceRule().equals(s.surfaceRule())) {                  // mods may add to the surface rules later
                MareVisitor v = new MareVisitor();
                drawn = new NoiseGeneratorSettings(s.noiseSettings(), s.defaultBlock(), s.defaultFluid(), s.noiseRouter().mapAll(v), s.surfaceRule(), s.spawnTarget(), s.seaLevel(), s.disableMobGeneration(),
                        s.aquifersEnabled(), s.oreVeinsEnabled(), s.useLegacyRandomSource());
                from = s;
                RebuildRome.LOGGER.info("[Mare] the drawn land takes the place of {}", v.replaced);
            }
            return drawn;
        }

        @Override public boolean isBound() { return of.isBound(); }
        @Override public boolean is(ResourceLocation id) { return of.is(id); }
        @Override public boolean is(ResourceKey<NoiseGeneratorSettings> key) { return of.is(key); }
        @Override public boolean is(Predicate<ResourceKey<NoiseGeneratorSettings>> p) { return of.is(p); }
        @Override public boolean is(TagKey<NoiseGeneratorSettings> tag) { return of.is(tag); }
        @Override @SuppressWarnings("deprecation") public boolean is(Holder<NoiseGeneratorSettings> other) { return other == this || of.is(other); }
        @Override public Stream<TagKey<NoiseGeneratorSettings>> tags() { return of.tags(); }
        @Override public Either<ResourceKey<NoiseGeneratorSettings>, NoiseGeneratorSettings> unwrap() { return of.unwrap(); }
        @Override public java.util.Optional<ResourceKey<NoiseGeneratorSettings>> unwrapKey() { return of.unwrapKey(); }
        @Override public Kind kind() { return of.kind(); }
        @Override public boolean canSerializeIn(HolderOwner<NoiseGeneratorSettings> owner) { return of.canSerializeIn(owner); }
    }
}
