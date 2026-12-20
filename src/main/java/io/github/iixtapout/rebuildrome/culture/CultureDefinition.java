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
        Personality personality,
        List<String> settlementNames,
        List<MarketLot> marketSell,
        List<MarketLot> marketBuy
) {
    /** A merchant lot: {@code count} items for {@code price} denarii (before the diplomacy price factor). */
    public record MarketLot(ResourceLocation item, int count, int price) {
        public static final Codec<MarketLot> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(MarketLot::item),
                Codec.INT.optionalFieldOf("count", 1).forGetter(MarketLot::count),
                Codec.INT.fieldOf("price").forGetter(MarketLot::price)
        ).apply(i, MarketLot::new));
    }

    public enum Layout {
        GRID, HILL_FORT, SCATTERED;
        public static final Codec<Layout> CODEC = Codec.STRING.xmap(s -> valueOf(s.toUpperCase()), l -> l.name().toLowerCase());
    }

    /**
     * @param entity  entity type of the soldier (Recruits: recruits:recruit, recruits:bowman, recruits:recruit_shieldman ...)
     * @param loadout items to equip; the slot is chosen automatically (armour → armour slot, shield → offhand, weapon → hand)
     */
    /** Recruitment price for the player: denarii plus goods taken from the colony warehouse (or the player). */
    public record Cost(int denarii, Map<ResourceLocation, Integer> items) {
        public static final Cost FREE = new Cost(0, Map.of());
        public static final Codec<Cost> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("denarii", 0).forGetter(Cost::denarii),
                Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("items", Map.of()).forGetter(Cost::items)
        ).apply(i, Cost::new));
    }

    /**
     * @param minTier AI settlements: settlement tier 1–5; player: available from city tier with order minTier-1
     *                (velites in a vicus, hastati from oppidum …)
     */
    public record UnitRole(String id, String role, int minTier, ResourceLocation entity, List<ResourceLocation> loadout, Cost cost) {
        public UnitRole(String id, String role, int minTier, ResourceLocation entity, List<ResourceLocation> loadout) {
            this(id, role, minTier, entity, loadout, Cost.FREE);
        }

        public static final Codec<UnitRole> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(UnitRole::id),
                Codec.STRING.fieldOf("role").forGetter(UnitRole::role),
                Codec.INT.optionalFieldOf("min_tier", 1).forGetter(UnitRole::minTier),
                ResourceLocation.CODEC.optionalFieldOf("entity", ResourceLocation.fromNamespaceAndPath("recruits", "recruit")).forGetter(UnitRole::entity),
                ResourceLocation.CODEC.listOf().optionalFieldOf("loadout", List.of()).forGetter(UnitRole::loadout),
                Cost.CODEC.optionalFieldOf("cost", Cost.FREE).forGetter(UnitRole::cost)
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
            Personality.CODEC.fieldOf("personality").forGetter(CultureDefinition::personality),
            Codec.STRING.listOf().optionalFieldOf("settlement_names", List.of()).forGetter(CultureDefinition::settlementNames),
            MarketLot.CODEC.listOf().optionalFieldOf("market_sell", List.of()).forGetter(CultureDefinition::marketSell),
            MarketLot.CODEC.listOf().optionalFieldOf("market_buy", List.of()).forGetter(CultureDefinition::marketBuy)
    ).apply(i, CultureDefinition::new));
}
