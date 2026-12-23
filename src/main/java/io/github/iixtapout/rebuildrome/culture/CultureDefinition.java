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
        Foundation foundation,
        List<UnitRole> unitRoles,
        Map<String, Integer> tradeOffers,
        Map<String, Integer> tradeDemands,
        Personality personality,
        List<String> settlementNames,
        List<MarketLot> marketSell,
        List<MarketLot> marketBuy,
        java.util.Optional<Fortification> fortification
) {
    /** Tactics the people's soldiers know, e.g. testudo and shield wall for the Romans. */
    public List<io.github.iixtapout.rebuildrome.military.tactics.Tactic> tactics() {
        return personality.tactics();
    }

    /** Block under the buildings and in the soil faces of the terraces. */
    public ResourceLocation foundationBlock() {
        return foundation.block();
    }

    /**
     * What the people build on: just a block id, or {@code {"block": …, "terrace": …}} for peoples who clad the slopes
     * around their squares and houses with masonry.
     */
    public record Foundation(ResourceLocation block, java.util.Optional<Terrace> terrace) {
        private static final Codec<Foundation> FULL = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("block").forGetter(Foundation::block),
                Terrace.CODEC.optionalFieldOf("terrace").forGetter(Foundation::terrace)
        ).apply(i, Foundation::new));
        public static final Codec<Foundation> CODEC = Codec.withAlternative(FULL, ResourceLocation.CODEC,
                id -> new Foundation(id, java.util.Optional.empty()));
    }

    /** Masonry of a terrace wall: courses from bottom to top (repeating) and the stones on its top edge. */
    public record Terrace(List<ResourceLocation> courses, ResourceLocation coping) {
        public static final Codec<Terrace> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.listOf(1, 16).fieldOf("courses").forGetter(Terrace::courses),
                ResourceLocation.CODEC.fieldOf("coping").forGetter(Terrace::coping)
        ).apply(i, Terrace::new));
    }

    /**
     * Ring wall of organic villages (hill forts): material, height, optional crest block (e.g. Dacian stone wall,
     * Illyrian dry-stone wall). Without it hill forts get the Gallic log palisade.
     */
    public record Fortification(ResourceLocation block, int height, java.util.Optional<ResourceLocation> crest,
                                java.util.Optional<ResourceLocation> accent) {
        public static final Codec<Fortification> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("block").forGetter(Fortification::block),
                Codec.INT.optionalFieldOf("height", 3).forGetter(Fortification::height),
                ResourceLocation.CODEC.optionalFieldOf("crest").forGetter(Fortification::crest),
                ResourceLocation.CODEC.optionalFieldOf("accent").forGetter(Fortification::accent)
        ).apply(i, Fortification::new));
    }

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
    /**
     * @param loadout    gear specs ({@code item[#RRGGBB][+decoration[#RRGGBB]]}, see GearSpec); slot chosen automatically
     * @param variants   alternative pieces: one variant is picked per soldier and replaces the pieces of the same slots
     *                   (different crests, colours, helmets – so a unit does not look like clones)
     * @param horse      horse armour spec for riders (e.g. barding with a painted caparison), empty = plain saddled horse
     * @param elite      elite unit: stronger (see attributes), counted separately
     * @param attributes extra base values, e.g. {"minecraft:generic.max_health": 40}
     * @param officer    0 = normal unit; n &gt; 0 = officer, one per n soldiers of the garrison/army
     * @param ability    special ability: pilum, javelin (throw until melee range), rage, shieldwall, rally, eagle
     * @param ammo       pila/javelins carried (thrown abilities)
     * @param next       unit a veteran of the player moves up into (military/veteran), empty = none
     */
    public record UnitRole(String id, String role, int minTier, ResourceLocation entity, List<String> loadout, Cost cost,
                           List<List<String>> variants, String horse, boolean elite, Map<String, Double> attributes, int officer,
                           String ability, int ammo, String next) {
        public UnitRole(String id, String role, int minTier, ResourceLocation entity, List<String> loadout, Cost cost) {
            this(id, role, minTier, entity, loadout, cost, List.of(), "", false, Map.of(), 0, "", 0, "");
        }

        public UnitRole(String id, String role, int minTier, ResourceLocation entity, List<String> loadout) {
            this(id, role, minTier, entity, loadout, Cost.FREE);
        }

        /** Rides (cavalry, horse archers, war elephants). */
        public boolean mounted() {
            return role.equals("cavalry") || role.equals("horse_archer") || elephant();
        }

        public boolean elephant() { return role.equals("elephant"); }

        public static final Codec<UnitRole> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(UnitRole::id),
                Codec.STRING.fieldOf("role").forGetter(UnitRole::role),
                Codec.INT.optionalFieldOf("min_tier", 1).forGetter(UnitRole::minTier),
                ResourceLocation.CODEC.optionalFieldOf("entity", ResourceLocation.fromNamespaceAndPath("recruits", "recruit")).forGetter(UnitRole::entity),
                Codec.STRING.listOf().optionalFieldOf("loadout", List.of()).forGetter(UnitRole::loadout),
                Cost.CODEC.optionalFieldOf("cost", Cost.FREE).forGetter(UnitRole::cost),
                Codec.STRING.listOf().listOf().optionalFieldOf("variants", List.of()).forGetter(UnitRole::variants),
                Codec.STRING.optionalFieldOf("horse", "").forGetter(UnitRole::horse),
                Codec.BOOL.optionalFieldOf("elite", false).forGetter(UnitRole::elite),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("attributes", Map.of()).forGetter(UnitRole::attributes),
                Codec.INT.optionalFieldOf("officer", 0).forGetter(UnitRole::officer),
                Codec.STRING.optionalFieldOf("ability", "").forGetter(UnitRole::ability),
                Codec.INT.optionalFieldOf("ammo", 0).forGetter(UnitRole::ammo),
                Codec.STRING.optionalFieldOf("promotes_to", "").forGetter(UnitRole::next)
        ).apply(i, UnitRole::new));

        /** Base item ids of the loadout (icons, UI). */
        public List<ResourceLocation> items() {
            return loadout.stream().map(s -> ResourceLocation.parse(io.github.iixtapout.rebuildrome.military.gear.GearSpec.baseItem(s))).toList();
        }
    }

    /** Temperament of a people and the tactics it knows (military/tactics). */
    public record Personality(float aggression, float trade, float pride, List<io.github.iixtapout.rebuildrome.military.tactics.Tactic> tactics) {
        private static final Codec<io.github.iixtapout.rebuildrome.military.tactics.Tactic> TACTIC = Codec.STRING.comapFlatMap(
                s -> io.github.iixtapout.rebuildrome.military.tactics.Tactic.byId(s).map(com.mojang.serialization.DataResult::success)
                        .orElseGet(() -> com.mojang.serialization.DataResult.error(() -> "Unknown tactic " + s)),
                io.github.iixtapout.rebuildrome.military.tactics.Tactic::id);

        public static final Codec<Personality> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("aggression").forGetter(Personality::aggression),
                Codec.FLOAT.fieldOf("trade").forGetter(Personality::trade),
                Codec.FLOAT.fieldOf("pride").forGetter(Personality::pride),
                TACTIC.listOf().optionalFieldOf("tactics", List.of()).forGetter(Personality::tactics)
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
            Foundation.CODEC.fieldOf("foundation_block").forGetter(CultureDefinition::foundation),
            UnitRole.CODEC.listOf().fieldOf("unit_roles").forGetter(CultureDefinition::unitRoles),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("trade_offers", Map.of()).forGetter(CultureDefinition::tradeOffers),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("trade_demands", Map.of()).forGetter(CultureDefinition::tradeDemands),
            Personality.CODEC.fieldOf("personality").forGetter(CultureDefinition::personality),
            Codec.STRING.listOf().optionalFieldOf("settlement_names", List.of()).forGetter(CultureDefinition::settlementNames),
            MarketLot.CODEC.listOf().optionalFieldOf("market_sell", List.of()).forGetter(CultureDefinition::marketSell),
            MarketLot.CODEC.listOf().optionalFieldOf("market_buy", List.of()).forGetter(CultureDefinition::marketBuy),
            Fortification.CODEC.optionalFieldOf("fortification").forGetter(CultureDefinition::fortification)
    ).apply(i, CultureDefinition::new));
}
