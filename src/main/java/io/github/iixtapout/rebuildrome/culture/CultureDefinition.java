package io.github.iixtapout.rebuildrome.culture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * A culture (Romans, Greeks, Gauls, ...) loaded from data/<ns>/rebuildrome/cultures/<id>.json.
 * Adding a culture must never require Java code – extend this record + codec instead.
 */
public record CultureDefinition(
        String displayName,
        boolean playable,
        List<String> preferredBiomeTags,
        float coastalBias,
        float hillBias,
        Layout layout,
        String blueprintStyle,
        ResourceLocation foundationBlock,
        List<UnitRole> unitRoles,
        Map<String, Integer> tradeOffers,
        Map<String, Integer> tradeDemands,
        Personality personality
) {
    public enum Layout {
        GRID, HILL_FORT, SCATTERED;
        public static final Codec<Layout> CODEC = Codec.STRING.xmap(s -> valueOf(s.toUpperCase()), l -> l.name().toLowerCase());
    }

    public record UnitRole(String id, String role, int minTier) {
        public static final Codec<UnitRole> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(UnitRole::id),
                Codec.STRING.fieldOf("role").forGetter(UnitRole::role),
                Codec.INT.optionalFieldOf("min_tier", 1).forGetter(UnitRole::minTier)
        ).apply(i, UnitRole::new));
    }

    public record Personality(float aggression, float trade, float pride) {
        public static final Codec<Personality> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("aggression").forGetter(Personality::aggression),
                Codec.FLOAT.fieldOf("trade").forGetter(Personality::trade),
                Codec.FLOAT.fieldOf("pride").forGetter(Personality::pride)
        ).apply(i, Personality::new));
    }

    public static final Codec<CultureDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("display_name").forGetter(CultureDefinition::displayName),
            Codec.BOOL.optionalFieldOf("playable", false).forGetter(CultureDefinition::playable),
            Codec.STRING.listOf().fieldOf("preferred_biome_tags").forGetter(CultureDefinition::preferredBiomeTags),
            Codec.FLOAT.optionalFieldOf("coastal_bias", 0f).forGetter(CultureDefinition::coastalBias),
            Codec.FLOAT.optionalFieldOf("hill_bias", 0f).forGetter(CultureDefinition::hillBias),
            Layout.CODEC.fieldOf("layout").forGetter(CultureDefinition::layout),
            Codec.STRING.fieldOf("blueprint_style").forGetter(CultureDefinition::blueprintStyle),
            ResourceLocation.CODEC.fieldOf("foundation_block").forGetter(CultureDefinition::foundationBlock),
            UnitRole.CODEC.listOf().fieldOf("unit_roles").forGetter(CultureDefinition::unitRoles),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("trade_offers", Map.of()).forGetter(CultureDefinition::tradeOffers),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("trade_demands", Map.of()).forGetter(CultureDefinition::tradeDemands),
            Personality.CODEC.fieldOf("personality").forGetter(CultureDefinition::personality)
    ).apply(i, CultureDefinition::new));
}
